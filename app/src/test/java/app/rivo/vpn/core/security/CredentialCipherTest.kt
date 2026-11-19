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

    @Test
    fun `ssh engine requires username and password or key`() {
        val engine = EngineFactory.create(Protocol.SSH) { true }
        val noPassword = config(Protocol.SSH, password = "")
        val validation = runBlocking { engine.validateConfiguration(noPassword) }
        assertTrue(validation.errors.any { it.contains("Password") })
    }

    @Test
    fun `ssh engine accepts a private key instead of a password`() {
        val engine = EngineFactory.create(Protocol.SSH) { true }
        val keyConfig = config(Protocol.SSH, password = "").copy(
            extras = mapOf("privateKey" to "-----BEGIN OPENSSH PRIVATE KEY-----\nabc\n-----END OPENSSH PRIVATE KEY-----")
        )
        val validation = runBlocking { engine.validateConfiguration(keyConfig) }
        assertTrue("expected valid, got ${validation.errors}", validation.valid)
    }

    @Test
    fun `ssh engine rejects bad host and port`() {
        val engine = EngineFactory.create(Protocol.SSH) { true }
        val validation = runBlocking { engine.validateConfiguration(config(Protocol.SSH, host = "", port = 0)) }
        assertTrue(!validation.valid)
    }

    @Test
    fun `xray engine demands uuid for vmess`() {
        val engine = EngineFactory.create(Protocol.VMESS) { true }
        val validation = runBlocking { engine.validateConfiguration(config(Protocol.VMESS)) }
        assertTrue(validation.errors.any { it.contains("uuid") })
    }

    @Test
    fun `wireguard engine demands base64 keys of 32 bytes`() {
        val engine = EngineFactory.create(Protocol.WIREGUARD) { true }
        val validation = runBlocking { engine.validateConfiguration(config(Protocol.WIREGUARD)) }
        assertTrue(validation.errors.any { it.contains("private key", ignoreCase = true) })
    }

    @Test
    fun `not-bundled engines fail honestly, never fake success`() {
        // Even with a perfectly valid configuration, connect() must report failure — never a simulated success.
        val protocols = listOf(Protocol.VMESS, Protocol.VLESS, Protocol.TROJAN, Protocol.SHADOWSOCKS, Protocol.SHADOWSOCKSR, Protocol.WIREGUARD, Protocol.OPENVPN, Protocol.SLOWDNS, Protocol.DNSTT, Protocol.SSL_TLS)
        protocols.forEach { protocol ->
            val engine = EngineFactory.create(protocol) { true }
            val validConfig = config(protocol).copy(password = "secret", extras = mapOf(
                "uuid" to "12345678-1234-1234-1234-1234567890ab",
                "method" to "aes-256-gcm",
                "privateKey" to "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                "peerPublicKey" to "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
                "allowedIps" to "0.0.0.0/0",
                "nameserver" to "8.8.8.8",
                "publicKey" to "key"
            ))
            val result = kotlinx.coroutines.runBlocking { engine.connect(validConfig) }
            assertTrue("engine for $protocol must not fake success", !result.success)
            assertTrue("failure must explain why", !result.error.isNullOrBlank())
        }
    }
}
