package com.jimmyyung.anchor.vpn

import com.jimmyyung.anchor.domain.hostMatches
import com.jimmyyung.anchor.domain.isNavigationHost
import java.io.ByteArrayOutputStream

internal data class TcpKey(
    val version: Int,
    val src: String,
    val dst: String,
    val srcPort: Int,
    val dstPort: Int,
)

internal data class TcpForward(
    val key: TcpKey,
    val query: ByteArray,
)

internal data class TcpOutcome(
    val packets: List<ByteArray>,
    val forward: TcpForward?,
    val announce: String?,
) {
    companion object {
        val EMPTY = TcpOutcome(emptyList(), null, null)
    }
}

/**
 * Answers DNS on TCP port 53. Listed names get NXDOMAIN on the phone.
 * Other names are acknowledged and handed back so the VPN can forward them.
 */
internal class TcpDnsResponder(
    initialIsn: Long = 1_000L,
) {
    private val sessions = LinkedHashMap<TcpKey, Session>()
    private var isnCursor = initialIsn and 0xFFFFFFFFL
    private var ipId = 1

    fun handle(packet: ByteArray, length: Int, rules: List<String>): TcpOutcome? = synchronized(this) {
        val segment = parseTcpSegment(packet, length) ?: return null
        if (segment.dstPort != 53) return TcpOutcome.EMPTY
        val key = segment.toKey()
        if (segment.flags and TCP_RST != 0) {
            sessions.remove(key)
            return TcpOutcome.EMPTY
        }

        val freshSyn = segment.flags and TCP_SYN != 0 && segment.flags and TCP_ACK == 0
        val session = if (freshSyn) {
            openSession(key, segment)
        } else {
            sessions[key]
        } ?: return TcpOutcome.EMPTY

        val replies = ArrayList<ByteArray>(2)
        var announce: String? = null
        var forward: TcpForward? = null

        if (freshSyn) {
            replies += session.packet(TCP_SYN or TCP_ACK, ByteArray(0), mss = 1460)
        }

        if (segment.payload.isNotEmpty()) {
            val inOrder = segment.seq == session.theirNext
            if (!inOrder) {
                replies += session.packet(TCP_ACK, ByteArray(0))
            } else if (session.pending) {
                session.theirNext = tcpAdd(session.theirNext, segment.payload.size)
                session.inbox.write(segment.payload)
                replies += session.packet(TCP_ACK, ByteArray(0))
            } else {
                session.theirNext = tcpAdd(session.theirNext, segment.payload.size)
                session.state = STATE_OPEN
                session.inbox.write(segment.payload)
                val message = session.takeMessage()
                if (message == null) {
                    replies += session.packet(TCP_ACK, ByteArray(0))
                } else {
                    when (val decision = decideTcpDns(message, rules)) {
                        is TcpDnsAnswer.Local -> {
                            replies += session.packet(TCP_PSH or TCP_ACK, frameDns(decision.payload))
                            if (decision.announce) announce = decision.name
                        }
                        is TcpDnsAnswer.Forward -> {
                            session.pending = true
                            replies += session.packet(TCP_ACK, ByteArray(0))
                            forward = TcpForward(key, message)
                        }
                    }
                }
            }
        } else if (segment.flags and TCP_ACK != 0 && !freshSyn) {
            session.state = STATE_OPEN
        }

        if (segment.flags and TCP_FIN != 0) {
            val finSeq = tcpAdd(segment.seq, segment.payload.size)
            if (finSeq == session.theirNext) {
                session.theirNext = tcpAdd(session.theirNext, 1)
                replies += session.packet(TCP_FIN or TCP_ACK, ByteArray(0))
                sessions.remove(key)
            }
        }

        trim()
        TcpOutcome(replies, forward, announce)
    }

    fun complete(key: TcpKey, dnsAnswer: ByteArray): List<ByteArray> = synchronized(this) {
        val session = sessions[key] ?: return emptyList()
        session.pending = false
        listOf(session.packet(TCP_PSH or TCP_ACK, frameDns(dnsAnswer)))
    }

    private fun openSession(key: TcpKey, segment: TcpSegment): Session {
        val session = Session(
            src = segment.src.copyOf(),
            dst = segment.dst.copyOf(),
            srcPort = segment.srcPort,
            dstPort = segment.dstPort,
            ourSeq = isnCursor,
            theirNext = tcpAdd(segment.seq, 1),
        )
        isnCursor = tcpAdd(isnCursor, 10_000)
        sessions[key] = session
        return session
    }

    private fun Session.packet(flags: Int, payload: ByteArray, mss: Int? = null): ByteArray {
        val seq = ourSeq
        val ack = theirNext
        val control = (if (flags and TCP_SYN != 0) 1 else 0) + (if (flags and TCP_FIN != 0) 1 else 0)
        ourSeq = tcpAdd(ourSeq, payload.size + control)
        ipId = (ipId + 1) and 0xFFFF
        return ipTcpPacket(
            src = dst,
            dst = src,
            srcPort = dstPort,
            dstPort = srcPort,
            seq = seq,
            ack = ack,
            flags = flags,
            payload = payload,
            identification = ipId,
            mss = mss,
        )
    }

    private fun trim() {
        while (sessions.size > 64) {
            val eldest = sessions.entries.firstOrNull()?.key ?: return
            sessions.remove(eldest)
        }
    }
}

private class Session(
    val src: ByteArray,
    val dst: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    var ourSeq: Long,
    var theirNext: Long,
    var state: Int = STATE_SYN,
    var pending: Boolean = false,
    val inbox: ByteArrayOutputStream = ByteArrayOutputStream(),
) {
    fun takeMessage(): ByteArray? {
        val data = inbox.toByteArray()
        if (data.size < 2) return null
        val len = ((data[0].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
        if (len < 12 || len > 8192) {
            inbox.reset()
            return null
        }
        if (data.size < 2 + len) return null
        val message = data.copyOfRange(2, 2 + len)
        inbox.reset()
        val rest = data.size - (2 + len)
        if (rest > 0) inbox.write(data, 2 + len, rest)
        return message
    }
}

private sealed class TcpDnsAnswer {
    data class Local(val payload: ByteArray, val announce: Boolean, val name: String) : TcpDnsAnswer()
    data class Forward(val query: ByteArray) : TcpDnsAnswer()
}

private fun decideTcpDns(query: ByteArray, rules: List<String>): TcpDnsAnswer {
    val question = dnsQuestionName(query)
    if (question == null || question.endsWith(".arpa")) return TcpDnsAnswer.Forward(query)
    val matched = rules.firstOrNull { hostMatches(question, it) } ?: return TcpDnsAnswer.Forward(query)
    val nx = nxdomain(query) ?: return TcpDnsAnswer.Forward(query)
    return TcpDnsAnswer.Local(
        payload = nx,
        announce = isNavigationHost(question, matched),
        name = question,
    )
}

private fun frameDns(message: ByteArray): ByteArray {
    val framed = ByteArray(2 + message.size)
    framed[0] = (message.size ushr 8).toByte()
    framed[1] = (message.size and 0xFF).toByte()
    message.copyInto(framed, 2)
    return framed
}

private fun TcpSegment.toKey(): TcpKey {
    return TcpKey(version, ipText(src), ipText(dst), srcPort, dstPort)
}

private fun ipText(bytes: ByteArray): String {
    return bytes.joinToString(":") { "%02x".format(it.toInt() and 0xFF) }
}

private const val STATE_SYN = 0
private const val STATE_OPEN = 1
