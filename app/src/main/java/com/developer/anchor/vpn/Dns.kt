package com.developer.anchor.vpn

import com.developer.anchor.domain.hostMatches
import com.developer.anchor.domain.isNavigationHost

internal sealed class DnsDecision {
    data class Block(
        val packet: ByteArray,
        val queryName: String,
        val announce: Boolean,
    ) : DnsDecision()

    data class Resolve(
        val query: ByteArray,
        val clientIp: ByteArray,
        val serverIp: ByteArray,
        val clientPort: Int,
        val serverPort: Int,
        val identification: Int,
    ) : DnsDecision()

    data object Ignore : DnsDecision()
}

/**
 * Decides what to do with one UDP DNS packet from the VPN interface.
 * IPv4 and IPv6 are both answered here. Listed domains, including subdomains,
 * and a name with no dot under any ending, get an NXDOMAIN answer and open the pause.
 * Everything else is forwarded.
 */
internal fun decideDns(packet: ByteArray, length: Int, rules: List<String>): DnsDecision {
    val datagram = parseUdp(packet, length) ?: return DnsDecision.Ignore
    if (datagram.dstPort != 53 || datagram.payload.size < 12) return DnsDecision.Ignore

    val question = dnsQuestionName(datagram.payload)
    if (question == null || question.endsWith(".arpa")) {
        return forward(datagram)
    }
    val matched = rules.firstOrNull { hostMatches(question, it) }
    if (matched == null) return forward(datagram)

    val nx = nxdomain(datagram.payload) ?: return DnsDecision.Ignore
    val response = udpResponse(datagram, nx)
    return DnsDecision.Block(
        packet = response,
        queryName = question,
        announce = isNavigationHost(question, matched),
    )
}

internal fun dnsQuestionName(dns: ByteArray): String? {
    if (dns.size < 12) return null
    val questions = u16(dns, 4)
    if (questions < 1) return null
    val (name, _) = readName(dns, 12) ?: return null
    if (name.isEmpty()) return null
    return name.lowercase()
}

internal fun nxdomain(query: ByteArray): ByteArray? {
    if (query.size < 12) return null
    if (u16(query, 4) < 1) return null
    val questionEnd = endOfQuestion(query, 12) ?: return null
    val response = query.copyOf(questionEnd)
    val recursionDesired = response[2].toInt() and 0x01
    response[2] = (0x80 or recursionDesired).toByte()
    response[3] = 0x83.toByte()
    response[4] = 0
    response[5] = 1
    for (index in 6 until 12) response[index] = 0
    return response
}

internal fun dnsFlags(dns: ByteArray): Int = u16(dns, 2)

internal fun dnsId(dns: ByteArray): Int = u16(dns, 0)

/** Upstream could not answer. The lookup fails instead of hanging on TCP. */
internal fun dnsServfail(query: ByteArray): ByteArray? {
    val response = nxdomain(query) ?: return null
    response[3] = 0x82.toByte()
    return response
}

/**
 * A reply we can hand to the client. NOERROR and NXDOMAIN count.
 * SERVFAIL, REFUSED, a mismatched id, or a packet that is not a response
 * do not: 1.1.1.1 sometimes answers that way, and 8.8.8.8 should still be tried.
 */
internal fun usableDnsAnswer(query: ByteArray, response: ByteArray): Boolean {
    if (query.size < 12 || response.size < 12 || response.size > 8192) return false
    if (dnsId(query) != dnsId(response)) return false
    val flags = dnsFlags(response)
    if (flags and 0x8000 == 0) return false
    val rcode = flags and 0x000F
    if (rcode != 0 && rcode != 3) return false
    val queryName = dnsQuestionName(query) ?: return false
    val responseName = dnsQuestionName(response) ?: return false
    return queryName == responseName
}

/** The first usable reply, so a bad answer from an earlier resolver is skipped. */
internal fun chooseUpstreamAnswer(query: ByteArray, responses: List<ByteArray?>): ByteArray? {
    for (response in responses) {
        if (response != null && usableDnsAnswer(query, response)) return response
    }
    return null
}

/** A UDP reply that is too big for the tunnel, or marked truncated, needs TCP. */
internal fun udpAnswerNeedsTcp(response: ByteArray): Boolean {
    if (response.size > 1400) return true
    return response.size >= 12 && dnsFlags(response) and 0x0200 != 0
}

/**
 * Prefer a complete UDP answer. Otherwise use TCP. A truncated UDP answer is
 * kept only when TCP did not produce one.
 */
internal fun pickResolvedAnswer(query: ByteArray, udp: ByteArray?, tcp: ByteArray?): ByteArray? {
    if (udp != null && usableDnsAnswer(query, udp) && !udpAnswerNeedsTcp(udp)) return udp
    if (tcp != null && usableDnsAnswer(query, tcp)) return tcp
    if (udp != null && usableDnsAnswer(query, udp)) return udp
    return null
}

private fun udpResponse(datagram: UdpDatagram, payload: ByteArray): ByteArray {
    return if (datagram.version == 6) {
        ipv6UdpPacket(
            src = datagram.dstIp,
            dst = datagram.srcIp,
            srcPort = datagram.dstPort,
            dstPort = datagram.srcPort,
            payload = payload,
        )
    } else {
        ipv4UdpPacket(
            src = datagram.dstIp,
            dst = datagram.srcIp,
            srcPort = datagram.dstPort,
            dstPort = datagram.srcPort,
            payload = payload,
            identification = datagram.identification,
        )
    }
}

private fun forward(datagram: UdpDatagram): DnsDecision.Resolve {
    return DnsDecision.Resolve(
        query = datagram.payload,
        clientIp = datagram.srcIp,
        serverIp = datagram.dstIp,
        clientPort = datagram.srcPort,
        serverPort = datagram.dstPort,
        identification = datagram.identification,
    )
}

private fun endOfQuestion(dns: ByteArray, offset: Int): Int? {
    val afterName = skipName(dns, offset) ?: return null
    if (afterName + 4 > dns.size) return null
    return afterName + 4
}

private fun skipName(data: ByteArray, offset: Int): Int? {
    var index = offset
    var jumps = 0
    while (index < data.size && jumps < 20) {
        val length = data[index].toInt() and 0xFF
        when {
            length == 0 -> return index + 1
            length and 0xC0 == 0xC0 -> {
                if (index + 1 >= data.size) return null
                return index + 2
            }
            else -> {
                if (index + 1 + length > data.size) return null
                index += 1 + length
            }
        }
        jumps++
    }
    return null
}

private fun readName(data: ByteArray, offset: Int): Pair<String, Int>? {
    val labels = ArrayList<String>(4)
    var index = offset
    var consumed = -1
    var jumps = 0
    while (index < data.size && jumps < 20) {
        val length = data[index].toInt() and 0xFF
        when {
            length == 0 -> {
                val end = if (consumed == -1) index + 1 else consumed
                return labels.joinToString(".") to end
            }
            length and 0xC0 == 0xC0 -> {
                if (index + 1 >= data.size) return null
                if (consumed == -1) consumed = index + 2
                index = ((length and 0x3F) shl 8) or (data[index + 1].toInt() and 0xFF)
                jumps++
            }
            else -> {
                if (index + 1 + length > data.size) return null
                labels += String(data, index + 1, length, Charsets.US_ASCII)
                index += 1 + length
            }
        }
    }
    return null
}

private fun u16(data: ByteArray, offset: Int): Int {
    return ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
}
