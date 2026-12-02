package com.jimmyyung.anchor.vpn

internal data class Ipv4Udp(
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val identification: Int,
    val payload: ByteArray,
)

internal fun parseIpv4Udp(packet: ByteArray, length: Int): Ipv4Udp? {
    if (length < 28 || packet.size < length) return null
    val version = (packet[0].toInt() ushr 4) and 0xF
    if (version != 4) return null
    val headerLength = (packet[0].toInt() and 0xF) * 4
    if (headerLength < 20 || length < headerLength + 8) return null
    val totalLength = u16(packet, 2)
    val usable = minOf(length, totalLength)
    if (usable < headerLength + 8) return null
    val fragmentOffset = u16(packet, 6) and 0x1FFF
    if (fragmentOffset != 0) return null
    if ((packet[9].toInt() and 0xFF) != 17) return null

    val srcIp = packet.copyOfRange(12, 16)
    val dstIp = packet.copyOfRange(16, 20)
    val srcPort = u16(packet, headerLength)
    val dstPort = u16(packet, headerLength + 2)
    val udpLength = u16(packet, headerLength + 4)
    val payloadStart = headerLength + 8
    val payloadEnd = minOf(usable, headerLength + udpLength)
    if (payloadEnd < payloadStart) return null
    return Ipv4Udp(
        srcIp = srcIp,
        dstIp = dstIp,
        srcPort = srcPort,
        dstPort = dstPort,
        identification = u16(packet, 4),
        payload = packet.copyOfRange(payloadStart, payloadEnd),
    )
}

internal fun ipv4UdpPacket(
    src: ByteArray,
    dst: ByteArray,
    srcPort: Int,
    dstPort: Int,
    payload: ByteArray,
    identification: Int,
): ByteArray {
    val udpLength = 8 + payload.size
    val total = 20 + udpLength
    val packet = ByteArray(total)
    packet[0] = 0x45
    packet[2] = (total ushr 8).toByte()
    packet[3] = (total and 0xFF).toByte()
    packet[4] = (identification ushr 8).toByte()
    packet[5] = (identification and 0xFF).toByte()
    packet[6] = 0x40
    packet[8] = 64
    packet[9] = 17
    src.copyInto(packet, 12)
    dst.copyInto(packet, 16)
    val ipChecksum = internetChecksum(packet, 0, 20)
    packet[10] = (ipChecksum ushr 8).toByte()
    packet[11] = (ipChecksum and 0xFF).toByte()

    val udp = 20
    packet[udp] = (srcPort ushr 8).toByte()
    packet[udp + 1] = (srcPort and 0xFF).toByte()
    packet[udp + 2] = (dstPort ushr 8).toByte()
    packet[udp + 3] = (dstPort and 0xFF).toByte()
    packet[udp + 4] = (udpLength ushr 8).toByte()
    packet[udp + 5] = (udpLength and 0xFF).toByte()
    payload.copyInto(packet, udp + 8)
    val udpChecksum = udpChecksumIpv4(src, dst, packet, udp, udpLength)
    packet[udp + 6] = (udpChecksum ushr 8).toByte()
    packet[udp + 7] = (udpChecksum and 0xFF).toByte()
    return packet
}

internal fun internetChecksum(data: ByteArray, offset: Int, length: Int): Int {
    var sum = sumWords(data, offset, length)
    while (sum ushr 16 != 0L) {
        sum = (sum and 0xFFFF) + (sum ushr 16)
    }
    return (sum.inv() and 0xFFFF).toInt()
}

internal fun ipv4HeaderChecksumOk(packet: ByteArray): Boolean {
    if (packet.size < 20) return false
    val headerLength = (packet[0].toInt() and 0xF) * 4
    if (packet.size < headerLength) return false
    return internetChecksum(packet, 0, headerLength) == 0
}

