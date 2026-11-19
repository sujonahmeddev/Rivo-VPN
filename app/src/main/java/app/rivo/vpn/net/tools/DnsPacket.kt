package app.rivo.vpn.net.tools

import java.io.ByteArrayOutputStream

/**
 * Minimal DNS message codec (RFC 1035) supporting the record types RIVO displays:
 * A, NS, CNAME, PTR, MX, TXT, AAAA. Pure Kotlin — unit-tested, no Android deps.
 */
object DnsPacket {

    const val TYPE_A = 1
    const val TYPE_NS = 2
    const val TYPE_CNAME = 5
    const val TYPE_PTR = 12
    const val TYPE_MX = 15
    const val TYPE_TXT = 16
    const val TYPE_AAAA = 28

    data class DnsRecord(val name: String, val type: Int, val ttl: Long, val value: String) {
        val typeLabel: String get() = when (type) {
            TYPE_A -> "A"; TYPE_NS -> "NS"; TYPE_CNAME -> "CNAME"; TYPE_PTR -> "PTR"
            TYPE_MX -> "MX"; TYPE_TXT -> "TXT"; TYPE_AAAA -> "AAAA"; else -> "TYPE$type"
        }
    }

    data class DnsResponse(val id: Int, val rCode: Int, val questions: Int, val answers: List<DnsRecord>) {
        val isSuccess: Boolean get() = rCode == 0
        val rCodeLabel: String get() = when (rCode) {
            0 -> "NOERROR"; 1 -> "FORMERR"; 2 -> "SERVFAIL"; 3 -> "NXDOMAIN"; 5 -> "REFUSED"; else -> "RCODE$rCode"
        }
    }

    fun buildQuery(id: Int, name: String, type: Int): ByteArray {
        val out = ByteArrayOutputStream()
        writeShort(out, id)
        writeShort(out, 0x0100) // standard query, recursion desired
        writeShort(out, 1)
        writeShort(out, 0); writeShort(out, 0); writeShort(out, 0)
        name.trimEnd('.').split('.').forEach { label ->
            val bytes = label.toByteArray(Charsets.US_ASCII)
            require(bytes.size in 1..63) { "DNS label too long: $label" }
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
        writeShort(out, type)
        writeShort(out, 1) // IN
        return out.toByteArray()
    }

    fun parseResponse(bytes: ByteArray): DnsResponse {
        require(bytes.size >= 12) { "DNS message too short" }
        val id = u16(bytes, 0)
        val flags = u16(bytes, 2)
        val rCode = flags and 0x000F
        val qdCount = u16(bytes, 4)
        val anCount = u16(bytes, 6)

        var offset = 12
        repeat(qdCount) {
            offset = skipName(bytes, offset)
            require(offset + 4 <= bytes.size) { "Truncated question section" }
            offset += 4 // qtype + qclass
        }

        val records = mutableListOf<DnsRecord>()
        repeat(anCount) {
            val (name, next) = readName(bytes, offset)
            offset = next
            require(offset + 10 <= bytes.size) { "Truncated answer header" }
            val type = u16(bytes, offset); offset += 2
            @Suppress("UNUSED_VARIABLE") val klass = u16(bytes, offset); offset += 2
            val ttl = u32(bytes, offset); offset += 4
            val rdLength = u16(bytes, offset); offset += 2
            require(offset + rdLength <= bytes.size) { "Truncated rdata" }
            val rdataOffset = offset
            val value = decodeRdata(bytes, rdataOffset, rdLength, type)
            offset = rdataOffset + rdLength
            records += DnsRecord(name, type, ttl, value)
        }
        return DnsResponse(id, rCode, qdCount, records)
    }

    private fun decodeRdata(bytes: ByteArray, offset: Int, length: Int, type: Int): String = when (type) {
        TYPE_A -> "${bytes[offset].toInt() and 0xFF}.${bytes[offset + 1].toInt() and 0xFF}.${bytes[offset + 2].toInt() and 0xFF}.${bytes[offset + 3].toInt() and 0xFF}"
        TYPE_AAAA -> (0 until 16 step 2).joinToString(":") { "%02x%02x".format(bytes[offset + it].toInt() and 0xFF, bytes[offset + it + 1].toInt() and 0xFF) }
        TYPE_NS, TYPE_CNAME, TYPE_PTR -> readName(bytes, offset).first
        TYPE_MX -> "${u16(bytes, offset)} ${readName(bytes, offset + 2).first}"
        TYPE_TXT -> {
            val parts = mutableListOf<String>()
            var i = offset
            val end = offset + length
            while (i < end) {
                val len = bytes[i].toInt() and 0xFF
                i += 1
                if (i + len <= end) parts.add(String(bytes, i, len, Charsets.UTF_8))
                i += len
            }
            parts.joinToString(" ")
        }
        else -> bytes.copyOfRange(offset, offset + length).joinToString(" ") { "%02x".format(it) }
    }

    private fun readName(bytes: ByteArray, offset: Int): Pair<String, Int> {
        val labels = mutableListOf<String>()
        var pos = offset
        var next = -1
        var jumps = 0
        while (true) {
            require(pos < bytes.size) { "Name runs past end of message" }
            val len = bytes[pos].toInt() and 0xFF
            when {
                len == 0 -> { pos += 1; break }
                len and 0xC0 == 0xC0 -> {
                    require(pos + 1 < bytes.size) { "Truncated compression pointer" }
                    val pointer = ((len and 0x3F) shl 8) or (bytes[pos + 1].toInt() and 0xFF)
                    if (next == -1) next = pos + 2
                    pos = pointer
                    if (++jumps > 16) throw IllegalArgumentException("Compression pointer loop")
                }
                else -> {
                    require(pos + 1 + len <= bytes.size) { "Truncated label" }
                    labels.add(String(bytes, pos + 1, len, Charsets.US_ASCII))
                    pos += 1 + len
                }
            }
        }
        return labels.joinToString(".") to (if (next != -1) next else pos)
    }

    private fun skipName(bytes: ByteArray, offset: Int): Int {
        var pos = offset
        var jumps = 0
        while (true) {
            require(pos < bytes.size) { "Name runs past end of message" }
            val len = bytes[pos].toInt() and 0xFF
            when {
                len == 0 -> return pos + 1
                len and 0xC0 == 0xC0 -> return pos + 2
                else -> {
                    pos += 1 + len
                    if (++jumps > 128) throw IllegalArgumentException("Name too long")
                }
            }
        }
    }

    private fun u16(bytes: ByteArray, at: Int): Int =
        ((bytes[at].toInt() and 0xFF) shl 8) or (bytes[at + 1].toInt() and 0xFF)

    private fun u32(bytes: ByteArray, at: Int): Long =
        ((bytes[at].toLong() and 0xFF) shl 24) or ((bytes[at + 1].toLong() and 0xFF) shl 16) or
            ((bytes[at + 2].toLong() and 0xFF) shl 8) or (bytes[at + 3].toLong() and 0xFF)

    private fun writeShort(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 8) and 0xFF)
        out.write(value and 0xFF)
    }
}
