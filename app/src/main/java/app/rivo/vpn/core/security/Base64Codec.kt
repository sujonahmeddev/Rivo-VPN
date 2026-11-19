package app.rivo.vpn.core.security

/** Minimal dependency-free Base64 codec (standard alphabet, no line wrapping). */
object Base64Codec {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val DECODER = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { index, c -> this[c.code] = index }
    }

    fun encode(input: ByteArray): String {
        val sb = StringBuilder((input.size + 2) / 3 * 4)
        var i = 0
        while (i + 2 < input.size) {
            val n = (input[i].toInt() and 0xFF shl 16) or (input[i + 1].toInt() and 0xFF shl 8) or (input[i + 2].toInt() and 0xFF)
            sb.append(ALPHABET[(n shr 18) and 63]).append(ALPHABET[(n shr 12) and 63]).append(ALPHABET[(n shr 6) and 63]).append(ALPHABET[n and 63])
            i += 3
        }
        when (input.size - i) {
            1 -> {
                val n = input[i].toInt() and 0xFF shl 16
                sb.append(ALPHABET[(n shr 18) and 63]).append(ALPHABET[(n shr 12) and 63]).append("==")
            }
            2 -> {
                val n = (input[i].toInt() and 0xFF shl 16) or (input[i + 1].toInt() and 0xFF shl 8)
                sb.append(ALPHABET[(n shr 18) and 63]).append(ALPHABET[(n shr 12) and 63]).append(ALPHABET[(n shr 6) and 63]).append('=')
            }
        }
        return sb.toString()
    }

    fun decode(input: String): ByteArray {
        val cleaned = input.trim().replace("\n", "").replace("\r", "")
        val validLength = cleaned.trimEnd('=').length
        val out = ArrayList<Byte>(cleaned.length * 3 / 4 + 2)
        var buffer = 0
        var bits = 0
        for (c in cleaned) {
            if (c == '=') break
            val v = if (c.code < 128) DECODER[c.code] else -1
            require(v >= 0) { "Invalid base64 character: $c" }
            buffer = (buffer shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.add(((buffer shr bits) and 0xFF).toByte())
            }
        }
        return out.toByteArray()
    }
}