internal fun udpChecksumOk(packet: ByteArray): Boolean {
    val datagram = parseIpv4Udp(packet, packet.size) ?: return false
    val headerLength = (packet[0].toInt() and 0xF) * 4
    val udpLength = ((packet[headerLength + 4].toInt() and 0xFF) shl 8) or
        (packet[headerLength + 5].toInt() and 0xFF)
    val stored = ((packet[headerLength + 6].toInt() and 0xFF) shl 8) or
        (packet[headerLength + 7].toInt() and 0xFF)
    val copy = packet.copyOf()
    copy[headerLength + 6] = 0
    copy[headerLength + 7] = 0
    val expected = udpChecksumIpv4(datagram.srcIp, datagram.dstIp, copy, headerLength, udpLength)
    return stored == expected
}

private fun udpChecksumIpv4(
    src: ByteArray,
    dst: ByteArray,
    packet: ByteArray,
    udpOffset: Int,
    udpLength: Int,
): Int {
    var sum = 0L
    sum += u16(src, 0)
    sum += u16(src, 2)
    sum += u16(dst, 0)
    sum += u16(dst, 2)
    sum += 17
    sum += udpLength
    sum += sumWords(packet, udpOffset, udpLength)
    while (sum ushr 16 != 0L) {
        sum = (sum and 0xFFFF) + (sum ushr 16)
    }
    val folded = (sum.inv() and 0xFFFF).toInt()
    return if (folded == 0) 0xFFFF else folded
}

private fun sumWords(data: ByteArray, offset: Int, length: Int): Long {
    var sum = 0L
    var index = 0
    while (index + 1 < length) {
        sum += u16(data, offset + index)
        index += 2
    }
    if (index < length) {
        sum += (data[offset + index].toInt() and 0xFF) shl 8
    }
    return sum
}

internal const val TCP_FIN = 0x01
internal const val TCP_SYN = 0x02
internal const val TCP_RST = 0x04
internal const val TCP_PSH = 0x08
internal const val TCP_ACK = 0x10

internal data class UdpDatagram(
    val version: Int,
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val identification: Int,
    val payload: ByteArray,
)

internal data class TcpSegment(
    val version: Int,
    val src: ByteArray,
    val dst: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val seq: Long,
    val ack: Long,
    val flags: Int,
    val payload: ByteArray,
)

internal fun parseUdp(packet: ByteArray, length: Int): UdpDatagram? {
    val v4 = parseIpv4Udp(packet, length)
    if (v4 != null) {
        return UdpDatagram(
            version = 4,
            srcIp = v4.srcIp,
            dstIp = v4.dstIp,
            srcPort = v4.srcPort,
            dstPort = v4.dstPort,
            identification = v4.identification,
            payload = v4.payload,
        )
    }
    return parseIpv6Udp(packet, length)
}

internal fun parseIpv6Udp(packet: ByteArray, length: Int): UdpDatagram? {
    val slice = parseTransport(packet, length) ?: return null
    if (slice.version != 6 || slice.protocol != 17 || slice.length < 8) return null
    val start = slice.offset
    val udpLength = u16(packet, start + 4)
    val payloadStart = start + 8
    val payloadEnd = minOf(slice.offset + slice.length, start + udpLength, length)
    if (payloadEnd < payloadStart) return null
    return UdpDatagram(
        version = 6,
        srcIp = slice.src,
        dstIp = slice.dst,
        srcPort = u16(packet, start),
        dstPort = u16(packet, start + 2),
        identification = 0,
        payload = packet.copyOfRange(payloadStart, payloadEnd),
    )
}

internal fun parseTcpSegment(packet: ByteArray, length: Int): TcpSegment? {
    val slice = parseTransport(packet, length) ?: return null
    if (slice.protocol != 6 || slice.length < 20) return null
    val start = slice.offset
    val dataOffset = ((packet[start + 12].toInt() ushr 4) and 0xF) * 4
    if (dataOffset < 20 || slice.length < dataOffset) return null
    val payloadStart = start + dataOffset
    val payloadEnd = minOf(length, slice.offset + slice.length)
    if (payloadEnd < payloadStart) return null
    return TcpSegment(
        version = slice.version,
        src = slice.src,
        dst = slice.dst,
        srcPort = u16(packet, start),
        dstPort = u16(packet, start + 2),
        seq = u32(packet, start + 4),
        ack = u32(packet, start + 8),
        flags = packet[start + 13].toInt() and 0xFF,
        payload = packet.copyOfRange(payloadStart, payloadEnd),
    )
}

