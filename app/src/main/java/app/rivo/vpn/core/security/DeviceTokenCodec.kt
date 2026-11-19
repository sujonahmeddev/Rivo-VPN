package app.rivo.vpn.core.security

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.security.MessageDigest

/**
 * Offline, application-specific device access token scheme.
 *
 * Design (see docs/DEVICE_ACCESS_TOKEN.md for the full contract):
 *  - The seed is Settings.Secure.ANDROID_ID of this app, for this Android user/device.
 *  - token = "RIVO1-" + first 16 bytes (HMAC-SHA-256 truncated) of 
 *    HMAC_SHA256(key = "RivoVPN::DeviceAccessToken::v1::" + seed, msg = "RIVO-ACCESS-TOKEN"),
 *    hex-encoded in upper case and grouped into 8 groups of 4 characters.
 *  - Deterministic: the same seed always yields the same token, so it survives an
 *    ordinary uninstall/reinstall on the same Android user/device while the
 *    ANDROID_ID remains stable. ANDROID_ID is NOT an immutable hardware identity —
 *    it resets on factory reset and can differ per user profile.
 *
 * This file deliberately contains no Android dependencies so it is unit-testable.
 */
object DeviceTokenCodec {
    const val TOKEN_PREFIX = "RIVO1-"
    private const val KEY_PURPOSE = "RivoVPN::DeviceAccessToken::v1::"
    private const val HMAC_MESSAGE = "RIVO-ACCESS-TOKEN"
    private const val TOKEN_BYTES = 16

    val TOKEN_REGEX = Regex("^RIVO1(-[0-9A-F]{4}){8}$")

    fun tokenFromSeed(seed: String): String {
        require(seed.isNotBlank()) { "Device seed must not be blank" }
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec((KEY_PURPOSE + seed).toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val digest = mac.doFinal(HMAC_MESSAGE.toByteArray(Charsets.UTF_8))
        val hex = digest.copyOf(TOKEN_BYTES).joinToString("") { "%02X".format(it) }
        return TOKEN_PREFIX + hex.chunked(4).joinToString("-")
    }

    fun isValidTokenFormat(token: String): Boolean = TOKEN_REGEX.matches(token.trim().uppercase())

    /** Normalize user input (case-insensitive, tolerant of spaces). Returns null when invalid. */
    fun normalize(token: String): String? {
        val cleaned = token.trim().uppercase().replace(Regex("[-\\s]+"), "-")
        return if (TOKEN_REGEX.matches(cleaned)) cleaned else null
    }

    /** Truncated SHA-256 fingerprint of a token — safe to display for identification. */
    fun fingerprint(token: String): String {
        val sha = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return sha.copyOf(8).joinToString(":") { "%02X".format(it) }
    }

    /** Truncated SHA-256 of the raw seed — lets users compare devices without exposing the seed. */
    fun seedFingerprint(seed: String): String = fingerprint("seed:$seed")
}
