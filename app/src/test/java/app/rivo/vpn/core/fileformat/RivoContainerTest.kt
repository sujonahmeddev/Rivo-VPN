package app.rivo.vpn.core.fileformat

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.core.security.DeviceTokenCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

private fun testConfig(name: String = "Test config", host: String = "vpn.example.com", port: Int = 22, password: String = "s3cret-password") =
    VpnConfig(
        name = name,
        protocol = Protocol.DNSTT,
        host = host,
        port = port,
        username = "alice",
        password = password,
        extras = mapOf("keepAlive" to "30", "privateKey" to "-----BEGIN OPENSSH PRIVATE KEY-----\nabc\n-----END OPENSSH PRIVATE KEY-----")
    )

class RivoContainerTest {

    @Test
    fun `roundtrip - write then read returns the same configurations`() {
        val configs = listOf(testConfig("Alpha"), testConfig("Beta", host = "beta.example.com", port = 8080))
        val bytes = RivoContainer.write(RivoExportRequest(title = "roundtrip", configurations = configs))
        val result = RivoContainer.read(bytes, deviceToken = "unused", password = null)
        assertTrue(result is RivoImportResult.Success)
        result as RivoImportResult.Success
        assertEquals(2, result.payload.configurations.size)
        assertEquals("roundtrip", result.payload.title)
        val alpha = result.payload.configurations.first { it.name == "Alpha" }
        assertEquals("vpn.example.com", alpha.host)
        assertEquals("s3cret-password", alpha.password)
        assertTrue(alpha.extras["privateKey"]!!.contains("PRIVATE KEY"))
    }

    @Test
    fun `encrypted payload does not leak the password in plaintext`() {
        val bytes = RivoContainer.write(RivoExportRequest(title = "noleak", configurations = listOf(testConfig())))
        val asString = String(bytes, Charsets.ISO_8859_1)
        assertFalse("password must not appear in the container", asString.contains("s3cret-password"))
        assertFalse("private key material must not appear in the container", asString.contains("PRIVATE KEY"))
    }

    @Test
    fun `password protected file requires the password`() {
        val bytes = RivoContainer.write(RivoExportRequest(title = "pw", configurations = listOf(testConfig()), password = "correct horse battery staple"))
        assertEquals(RivoImportResult.PasswordRequired, RivoContainer.read(bytes, deviceToken = "tok", password = null))
        assertEquals(RivoImportResult.BadPassword, RivoContainer.read(bytes, deviceToken = "tok", password = "wrong password"))
        val ok = RivoContainer.read(bytes, deviceToken = "tok", password = "correct horse battery staple")
        assertTrue(ok is RivoImportResult.Success)
        assertTrue((ok as RivoImportResult.Success).viaPassword)
    }

    @Test
    fun `tampering with any byte fails the integrity check`() {
        val bytes = RivoContainer.write(RivoExportRequest(title = "integrity", configurations = listOf(testConfig())))
        // Flip one byte near the middle of the ciphertext (after the header).
        val tampered = bytes.copyOf().also { it[it.size / 2] = (it[it.size / 2].toInt() xor 0x20).toByte() }
        val result = RivoContainer.read(tampered, deviceToken = "tok", password = null)
        assertTrue(
            "tampered file must be rejected, got $result",
            result is RivoImportResult.Tampered || result is RivoImportResult.InvalidFile
        )
    }

    @Test
    fun `invalid magic is rejected as an invalid file`() {
        val bytes = RivoContainer.write(RivoExportRequest(title = "magic", configurations = listOf(testConfig())))
        val bad = bytes.copyOf().also { it[0] = 'X'.code.toByte() }
        assertEquals(RivoImportResult.InvalidFile, RivoContainer.read(bad, deviceToken = "tok", password = null))
    }

    @Test
    fun `truncated file is rejected gracefully`() {
        val bytes = RivoContainer.write(RivoExportRequest(title = "trunc", configurations = listOf(testConfig())))
        val truncated = bytes.copyOf(bytes.size / 3)
        val result = RivoContainer.read(truncated, deviceToken = "tok", password = null)
        assertTrue(result is RivoImportResult.InvalidFile || result is RivoImportResult.Tampered)
    }

    @Test
    fun `expired file cannot be read even with the right password`() {
        val bytes = RivoContainer.write(
            RivoExportRequest(title = "exp", configurations = listOf(testConfig()), password = "pw12345", expiresAt = System.currentTimeMillis() - 60_000)
        )
        assertEquals(RivoImportResult.FileExpired, RivoContainer.read(bytes, deviceToken = "tok", password = "pw12345"))
    }

    @Test
    fun `recipient-restricted file opens only on an authorized device`() {
        val recipient = DeviceTokenCodec.tokenFromSeed("recipient-device-seed")
        val intruder = DeviceTokenCodec.tokenFromSeed("somebody-elses-seed")
        val bytes = RivoContainer.write(
            RivoExportRequest(title = "restricted", configurations = listOf(testConfig()), recipients = listOf(recipient))
        )
        val denied = RivoContainer.read(bytes, deviceToken = intruder, password = null)
        assertEquals(RivoImportResult.AccessDenied, denied)
        val allowed = RivoContainer.read(bytes, deviceToken = recipient, password = null)
        assertTrue(allowed is RivoImportResult.Success)
        assertTrue((allowed as RivoImportResult.Success).viaRecipient)
    }

