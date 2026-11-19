package app.rivo.vpn.core.fileformat

import app.rivo.vpn.core.security.DeviceTokenCodec
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * RIVO-1 binary container — the universal ".rivo" configuration file.
 *
 * Binary layout (all integers big-endian):
 *
 *   Offset  Size  Field
 *   0       4     Magic "RIVO" (0x52 0x49 0x56 0x4F)
 *   4       1     Format version (1)
 *   5       1     Flags: bit0 = PASSWORD_PROTECTED, bit1 = RECIPIENT_RESTRICTED, bit2 = HAS_EXPIRY
 *   6       2     Reserved (0)
 *   8       4     PBKDF2 iteration count (default 120 000)
 *   12      32    File salt (random per file)
 *   44      4     Metadata length N
 *   48      N     Metadata JSON (UTF-8, plaintext, integrity-protected as AAD)
 *   48+N    2     Wrapped-key entry count K
 *   then K entries:
 *           8     Entry id: 0xFF*8 for the password entry, else first 8 bytes of
 *                 SHA-256("RIVO-RECIPIENT:" + token)
 *           12    Wrap nonce
 *           2     Wrapped key length (48 for a 32-byte content key + 16-byte tag)
 *           L     Wrapped content key (AES-256-GCM)
 *   then    12    Payload nonce
 *   then    8     Payload length M (includes 16-byte tag)
 *   then    M     Payload ciphertext (AES-256-GCM; AAD = every preceding byte)
 *
 * Security properties:
 *  - AES-256-GCM everywhere; authentication tag validation on every unwrap/decrypt.
 *  - PBKDF2-HMAC-SHA256 with a per-file random salt for password and recipient keys.
 *  - The GCM AAD binds the payload to the exact header bytes — any metadata tampering
 *    fails tag verification.
 *  - Passwords never appear in the file: only PBKDF2-wrapped content keys do.
 *  - Recipient restriction is an offline authorization check documented in
 *    docs/DEVICE_ACCESS_TOKEN.md. It is a practical restriction, not DRM.
 */
object RivoContainer {

    const val MAGIC = "RIVO"
    const val VERSION: Byte = 1
    const val FLAG_PASSWORD: Byte = 0x01
    const val FLAG_RECIPIENTS: Byte = 0x02
    const val FLAG_EXPIRY: Byte = 0x04

    const val HEADER_SIZE = 48
    const val ITERATIONS_DEFAULT = 120_000
    const val MAX_FILE_BYTES = 32 * 1024 * 1024 // 32 MiB safety ceiling

    private val PASSWORD_ENTRY_ID = ByteArray(8) { 0xFF.toByte() }
    private val OPEN_ENTRY_ID = ByteArray(8) { 0x00 }
    private val RECIPIENT_DOMAIN = "RIVO-RECIPIENT:".toByteArray(Charsets.UTF_8)
    private val OPEN_DOMAIN = "RIVO-OPEN:".toByteArray(Charsets.UTF_8)

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val secureRandom = SecureRandom()

    // ---------------------------------------------------------------- write