internal fun ipv6UdpPacket(
    src: ByteArray,
    dst: ByteArray,
    srcPort: Int,
    dstPort: Int,
    payload: ByteArray,
): ByteArray {
    val udpLength = 8 + payload.size
    val packet = ByteArray(40 + udpLength)
    packet[0] = 0x60
    writeU16(packet, 4, udpLength)
    packet[6] = 17
    packet[7] = 64
    src.copyInto(packet, 8)
    dst.copyInto(packet, 24)
    writeUdp(packet, 40, src, dst, srcPort, dstPort, payload)
    return packet
}

internal fun ipTcpPacket(
    src: ByteArray,
    dst: ByteArray,
    srcPort: Int,
    dstPort: Int,
    seq: Long,
    ack: Long,
    flags: Int,
    payload: ByteArray,
    identification: Int,
    mss: Int? = null,
): ByteArray {
    val options = if (mss != null) {
        byteArrayOf(2, 4, (mss ushr 8).toByte(), (mss and 0xFF).toByte())
    } else {
        ByteArray(0)
    }
    val tcpHeaderLen = 20 + options.size
    val tcpLength = tcpHeaderLen + payload.size
    val v6 = src.size == 16
    val ipHeaderLen = if (v6) 40 else 20
    val packet = ByteArray(ipHeaderLen + tcpLength)
    if (v6) {
        packet[0] = 0x60
        writeU16(packet, 4, tcpLength)
        packet[6] = 6
        packet[7] = 64
        src.copyInto(packet, 8)
        dst.copyInto(packet, 24)
    } else {
        packet[0] = 0x45
        writeU16(packet, 2, packet.size)
        writeU16(packet, 4, identification)
        packet[6] = 0x40
        packet[8] = 64
        packet[9] = 6
        src.copyInto(packet, 12)
        dst.copyInto(packet, 16)
        val ipChecksum = internetChecksum(packet, 0, 20)
        writeU16(packet, 10, ipChecksum)
    }
    val tcp = ipHeaderLen
    writeU16(packet, tcp, srcPort)
    writeU16(packet, tcp + 2, dstPort)
    writeU32(packet, tcp + 4, seq)
    writeU32(packet, tcp + 8, ack)
    packet[tcp + 12] = ((tcpHeaderLen / 4) shl 4).toByte()
    packet[tcp + 13] = flags.toByte()
    writeU16(packet, tcp + 14, 65535)
    options.copyInto(packet, tcp + 20)
    payload.copyInto(packet, tcp + tcpHeaderLen)
    val checksum = transportChecksum(src, dst, 6, packet, tcp, tcpLength)
    writeU16(packet, tcp + 16, checksum)
    return packet
}

internal fun transportChecksum(
    src: ByteArray,
    dst: ByteArray,
    protocol: Int,
    segment: ByteArray,
    offset: Int,
    length: Int,
): Int {
    var sum = 0L
    sum += sumWords(src, 0, src.size)
    sum += sumWords(dst, 0, dst.size)
    if (src.size == 16) {
        sum += (length ushr 16) and 0xFFFF
        sum += length and 0xFFFF
        sum += protocol
    } else {
        sum += protocol
        sum += length and 0xFFFF
    }
    sum += sumWords(segment, offset, length)
    while (sum ushr 16 != 0L) {
        sum = (sum and 0xFFFF) + (sum ushr 16)
    }
    val folded = (sum.inv() and 0xFFFF).toInt()
    return if (folded == 0) 0xFFFF else folded
}

internal fun tcpAdd(seq: Long, delta: Int): Long = (seq + delta) and 0xFFFFFFFFL