    @Test
    fun `when both recipient and password are set, either one opens the file`() {
        // Entries wrap the same content key independently (OpenPGP/age-style recipients).
        val recipient = DeviceTokenCodec.tokenFromSeed("combo-recipient")
        val bytes = RivoContainer.write(
            RivoExportRequest(title = "combo", configurations = listOf(testConfig()), recipients = listOf(recipient), password = "combo-password-1")
        )
        // A recipient opens the file without knowing the password.
        val viaRecipient = RivoContainer.read(bytes, deviceToken = recipient, password = null)
        assertTrue(viaRecipient is RivoImportResult.Success)
        assertTrue((viaRecipient as RivoImportResult.Success).viaRecipient)
        // A non-recipient who knows the password opens it with the password.
        val otherDevice = DeviceTokenCodec.tokenFromSeed("combo-other-device")
        val viaPassword = RivoContainer.read(bytes, deviceToken = otherDevice, password = "combo-password-1")
        assertTrue(viaPassword is RivoImportResult.Success)
        assertTrue((viaPassword as RivoImportResult.Success).viaPassword)
        // Without the password or the recipient token, the file cannot be opened.
        assertEquals(RivoImportResult.PasswordRequired, RivoContainer.read(bytes, deviceToken = otherDevice, password = null))
    }

    @Test
    fun `unsupported format version is rejected`() {
        val bytes = RivoContainer.write(RivoExportRequest(title = "ver", configurations = listOf(testConfig())))
        // VERSION byte position is right after the 4-byte magic.
        val bumped = bytes.copyOf().also { it[4] = 99 }
        assertEquals(RivoImportResult.UnsupportedVersion, RivoContainer.read(bumped, deviceToken = "tok", password = null))
    }

    @Test
    fun `empty configuration list cannot be written`() {
        try {
            RivoContainer.write(RivoExportRequest(title = "x", configurations = emptyList()))
            throw AssertionError("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `invalid recipient token cannot be written`() {
        try {
            RivoContainer.write(RivoExportRequest(title = "x", configurations = listOf(testConfig()), recipients = listOf("not-a-token")))
            throw AssertionError("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `random garbage bytes never crash the reader`() {
        val random = java.util.Random(12345)
        repeat(20) {
            val junk = ByteArray(1 + random.nextInt(512)).also { random.nextBytes(it) }
            val result = RivoContainer.read(junk, deviceToken = "tok", password = "pw")
            assertTrue(result !is RivoImportResult.Success)
        }
    }
}

class RivoDuplicateDetectionTest {

    @Test
    fun `identical configurations produce the same fingerprint`() {
        val a = testConfig("One")
        val b = a.copy(id = "different-id", name = "Renamed")
        assertEquals(DuplicateFinder.fingerprint(a), DuplicateFinder.fingerprint(b))
    }

    @Test
    fun `different port or host produces a different fingerprint`() {
        val a = testConfig("One")
        assertTrue(DuplicateFinder.fingerprint(a) != DuplicateFinder.fingerprint(a.copy(host = "other.example.com")))
        assertTrue(DuplicateFinder.fingerprint(a) != DuplicateFinder.fingerprint(a.copy(port = 2222)))
    }

    @Test
    fun `merge import separates duplicates from new configs`() {
        val existing = listOf(testConfig("Existing"))
        val incoming = listOf(
            testConfig("Existing again"),     // same endpoint → duplicate
            testConfig("Fresh", host = "fresh.example.com")
        )
        val outcome = mergeImport(existing, incoming, skipDuplicates = true)
        assertEquals(listOf("Fresh"), outcome.toInsert.map { it.name })
        assertEquals(1, outcome.duplicates.size)
    }

    @Test
    fun `duplicate entries within the same batch are de-duplicated`() {
        val incoming = (1..3).map { testConfig("Batch copy $it") }
        val outcome = mergeImport(emptyList(), incoming, skipDuplicates = true)
        assertEquals(1, outcome.toInsert.size)
    }
}

class DeviceTokenCodecTest {

    @Test
    fun `token generation is deterministic`() {
        assertEquals(DeviceTokenCodec.tokenFromSeed("seed-a"), DeviceTokenCodec.tokenFromSeed("seed-a"))
        assertTrue(DeviceTokenCodec.tokenFromSeed("seed-a") != DeviceTokenCodec.tokenFromSeed("seed-b"))
    }

    @Test
    fun `token matches the published format`() {
        val token = DeviceTokenCodec.tokenFromSeed("format-check")
        assertTrue(DeviceTokenCodec.TOKEN_REGEX.matches(token))
    }

    @Test
    fun `normalize accepts lowercase and spaces, rejects junk`() {
        val token = DeviceTokenCodec.tokenFromSeed("normalize-me")
        val messy = token.lowercase().replace("-", " ")
        assertEquals(token, DeviceTokenCodec.normalize("  $messy  "))
        assertNull(DeviceTokenCodec.normalize("hello world"))
        assertNull(DeviceTokenCodec.normalize("RIVO1-ZZZZ-0000"))
    }

    @Test
    fun `blank seeds are rejected`() {
        try {
            DeviceTokenCodec.tokenFromSeed("")
            throw AssertionError("expected IllegalArgumentException")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `fingerprint is stable and does not contain the token`() {
        val token = DeviceTokenCodec.tokenFromSeed("fingerprint-seed")
        val fp = DeviceTokenCodec.fingerprint(token)
        assertEquals(fp, DeviceTokenCodec.fingerprint(token))
        assertFalse(fp.contains(token))
    }
}
