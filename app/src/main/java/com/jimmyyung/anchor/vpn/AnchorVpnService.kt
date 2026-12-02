package com.jimmyyung.anchor.vpn

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import com.jimmyyung.anchor.AnchorApp
import com.jimmyyung.anchor.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * A local VPN that only routes its own DNS addresses.
 * Android sends ordinary DNS lookups there, and Anchor answers them on the phone.
 * IPv4 and IPv6, on UDP and TCP port 53, are answered locally.
 * Listed domains, including subdomains, get NXDOMAIN and open the pause.
 * Other lookups are forwarded to 1.1.1.1, then 8.8.8.8.
 * Traffic that is not DNS is not routed here, so the rest of the connection stays on the normal network.
 */
class AnchorVpnService : VpnService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store by lazy { (application as AnchorApp).store }

    @Volatile private var rules: List<String> = emptyList()
    @Volatile private var accepting = false
    @Volatile private var output: FileOutputStream? = null

    private val tcp = TcpDnsResponder()

    private var tun: ParcelFileDescriptor? = null
    private var loop: Thread? = null
    private var pool: ExecutorService? = null
    private var rulesJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AnchorNotifications.ensure(this)
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, AnchorVpnService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = AnchorNotifications.protection(this, stop)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(AnchorNotifications.PROTECTION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(AnchorNotifications.PROTECTION_ID, notification)
        }

        if (intent?.action == ACTION_STOP) {
            scope.launch { store.setProtectionEnabled(false) }
            VpnRuntime.starting.value = false
            VpnRuntime.running.value = false
            shutdown()
            stopSelf()
            return START_NOT_STICKY
        }

        VpnRuntime.starting.value = true
        scope.launch { store.setProtectionEnabled(true) }
        rulesJob?.cancel()
        rulesJob = scope.launch {
            store.settings.collect { rules = it.sites }
        }
        startLoop()
        return START_STICKY
    }

    override fun onRevoke() {
        VpnRuntime.error.value = "The system turned the DNS filter off."
        scope.launch { store.setProtectionEnabled(false) }
        shutdown()
        stopSelf()
    }

    override fun onDestroy() {
        shutdown()
        rulesJob?.cancel()
        super.onDestroy()
    }

    private fun startLoop() {
        stopLoop()
        val workers = Executors.newFixedThreadPool(3) { runnable ->
            Thread(runnable, "AnchorDns").apply { isDaemon = true }
        }
        pool = workers
        val thread = Thread({ runLoop(workers) }, "AnchorVpn")
        loop = thread
        thread.start()
    }

    private fun runLoop(workers: ExecutorService) {
        if (VpnService.prepare(this) != null) {
            fail("Anchor does not have VPN permission yet.")
            return
        }
        val iface = openTun(includeV6 = true) ?: openTun(includeV6 = false)
        if (iface == null) {
            fail("The DNS filter didn't start. Another VPN may be on.")
            return
        }

        tun = iface
        val input = FileInputStream(iface.fileDescriptor)
        val out = FileOutputStream(iface.fileDescriptor)
        output = out
        accepting = true
        VpnRuntime.starting.value = false
        VpnRuntime.running.value = true
        VpnRuntime.error.value = null
        scope.launch { store.noteCalendarDay() }
        try {
            rules = runBlocking { store.settings.first().sites }
        } catch (_: Exception) {
            // The collector will fill the list in.
        }

        val buffer = ByteArray(32767)
        try {
            while (accepting) {
                val read = input.read(buffer)
                if (read <= 0) continue
                val copy = buffer.copyOf(read)
                when (val decision = try {
                    decideDns(copy, read, rules)
                } catch (error: Exception) {
                    Log.w(TAG, "dns parse failed", error)
                    DnsDecision.Ignore
                }) {
                    DnsDecision.Ignore -> dispatchTcp(copy, read, workers)
                    is DnsDecision.Block -> {
                        send(decision.packet)
                        Log.i(TAG, "Blocked ${decision.queryName}")
                        if (decision.announce) {
                            InterventionLauncher.show(this, decision.queryName, leaveBrowser = false)
                        }
                    }
                    is DnsDecision.Resolve -> try {
                        workers.execute {
                            val payload = resolveUpstream(decision.query) ?: return@execute
                            if (payload.size > 1400) return@execute
                            val response = if (decision.clientIp.size == 16) {
                                ipv6UdpPacket(
                                    src = decision.serverIp,
                                    dst = decision.clientIp,
                                    srcPort = decision.serverPort,
                                    dstPort = decision.clientPort,
                                    payload = payload,
                                )
                            } else {
                                ipv4UdpPacket(
                                    src = decision.serverIp,
                                    dst = decision.clientIp,
                                    srcPort = decision.serverPort,
                                    dstPort = decision.clientPort,
                                    payload = payload,
                                    identification = decision.identification,
                                )
                            }
                            send(response)
                        }
                    } catch (_: RejectedExecutionException) {
                    }
                }
            }
        } catch (_: IOException) {
            // The interface was closed.
        } finally {
            accepting = false
            try { input.close() } catch (_: IOException) {}
            try { out.close() } catch (_: IOException) {}
        }
    }

    private fun openTun(includeV6: Boolean): ParcelFileDescriptor? {
        val builder = Builder()
            .setSession("Anchor")
            .setMtu(1500)
            .setBlocking(true)
            .addAddress(VPN_DNS_V4, 32)
            .addDnsServer(VPN_DNS_V4)
            .addRoute(VPN_DNS_V4, 32)
        if (includeV6) {
            try {
                builder.addAddress(VPN_DNS_V6, 128)
                builder.addDnsServer(VPN_DNS_V6)
                builder.addRoute(VPN_DNS_V6, 128)
            } catch (error: Exception) {
                Log.w(TAG, "IPv6 DNS address was not added", error)
                return null
            }
        }
        if (Build.VERSION.SDK_INT >= 29) {
            builder.setMetered(false)
        }
        try {
            builder.addDisallowedApplication(packageName)
        } catch (_: Exception) {
            // The forwarder uses protect() as well, so a failure here is not fatal.
        }
        val configure = PendingIntent.getActivity(
            this,
            3,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        builder.setConfigureIntent(configure)
        return try {
            builder.establish()
        } catch (error: Exception) {
            Log.w(TAG, "establish failed", error)
            null
        }
    }

    private fun dispatchTcp(packet: ByteArray, length: Int, workers: ExecutorService) {
        val outcome = try {
            tcp.handle(packet, length, rules)
        } catch (error: Exception) {
            Log.w(TAG, "tcp parse failed", error)
            null
        } ?: return
        outcome.packets.forEach { send(it) }
        val name = outcome.announce
        if (name != null) {
            Log.i(TAG, "Blocked $name")
            InterventionLauncher.show(this, name, leaveBrowser = false)
        }
        val forward = outcome.forward ?: return
        try {
            workers.execute {
                val answer = resolveUpstream(forward.query) ?: dnsServfail(forward.query) ?: return@execute
                if (answer.size > 8000) return@execute
                tcp.complete(forward.key, answer).forEach { send(it) }
            }
        } catch (_: RejectedExecutionException) {
        }
    }

    private fun resolveUpstream(query: ByteArray): ByteArray? {
        val udp = resolveUdp(query)
        if (udp != null && udp.size <= 1400 && dnsFlags(udp) and 0x0200 == 0) return udp
        return resolveTcp(query) ?: udp
    }

    private fun resolveUdp(query: ByteArray): ByteArray? {
        for (server in UPSTREAM) {
            try {
                DatagramSocket().use { socket ->
                    if (!protect(socket)) return@use
                    socket.soTimeout = 2000
                    val address = InetAddress.getByName(server)
                    socket.send(DatagramPacket(query, query.size, address, 53))
                    val buffer = ByteArray(4096)
                    val incoming = DatagramPacket(buffer, buffer.size)
                    socket.receive(incoming)
                    if (incoming.length < 12) return@use
                    return buffer.copyOf(incoming.length)
                }
            } catch (_: Exception) {
                // Try the next resolver.
            }
        }
        return null
    }

    private fun resolveTcp(query: ByteArray): ByteArray? {
        if (query.size > 8000) return null
        for (server in UPSTREAM) {
            try {
                Socket().use { socket ->
                    if (!protect(socket)) return@use
                    socket.soTimeout = 2000
                    socket.connect(InetSocketAddress(server, 53), 2000)
                    val out = socket.getOutputStream()
                    out.write(byteArrayOf((query.size ushr 8).toByte(), (query.size and 0xFF).toByte()))
                    out.write(query)
                    out.flush()
                    val input = socket.getInputStream()
                    val hi = input.read()
                    val lo = input.read()
                    if (hi < 0 || lo < 0) return@use
                    val size = (hi shl 8) or lo
                    if (size < 12 || size > 8000) return@use
                    val body = ByteArray(size)
                    var read = 0
                    while (read < size) {
                        val n = input.read(body, read, size - read)
                        if (n < 0) return@use
                        read += n
                    }
                    return body
                }
            } catch (_: Exception) {
                // Try the next resolver.
            }
        }
        return null
    }

    private fun send(packet: ByteArray) {
        if (!accepting) return
        val out = output ?: return
        try {
            synchronized(out) { out.write(packet) }
        } catch (_: IOException) {
        }
    }

    private fun fail(message: String) {
        VpnRuntime.starting.value = false
        VpnRuntime.running.value = false
        VpnRuntime.error.value = message
        scope.launch { store.setProtectionEnabled(false) }
        shutdown()
        stopSelf()
    }

    private fun shutdown() {
        accepting = false
        VpnRuntime.starting.value = false
        VpnRuntime.running.value = false
        pool?.shutdownNow()
        pool = null
        try { tun?.close() } catch (_: IOException) {}
        tun = null
        output = null
        loop?.interrupt()
        loop = null
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
    }

    private fun stopLoop() {
        accepting = false
        pool?.shutdownNow()
        pool = null
        try { tun?.close() } catch (_: IOException) {}
        tun = null
        output = null
    }

    companion object {
        const val ACTION_STOP = "com.jimmyyung.anchor.STOP"
        internal const val VPN_DNS_V4 = "10.1.10.1"
        internal const val VPN_DNS_V6 = "fd00:1:10::1"
        private val UPSTREAM = arrayOf("1.1.1.1", "8.8.8.8")
        private const val TAG = "Anchor"
    }
}
