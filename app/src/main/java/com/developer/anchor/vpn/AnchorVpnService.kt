package com.developer.anchor.vpn

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.system.OsConstants
import android.util.Log
import com.developer.anchor.AnchorApp
import com.developer.anchor.MainActivity
import com.developer.anchor.domain.VpnNotice
import com.developer.anchor.locale.AppLocale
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
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * A local VPN that only routes its DNS sentinel addresses.
 * The tun interface itself uses a different address. If those were the same, Android
 * would deliver the lookups to the local stack and the read loop would never see them.
 * IPv4 and IPv6, on UDP and TCP port 53, are answered locally.
 * Listed domains, including subdomains, and a name with no dot under any ending, get NXDOMAIN and open the pause.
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
    private var stopAction: PendingIntent? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        AnchorNotifications.ensure(this)
        val turnOff = PendingIntent.getActivity(
            this,
            5,
            Intent(this, MainActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP,
                )
                .putExtra(MainActivity.EXTRA_CONFIRM_PROTECTION_OFF, true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        stopAction = turnOff
        val notification = AnchorNotifications.protection(this, turnOff)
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
            store.settings.collect { settings ->
                rules = settings.sites
                val language = AppLocale.resolve(this@AnchorVpnService, settings.languageTag)
                AnchorNotifications.ensure(this@AnchorVpnService, language)
                val stop = stopAction ?: return@collect
                val manager = getSystemService(android.app.NotificationManager::class.java)
                manager.notify(
                    AnchorNotifications.PROTECTION_ID,
                    AnchorNotifications.protection(this@AnchorVpnService, stop, language),
                )
            }
        }
        startLoop()
        return START_STICKY
    }

    override fun onRevoke() {
        VpnRuntime.error.value = VpnNotice.REVOKED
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
        val workers = Executors.newFixedThreadPool(anchorTunnelPlan().dnsWorkers) { runnable ->
            Thread(runnable, "AnchorDns").apply { isDaemon = true }
        }
        pool = workers
        val thread = Thread({ runLoop(workers) }, "AnchorVpn")
        loop = thread
        thread.start()
    }

    private fun runLoop(workers: ExecutorService) {
        if (VpnService.prepare(this) != null) {
            fail(VpnNotice.PERMISSION)
            return
        }
        val iface = openTun(includeV6 = true) ?: openTun(includeV6 = false)
        if (iface == null) {
            fail(VpnNotice.OTHER_VPN)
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
                            val payload = resolveUpstream(decision.query)
                                ?: dnsServfail(decision.query)
                                ?: return@execute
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
        val plan = anchorTunnelPlan()
        val builder = Builder()
            .setSession("Anchor")
            .setMtu(1500)
            .setBlocking(true)
        // A family that is never mentioned is blackholed, including on the IPv4-only retry.
        if (plan.allowIPv4) builder.allowFamily(OsConstants.AF_INET)
        if (plan.allowIPv6) builder.allowFamily(OsConstants.AF_INET6)
        builder
            .addAddress(plan.ipv4.interfaceAddress, plan.ipv4.interfacePrefixLength)
            .addDnsServer(plan.ipv4.dnsAddress)
            .addRoute(plan.ipv4.dnsAddress, plan.ipv4.routePrefixLength)
        if (includeV6) {
            try {
                builder.addAddress(plan.ipv6.interfaceAddress, plan.ipv6.interfacePrefixLength)
                builder.addDnsServer(plan.ipv6.dnsAddress)
                builder.addRoute(plan.ipv6.dnsAddress, plan.ipv6.routePrefixLength)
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
        if (udp != null && !udpAnswerNeedsTcp(udp)) return udp
        return pickResolvedAnswer(query, udp, resolveTcp(query))
    }

    private fun resolveUdp(query: ByteArray): ByteArray? {
        return resolveWith(query) { server, timeoutMs -> exchangeUdp(server, query, timeoutMs) }
    }

    private fun resolveTcp(query: ByteArray): ByteArray? {
        if (query.size > 8000) return null
        return resolveWith(query) { server, timeoutMs -> exchangeTcp(server, query, timeoutMs) }
    }

    /**
     * Tries 1.1.1.1, then 8.8.8.8. A timeout, SERVFAIL, or any other unusable
     * reply does not count, so a dead first resolver cannot hide a good answer.
     * Each lookup has its own sockets, and several lookups run at once.
     */
    private fun resolveWith(query: ByteArray, exchange: (String, Int) -> ByteArray?): ByteArray? {
        val received = ArrayList<ByteArray?>()
        for (resolver in anchorTunnelPlan().upstream) {
            val response = try {
                exchange(resolver.address, resolver.timeoutMs)
            } catch (_: Exception) {
                null
            }
            if (response == null || !usableDnsAnswer(query, response)) {
                Log.i(TAG, "No usable answer from ${resolver.address}")
            }
            received += response
            val chosen = chooseUpstreamAnswer(query, received)
            if (chosen != null) return chosen
        }
        return null
    }

    private fun exchangeUdp(server: String, query: ByteArray, timeoutMs: Int): ByteArray? {
        val address = InetAddress.getByName(server)
        openUdp(address).use { socket ->
            // The upstream addresses are not VPN routes. protect() is defense in
            // depth; a false result must not skip the only chance to forward.
            if (!protect(socket)) Log.w(TAG, "protect() failed for $server")
            socket.connect(InetSocketAddress(address, 53))
            socket.soTimeout = timeoutMs
            socket.send(DatagramPacket(query, query.size))
            val buffer = ByteArray(4096)
            val incoming = DatagramPacket(buffer, buffer.size)
            socket.receive(incoming)
            if (incoming.length < 12) return null
            return buffer.copyOf(incoming.length)
        }
    }

    private fun openUdp(address: InetAddress): DatagramSocket {
        val wildcard = if (address is Inet4Address) {
            InetAddress.getByAddress(byteArrayOf(0, 0, 0, 0))
        } else {
            InetAddress.getByAddress(ByteArray(16))
        }
        return DatagramSocket(InetSocketAddress(wildcard, 0))
    }

    private fun exchangeTcp(server: String, query: ByteArray, timeoutMs: Int): ByteArray? {
        if (query.size > 8000) return null
        val address = InetAddress.getByName(server)
        Socket().use { socket ->
            if (!protect(socket)) Log.w(TAG, "protect() failed for $server")
            socket.soTimeout = timeoutMs
            socket.connect(InetSocketAddress(address, 53), timeoutMs)
            val out = socket.getOutputStream()
            out.write(byteArrayOf((query.size ushr 8).toByte(), (query.size and 0xFF).toByte()))
            out.write(query)
            out.flush()
            val input = socket.getInputStream()
            val hi = input.read()
            val lo = input.read()
            if (hi < 0 || lo < 0) return null
            val size = (hi shl 8) or lo
            if (size < 12 || size > 8000) return null
            val body = ByteArray(size)
            var read = 0
            while (read < size) {
                val n = input.read(body, read, size - read)
                if (n < 0) return null
                read += n
            }
            return body
        }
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
        const val ACTION_STOP = "com.developer.anchor.STOP"
        private const val TAG = "Anchor"
    }
}
