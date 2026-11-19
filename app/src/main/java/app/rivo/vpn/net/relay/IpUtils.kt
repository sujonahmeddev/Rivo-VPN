package app.rivo.vpn.net.relay

/** One's-complement checksum utilities (RFC 1071) and IPv4 packet construction. */
object IpUtils {

    /** Standard Internet one's-complement checksum. Verified against the RFC 1071 example in unit tests. */
    fun checksum(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i < end - 1) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) {
            sum += ((data[i].toInt() and 0xFF) shl 8)
        }
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv().toInt() and 0xFFFF
    }

    /** Checksum over an IP pseudo-header + TCP/UDP payload. */
    fun checksumWithPseudoHeader(
        src: ByteArray, dst: ByteArray, protocol: Int, payload: ByteArray, payloadOffset: Int = 0, payloadLength: Int = payload.size - payloadOffset
    ): Int {
        var sum = 0L
        for (chunk in arrayOf(src, dst)) {
            var i = 0
            while (i < chunk.size - 1) {
                sum += ((chunk[i].toInt() and 0xFF) shl 8) or (chunk[i + 1].toInt() and 0xFF)
                i += 2
            }
        }
        sum += protocol.toLong() and 0xFFFF
        sum += payloadLength.toLong() and 0xFFFF
        var i = payloadOffset
        val end = payloadOffset + payloadLength
        while (i < end - 1) {
            sum += ((payload[i].toInt() and 0xFF) shl 8) or (payload[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) sum += ((payload[i].toInt() and 0xFF) shl 8)
        while (sum shr 16 != 0L) sum = (sum and 0xFFFF) + (sum shr 16)
        return sum.inv().toInt() and 0xFFFF
    }

    fun buildIpv4Packet(
        src: ByteArray, dst: ByteArray, protocol: Int, identification: Int, ttl: Int, payload: ByteArray, tos: Int = 0
    ): ByteArray {
        val totalLength = 20 + payload.size
        val packet = ByteArray(totalLength)
        packet[0] = 0x45 // version 4, IHL 5
        packet[1] = tos.toByte()
        packet[2] = ((totalLength ushr 8) and 0xFF).toByte()
        packet[3] = (totalLength and 0xFF).toByte()
        packet[4] = ((identification ushr 8) and 0xFF).toByte()
        packet[5] = (identification and 0xFF).toByte()
        packet[6] = 0x40.toByte() // Don't Fragment
        packet[7] = 0x00
        packet[8] = ttl.toByte()
        packet[9] = protocol.toByte()
        src.copyInto(packet, 12)
        dst.copyInto(packet, 16)
        val headerChecksum = checksum(packet, 0, 20)
        packet[10] = ((headerChecksum ushr 8) and 0xFF).toByte()
        packet[11] = (headerChecksum and 0xFF).toByte()
        payload.copyInto(packet, 20)
        return packet
    }

    fun ipToString(ip: ByteArray, offset: Int): String =
        "${ip[offset].toInt() and 0xFF}.${ip[offset + 1].toInt() and 0xFF}.${ip[offset + 2].toInt() and 0xFF}.${ip[offset + 3].toInt() and 0xFF}"

    fun ipToLong(ip: ByteArray, offset: Int): Long =
        ((ip[offset].toLong() and 0xFF) shl 24) or ((ip[offset + 1].toLong() and 0xFF) shl 16) or
            ((ip[offset + 2].toLong() and 0xFF) shl 8) or (ip[offset + 3].toLong() and 0xFF)
}