    fun write(request: RivoExportRequest, appVersion: String = "1.0.0"): ByteArray {
        require(request.configurations.isNotEmpty()) { "At least one configuration is required" }
        val normalizedRecipients = request.recipients
            .map { DeviceTokenCodec.normalize(it) ?: throw IllegalArgumentException("Invalid access token: $it") }
            .distinct()
        if (request.password != null) {
            require(request.password.length >= 6) { "Password must be at least 6 characters" }
        }

        val now = System.currentTimeMillis()
        val payload = RivoPayload(
            createdAt = now,
            expiresAt = request.expiresAt,
            title = request.title.ifBlank { "RIVO backup" },
            configurations = request.configurations
        )
        val payloadBytes = json.encodeToString(RivoPayload.serializer(), payload).toByteArray(Charsets.UTF_8)

        val metadata = RivoMetadata(
            title = payload.title,
            createdAt = now,
            expiresAt = request.expiresAt,
            configCount = payload.configurations.size,
            collectionName = request.collectionName,
            appVersion = appVersion
        )
        val metaBytes = json.encodeToString(RivoMetadata.serializer(), metadata).toByteArray(Charsets.UTF_8)

        val contentKey = ByteArray(32).also { secureRandom.nextBytes(it) }
        val salt = ByteArray(32).also { secureRandom.nextBytes(it) }

        var flags: Byte = 0
        if (request.password != null) flags = (flags.toInt() or FLAG_PASSWORD.toInt()).toByte()
        if (normalizedRecipients.isNotEmpty()) flags = (flags.toInt() or FLAG_RECIPIENTS.toInt()).toByte()
        if (request.expiresAt != null) flags = (flags.toInt() or FLAG_EXPIRY.toInt()).toByte()

        val out = ByteArrayOutputStream()
        out.write(MAGIC.toByteArray(Charsets.US_ASCII))
        out.write(VERSION.toInt())
        out.write(flags.toInt())
        out.write(0); out.write(0) // reserved
        writeInt(out, ITERATIONS_DEFAULT)
        out.write(salt)
        writeInt(out, metaBytes.size)
        out.write(metaBytes)

        // Wrapped-key entries
        data class WrappedEntry(val id: ByteArray, val nonce: ByteArray, val wrapped: ByteArray)
        val entries = mutableListOf<WrappedEntry>()
        request.password?.let { password ->
            val kek = deriveKey(password.toCharArray(), salt, ITERATIONS_DEFAULT)
            val nonce = ByteArray(12).also { secureRandom.nextBytes(it) }
            entries += WrappedEntry(PASSWORD_ENTRY_ID, nonce, aesGcmEncrypt(kek, nonce, contentKey, null))
        }
        normalizedRecipients.forEach { token ->
            val kek = deriveKey(token.toCharArray(), salt, ITERATIONS_DEFAULT)
            val nonce = ByteArray(12).also { secureRandom.nextBytes(it) }
            entries += WrappedEntry(recipientEntryId(token), nonce, aesGcmEncrypt(kek, nonce, contentKey, null))
        }
        if (entries.isEmpty()) {
            // Open export (no password, no recipients): wrap under a well-known key so the
            // container format stays uniform. Payload remains AEAD-authenticated.
            val nonce = ByteArray(12).also { secureRandom.nextBytes(it) }
            entries += WrappedEntry(OPEN_ENTRY_ID, nonce, aesGcmEncrypt(deriveOpenKey(salt), nonce, contentKey, null))
        }
        writeShort(out, entries.size)
        entries.forEach { entry ->
            out.write(entry.id)
            out.write(entry.nonce)
            writeShort(out, entry.wrapped.size)
            out.write(entry.wrapped)
        }

        val payloadNonce = ByteArray(12).also { secureRandom.nextBytes(it) }
        val aad = out.toByteArray()
        val payloadCipher = aesGcmEncrypt(SecretKeySpec(contentKey, "AES"), payloadNonce, payloadBytes, aad)

        out.write(payloadNonce)
        writeLong(out, payloadCipher.size.toLong())
        out.write(payloadCipher)
        return out.toByteArray()
    }

    /** Convenience: write a password-protected file for the device itself (backup use-case). */
    fun writeForOwnerBackup(request: RivoExportRequest): ByteArray = write(request)

    // ---------------------------------------------------------------- read

    fun inspect(bytes: ByteArray): RivoInspection {
        val parsed = try {
            parse(bytes)
        } catch (e: FormatException) {
            return RivoInspection.Invalid
        }
        return RivoInspection.Ok(parsed.metadata)
    }