private data class TransportSlice(
    val version: Int,
    val protocol: Int,
    val src: ByteArray,
    val dst: ByteArray,
    val offset: Int,
    val length: Int,
)

private fun parseTransport(packet: ByteArray, length: Int): TransportSlice? {
    if (length < 20 || packet.size < length) return null
    val version = (packet[0].toInt() ushr 4) and 0xF
    return when (version) {
        4 -> parseIpv4Transport(packet, length)
        6 -> parseIpv6Transport(packet, length)
        else -> null
    }
}

private fun parseIpv4Transport(packet: ByteArray, length: Int): TransportSlice? {
    val headerLength = (packet[0].toInt() and 0xF) * 4
    if (headerLength < 20 || length < headerLength) return null
    val totalLength = u16(packet, 2)
    val usable = minOf(length, totalLength)
    if (usable < headerLength) return null
    if ((u16(packet, 6) and 0x1FFF) != 0) return null
    val protocol = packet[9].toInt() and 0xFF
    return TransportSlice(
        version = 4,
        protocol = protocol,
        src = packet.copyOfRange(12, 16),
        dst = packet.copyOfRange(16, 20),
        offset = headerLength,
        length = usable - headerLength,
    )
}

private fun parseIpv6Transport(packet: ByteArray, length: Int): TransportSlice? {
    if (length < 40) return null
    val payloadLength = u16(packet, 4)
    val end = minOf(length, 40 + payloadLength)
    var header = packet[6].toInt() and 0xFF
    var offset = 40
    var hops = 0
    while (hops++ < 8) {
        when (header) {
            6, 17 -> {
                if (offset > end) return null
                return TransportSlice(
                    version = 6,
                    protocol = header,
                    src = packet.copyOfRange(8, 24),
                    dst = packet.copyOfRange(24, 40),
                    offset = offset,
                    length = end - offset,
                )
            }
            0, 43, 60 -> {
                if (offset + 2 > end) return null
                val extLen = (packet[offset + 1].toInt() and 0xFF) * 8 + 8
                header = packet[offset].toInt() and 0xFF
                offset += extLen
                if (offset > end) return null
            }
            44 -> {
                if (offset + 8 > end) return null
                val frag = u16(packet, offset + 2)
                if ((frag ushr 3) != 0) return null
                header = packet[offset].toInt() and 0xFF
                offset += 8
            }
            else -> return null
        }
    }
    return null
}

private fun writeUdp(
    packet: ByteArray,
    udp: Int,
    src: ByteArray,
    dst: ByteArray,
    srcPort: Int,
    dstPort: Int,
    payload: ByteArray,
) {
    val udpLength = 8 + payload.size
    writeU16(packet, udp, srcPort)
    writeU16(packet, udp + 2, dstPort)
    writeU16(packet, udp + 4, udpLength)
    payload.copyInto(packet, udp + 8)
    val checksum = transportChecksum(src, dst, 17, packet, udp, udpLength)
    writeU16(packet, udp + 6, checksum)
}

private fun writeU16(packet: ByteArray, offset: Int, value: Int) {
    packet[offset] = (value ushr 8).toByte()
    packet[offset + 1] = (value and 0xFF).toByte()
}

private fun writeU32(packet: ByteArray, offset: Int, value: Long) {
    val v = value and 0xFFFFFFFFL
    packet[offset] = (v ushr 24).toByte()
    packet[offset + 1] = (v ushr 16).toByte()
    packet[offset + 2] = (v ushr 8).toByte()
    packet[offset + 3] = v.toByte()
}

private fun u32(data: ByteArray, offset: Int): Long {
    return ((data[offset].toLong() and 0xFF) shl 24) or
        ((data[offset + 1].toLong() and 0xFF) shl 16) or
        ((data[offset + 2].toLong() and 0xFF) shl 8) or
        (data[offset + 3].toLong() and 0xFF)
}

private fun u16(data: ByteArray, offset: Int): Int {
    return ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)
}
