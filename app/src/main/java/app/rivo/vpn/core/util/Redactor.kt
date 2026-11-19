package app.rivo.vpn.core.util

/** Redacts secrets before they reach logs, crash reports or the clipboard. */
object Redactor {
    private val secretKeys = listOf(
        "password", "passwd", "secret", "privatekey", "private_key", "token",
        "auth", "credential", "psk", "presharedkey", "key="
    )

    fun redact(message: String): String {
        var result = message
        secretKeys.forEach { key ->
            val regex = Regex("(?i)($key\\s*[:=]\\s*)([^\\s,;&\"]+)")
            result = regex.replace(result, "$1••••")
        }
        return result
    }

    /** Redact anything that looks like a bearer token or long base64 blob. */
    fun redactBlobs(message: String): String =
        Regex("[A-Za-z0-9+/_-]{48,}").replace(message, "••••")

    fun safe(message: String): String = redactBlobs(redact(message))
}