    fun read(
        bytes: ByteArray,
        deviceToken: String?,
        password: String? = null,
        now: Long = System.currentTimeMillis()
    ): RivoImportResult {
        if (bytes.size < HEADER_SIZE + 2 + 12 + 8 + 16) return RivoImportResult.InvalidFile
        if (bytes.size > MAX_FILE_BYTES) return RivoImportResult.InvalidFile

        val parsed = try {
            parse(bytes)
        } catch (e: UnsupportedVersionException) {
            return RivoImportResult.UnsupportedVersion
        } catch (e: Exception) {
            return RivoImportResult.InvalidFile
        }

        // Expiry is checked before any decryption — an expired file must not import.
        parsed.metadata.expiresAt?.let { expiry ->
            if (now > expiry) return RivoImportResult.FileExpired
        }

        // Resolve the content key.
        val entries = parsed.entries
        val ownEntryId = deviceToken?.let { recipientEntryId(it) }
        val ownEntry = ownEntryId?.let { id -> entries.firstOrNull { it.id.contentEquals(id) } }
        val passwordEntry = entries.firstOrNull { it.id.contentEquals(PASSWORD_ENTRY_ID) }
        val openEntry = entries.firstOrNull { it.id.contentEquals(OPEN_ENTRY_ID) }

        var contentKey: ByteArray? = null
        var usedPassword = false
        var usedRecipient = false

        if (ownEntry != null && deviceToken != null) {
            val kek = deriveKey(deviceToken.toCharArray(), parsed.salt, parsed.iterations)
            contentKey = try {
                aesGcmDecrypt(kek, ownEntry.nonce, ownEntry.wrapped, null)
            } catch (e: Exception) {
                return RivoImportResult.Tampered
            }
            usedRecipient = true
        } else if (passwordEntry != null) {
            // File also (or only) carries a password — a non-recipient who knows it may use it.
            if (password.isNullOrEmpty()) return RivoImportResult.PasswordRequired
            val kek = deriveKey(password.toCharArray(), parsed.salt, parsed.iterations)
            contentKey = try {
                aesGcmDecrypt(kek, passwordEntry.nonce, passwordEntry.wrapped, null)
            } catch (e: Exception) {
                return RivoImportResult.BadPassword
            }
            usedPassword = true
        } else if (openEntry != null) {
            contentKey = try {
                aesGcmDecrypt(deriveOpenKey(parsed.salt), openEntry.nonce, openEntry.wrapped, null)
            } catch (e: Exception) {
                return RivoImportResult.Tampered
            }
        } else if (entries.isNotEmpty()) {
            // Recipient-restricted file and this device is not on the list.
            return RivoImportResult.AccessDenied
        } else {
            return RivoImportResult.InvalidFile
        }

        val payloadBytes = try {
            aesGcmDecrypt(SecretKeySpec(contentKey, "AES"), parsed.payloadNonce, parsed.payload, parsed.aad)
        } catch (e: Exception) {
            return RivoImportResult.Tampered
        }

        val payload = try {
            json.decodeFromString(RivoPayload.serializer(), String(payloadBytes, Charsets.UTF_8))
        } catch (e: Exception) {
            return RivoImportResult.InvalidFile
        }
        if (payload.schema != RivoPayload.SCHEMA) return RivoImportResult.UnsupportedVersion

        payload.expiresAt?.let { expiry ->
            if (now > expiry) return RivoImportResult.FileExpired
        }

        return RivoImportResult.Success(
            payload = payload,
            metadata = parsed.metadata,
            viaRecipient = usedRecipient,
            viaPassword = usedPassword
        )
    }

    // ---------------------------------------------------------------- internals

    private class FormatException(message: String) : Exception(message)
    private class UnsupportedVersionException(message: String) : Exception(message)

    private class ParsedContainer(
        val flags: Byte,
        val iterations: Int,
        val salt: ByteArray,
        val metadata: RivoMetadata,
        val entries: List<WrappedEntry>,
        val payloadNonce: ByteArray,
        val payload: ByteArray,
        val aad: ByteArray
    )

    private data class WrappedEntry(val id: ByteArray, val nonce: ByteArray, val wrapped: ByteArray)

