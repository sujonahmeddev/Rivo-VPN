package app.rivo.vpn.net.relay

import java.util.concurrent.atomic.AtomicLong

/** Parsed IPv4 header (read-only view over the original buffer). */
class Ipv4Packet(private val buffer: ByteArray, val length: Int) {
    val ihl: Int = (buffer[0].toInt() and 0x0F) * 4
    val tos: Int = buffer[1].toInt() and 0xFF
    val totalLength: Int = ((buffer[2].toInt() and 0xFF) shl 8) or (buffer[3].toInt() and 0xFF)
    val identification: Int = ((buffer[4].toInt() and 0xFF) shl 8) or (buffer[5].toInt() and 0xFF)
    val ttl: Int = buffer[8].toInt() and 0xFF
    val protocol: Int = buffer[9].toInt() and 0xFF
    val sourceAddress: ByteArray = buffer.copyOfRange(12, 16)
    val destinationAddress: ByteArray = buffer.copyOfRange(16, 20)
    val payloadOffset: Int = ihl
    val payloadLength: Int = (totalLength - ihl).coerceAtLeast(0)

    fun isValid(): Boolean =
        length >= 20 && (buffer[0].toInt() shr 4) == 4 && ihl in 20..60 && totalLength in 20..length

    fun sourceIpString(): String = IpUtils.ipToString(buffer, 12)

    companion object {
        const val PROTOCOL_ICMP = 1
        const val PROTOCOL_TCP = 6
        const val PROTOCOL_UDP = 17
    }
}

/** Parsed TCP segment. [length] is the total IPv4 packet length (buffer may be larger). */
class TcpSegment(private val buffer: ByteArray, private val offset: Int, private val length: Int) {
    val sourcePort: Int = u16(offset)
    val destinationPort: Int = u16(offset + 2)
    val sequenceNumber: Long = u32(offset + 4)
    val acknowledgmentNumber: Long = u32(offset + 8)
    val dataOffset: Int = ((buffer[offset + 12].toInt() shr 4) and 0x0F) * 4
    val flags: Int = buffer[offset + 13].toInt() and 0xFF
    val windowSize: Int = u16(offset + 14)
    val payloadOffset: Int = offset + dataOffset
    val payloadLength: Int = (length - payloadOffset).coerceAtLeast(0)

    val hasFin get() = flags and FLAG_FIN != 0
    val hasSyn get() = flags and FLAG_SYN != 0
    val hasRst get() = flags and FLAG_RST != 0
    val hasPsh get() = flags and FLAG_PSH != 0
    val hasAck get() = flags and FLAG_ACK != 0

    private fun u16(at: Int): Int = ((buffer[at].toInt() and 0xFF) shl 8) or (buffer[at + 1].toInt() and 0xFF)

    private fun u32(at: Int): Long =
        ((buffer[at].toLong() and 0xFF) shl 24) or ((buffer[at + 1].toLong() and 0xFF) shl 16) or
            ((buffer[at + 2].toLong() and 0xFF) shl 8) or (buffer[at + 3].toLong() and 0xFF)

    companion object {
        const val FLAG_FIN = 0x01
        const val FLAG_SYN = 0x02
        const val FLAG_RST = 0x04
        const val FLAG_PSH = 0x08
        const val FLAG_ACK = 0x10
        const val FLAG_URG = 0x20

        /** Builds a TCP segment and returns the whole TCP header+payload bytes (no IP header). */
        fun buildSegment(
            srcIp: ByteArray, dstIp: ByteArray,
            srcPort: Int, dstPort: Int,
            sequenceNumber: Long, acknowledgmentNumber: Long,
            flags: Int, windowSize: Int, payload: ByteArray, payloadOffset: Int = 0, payloadLength: Int = payload.size - payloadOffset
        ): ByteArray {
            val headerLength = 20
            val segment = ByteArray(headerLength + payloadLength)
            putU16(segment, 0, srcPort)
            putU16(segment, 2, dstPort)
            putU32(segment, 4, sequenceNumber)
            putU32(segment, 8, acknowledgmentNumber)
            segment[12] = (headerLength shl 4).toByte()
            segment[13] = flags.toByte()
            putU16(segment, 14, windowSize)
            if (payloadLength > 0) payload.copyInto(segment, headerLength, payloadOffset, payloadOffset + payloadLength)
            val checksum = IpUtils.checksumWithPseudoHeader(srcIp, dstIp, 6, segment, 0, segment.size)
            putU16(segment, 16, checksum)
            return segment
        }

        private fun putU16(buffer: ByteArray, at: Int, value: Int) {
            buffer[at] = ((value ushr 8) and 0xFF).toByte()
            buffer[at + 1] = (value and 0xFF).toByte()
        }

        private fun putU32(buffer: ByteArray, at: Int, value: Long) {
            buffer[at] = ((value ushr 24) and 0xFF).toByte()
            buffer[at + 1] = ((value ushr 16) and 0xFF).toByte()
            buffer[at + 2] = ((value ushr 8) and 0xFF).toByte()
            buffer[at + 3] = (value and 0xFF).toByte()
        }
    }
}

/** Identification counter for IP packets we inject. */
object IpIdGenerator {
    private val counter = AtomicLong((System.nanoTime() and 0xFFFF))
    fun next(): Int = (counter.getAndIncrement() and 0xFFFF).toInt()
}
