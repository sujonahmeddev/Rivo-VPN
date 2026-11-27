package app.rivo.vpn.core.security

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.engine.EngineFactory
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CredentialCipherTest {

    @Test
    fun `encrypt then decrypt round-trips`() {
        val cipher = CredentialCipher.fromSeed("device-seed-1")
        val plaintext = "hunter2 with ünicode ✓"
        val encrypted = cipher.encrypt(plaintext)
        assertTrue(encrypted.startsWith("v1:"))
        assertNotEquals(plaintext, encrypted)
        assertEquals(plaintext, cipher.decrypt(encrypted))
    }

    @Test
    fun `different devices derive different keys`() {
        val a = CredentialCipher.fromSeed("device-a")
        val b = CredentialCipher.fromSeed("device-b")
        val encrypted = a.encrypt("top secret")
        try {
            b.decrypt(encrypted)
            throw AssertionError("expected AEADBadTagException")
        } catch (expected: javax.crypto.AEADBadTagException) {
            // correct: wrong key cannot open the ciphertext
        }
    }

    @Test
    fun `tampered ciphertext is rejected`() {
        val cipher = CredentialCipher.fromSeed("device-seed-2")
        val bytes = Base64Codec.decode(cipher.encrypt("payload").removePrefix("v1:"))
        bytes[bytes.size - 3] = (bytes[bytes.size - 3].toInt() xor 0x01).toByte()
        try {
            cipher.decrypt("v1:" + Base64Codec.encode(bytes))
            throw AssertionError("expected AEADBadTagException")
        } catch (expected: javax.crypto.AEADBadTagException) {
            // correct
        }
    }

    @Test
    fun `empty string passes through unchanged`() {
        val cipher = CredentialCipher.fromSeed("device-seed-3")
        assertEquals("", cipher.encrypt(""))
        assertEquals("", cipher.decrypt(""))
    }
}

class EngineValidationTest {

    private fun config(protocol: Protocol, host: String = "vpn.example.com", port: Int = 22, username: String = "alice", password: String = "pw") =
        VpnConfig(name = "test", protocol = protocol, host = host, port = port, username = username, password = password)

    private fun validDnsttConfig() = VpnConfig(
        name = "dnstt",
        protocol = Protocol.DNSTT,
        host = "8.8.8.8",
        port = 53,
        username = "alice",
        password = "pw",
        extras = mapOf(
            "nameserver" to "t.example.com",
            "publicKey" to "a".repeat(64)
        )
    )

    @Test
    fun `ssh layer requires username and password or key`() {
        val engine = app.rivo.vpn.engine.SshTunnelEngine()
        val noPassword = config(Protocol.DNSTT, password = "")
        val validation = runBlocking { engine.validateConfiguration(noPassword) }
        assertTrue(validation.errors.any { it.contains("Password") })
    }

    @Test
    fun `ssh layer accepts a private key instead of a password`() {
        val engine = app.rivo.vpn.engine.SshTunnelEngine()
        val keyConfig = config(Protocol.DNSTT, password = "").copy(
            extras = mapOf("privateKey" to "-----BEGIN OPENSSH PRIVATE KEY-----\nabc\n-----END OPENSSH PRIVATE KEY-----")
        )
        val validation = runBlocking { engine.validateConfiguration(keyConfig) }
        assertTrue("expected valid, got ${validation.errors}", validation.valid)
    }

    @Test
    fun `ssh layer rejects bad host and port`() {
        val engine = app.rivo.vpn.engine.SshTunnelEngine()
        val validation = runBlocking { engine.validateConfiguration(config(Protocol.DNSTT, host = "", port = 0)) }
        assertTrue(!validation.valid)
    }

    @Test
    fun `dnstt engine demands nameserver and a 64-hex public key`() {
        val engine = EngineFactory.create(Protocol.DNSTT) { true }
        val validation = runBlocking { engine.validateConfiguration(config(Protocol.DNSTT)) }
        assertTrue(validation.errors.any { it.contains("Nameserver") })
        assertTrue(validation.errors.any { it.contains("Public key") })
    }

    @Test
    fun `dnstt engine accepts a fully valid configuration`() {
        val engine = EngineFactory.create(Protocol.DNSTT) { true }
        val validation = runBlocking { engine.validateConfiguration(validDnsttConfig()) }
        assertTrue("expected valid, got ${validation.errors}", validation.valid)
    }

    @Test
    fun `dnstt engine fails honestly, never fake success`() {
        // No dnstt binary exists in the unit-test environment, so connect()
        // must report an explained failure — never a simulated success.
        val engine = EngineFactory.create(Protocol.DNSTT) { true }
        val result = runBlocking { engine.connect(validDnsttConfig()) }
        assertTrue("engine must not fake success", !result.success)
        assertTrue("failure must explain why", !result.error.isNullOrBlank())
    }
}