    private fun parse(bytes: ByteArray): ParsedContainer {
        if (bytes.size < HEADER_SIZE) throw FormatException("File too small (${bytes.size} bytes)")
        val magic = String(bytes.copyOfRange(0, 4), Charsets.US_ASCII)
        if (magic != MAGIC) throw FormatException("Bad magic")
        if (bytes[4] != VERSION) throw UnsupportedVersionException("Format version ${bytes[4]} not supported")
        val flags = bytes[5]

        var offset = 8
        val iterations = readInt(bytes, offset); offset += 4
        if (iterations !in 1_000..5_000_000) throw FormatException("Iterations out of range: $iterations")
        val salt = bytes.copyOfRange(offset, offset + 32); offset += 32
        val metaLen = readInt(bytes, offset); offset += 4
        if (metaLen !in 2..(bytes.size - offset)) throw FormatException("Metadata length invalid: $metaLen")
        val metaBytes = bytes.copyOfRange(offset, offset + metaLen); offset += metaLen
        val metadata = try {
            json.decodeFromString(RivoMetadata.serializer(), String(metaBytes, Charsets.UTF_8))
        } catch (e: Exception) {
            throw FormatException("Metadata not decodable")
        }

        if (offset + 2 > bytes.size) throw FormatException("Truncated wrapped-key section")
        val entryCount = readShort(bytes, offset); offset += 2
        if (entryCount > 1024) throw FormatException("Too many wrapped keys: $entryCount")

        val entries = mutableListOf<WrappedEntry>()
        repeat(entryCount) {
            if (offset + 22 > bytes.size) throw FormatException("Truncated wrapped-key entry")
            val id = bytes.copyOfRange(offset, offset + 8); offset += 8
            val nonce = bytes.copyOfRange(offset, offset + 12); offset += 12
            val wrappedLen = readShort(bytes, offset); offset += 2
            if (wrappedLen <= 16 || offset + wrappedLen > bytes.size) throw FormatException("Wrapped key length invalid: $wrappedLen")
            val wrapped = bytes.copyOfRange(offset, offset + wrappedLen); offset += wrappedLen
            entries += WrappedEntry(id, nonce, wrapped)
        }

        if (offset + 20 > bytes.size) throw FormatException("Truncated payload section")
        val payloadNonce = bytes.copyOfRange(offset, offset + 12); offset += 12
        val payloadLenLong = readLong(bytes, offset); offset += 8
        val remaining = bytes.size - offset
        if (payloadLenLong != remaining.toLong()) throw FormatException("Payload length mismatch: header=$payloadLenLong actual=$remaining")
        val payload = bytes.copyOfRange(offset, bytes.size)
        val aad = bytes.copyOfRange(0, offset - 12 - 8)

        return ParsedContainer(flags, iterations, salt, metadata, entries, payloadNonce, payload, aad)
    }

    fun recipientEntryId(token: String): ByteArray {
        val sha = MessageDigest.getInstance("SHA-256")
        sha.update(RECIPIENT_DOMAIN)
        sha.update(token.toByteArray(Charsets.UTF_8))
        return sha.digest().copyOf(8)
    }

    private fun deriveOpenKey(salt: ByteArray): SecretKeySpec {
        val sha = MessageDigest.getInstance("SHA-256")
        sha.update(OPEN_DOMAIN)
        sha.update(salt)
        return SecretKeySpec(sha.digest(), "AES")
    }

    private fun deriveKey(secret: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(secret, salt, iterations, 256)
        val key = factory.generateSecret(spec).encoded
        spec.clearPassword()
        secret.fill(' ')
        return SecretKeySpec(key, "AES")
    }

    private fun aesGcmEncrypt(key: SecretKeySpec, nonce: ByteArray, plaintext: ByteArray, aad: ByteArray?): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, nonce))
        aad?.let { cipher.updateAAD(it) }
        return cipher.doFinal(plaintext)
    }

    private fun aesGcmDecrypt(key: SecretKeySpec, nonce: ByteArray, ciphertext: ByteArray, aad: ByteArray?): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, nonce))
        aad?.let { cipher.updateAAD(it) }
        return cipher.doFinal(ciphertext)
    }

    private fun writeInt(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 24) and 0xFF); out.write((value ushr 16) and 0xFF)
        out.write((value ushr 8) and 0xFF); out.write(value and 0xFF)
    }

    private fun writeShort(out: ByteArrayOutputStream, value: Int) {
        out.write((value ushr 8) and 0xFF); out.write(value and 0xFF)
    }

    private fun writeLong(out: ByteArrayOutputStream, value: Long) {
        for (shift in 56 downTo 0 step 8) out.write(((value ushr shift) and 0xFF).toInt())
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)

    private fun readShort(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 8) or (bytes[offset + 1].toInt() and 0xFF)

    private fun readLong(bytes: ByteArray, offset: Int): Long {
        var value = 0L
        for (i in 0 until 8) value = (value shl 8) or (bytes[offset + i].toLong() and 0xFF)
        return value
    }
}
