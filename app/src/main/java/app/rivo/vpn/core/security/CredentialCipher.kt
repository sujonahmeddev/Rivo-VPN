package app.rivo.vpn.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Symmetric encryption for locally-stored credentials (passwords / private keys of
 * saved configurations). Uses AES-256-GCM with a key derived from the device seed via
 * PBKDF2. Pure JVM — unit-testable. Stored format: "v1:" + base64(iv || ciphertext || tag).
 *
 * This protects credentials against reading the raw SQLite file off a rooted device,
 * naive file exfiltration and casual inspection. It is NOT a substitute for a
 * user-supplied passphrase and it intentionally does not use the Android Keystore so
 * that values remain decryptable across ordinary app updates on this installation.
 */
class CredentialCipher private constructor(private val key: SecretKeySpec) {

    fun encrypt(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return FORMAT_PREFIX + Base64Codec.encode(iv + ct)
    }

    fun decrypt(payload: String): String {
        if (payload.isEmpty()) return ""
        require(payload.startsWith(FORMAT_PREFIX)) { "Unrecognized ciphertext format" }
        val bytes = Base64Codec.decode(payload.substring(FORMAT_PREFIX.length))
        require(bytes.size > 12 + 16) { "Ciphertext too short" }
        val iv = bytes.copyOfRange(0, 12)
        val ct = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    companion object {
        private const val FORMAT_PREFIX = "v1:"
        private const val PBKDF2_SALT = "rivo-local-credential-store:v1"
        private const val ITERATIONS = 12_000

        fun fromSeed(seed: String): CredentialCipher {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val spec = PBEKeySpec(
                (seed + "::rivo-local-credential-store").toCharArray(),
                MessageDigest.getInstance("SHA-256").digest(PBKDF2_SALT.toByteArray(Charsets.UTF_8)),
                ITERATIONS,
                256
            )
            val keyBytes = factory.generateSecret(spec).encoded
            spec.clearPassword()
            return CredentialCipher(SecretKeySpec(keyBytes, "AES"))
        }
    }
}
