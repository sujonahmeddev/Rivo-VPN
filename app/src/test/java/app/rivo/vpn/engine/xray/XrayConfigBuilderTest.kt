package app.rivo.vpn.engine.xray

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XrayConfigBuilderTest {

    private fun config(protocol: Protocol, host: String = "example.com", port: Int = 443,
                       password: String = "pw", username: String = "u",
                       extras: Map<String, String> = emptyMap()) =
        VpnConfig(name = "t", protocol = protocol, host = host, port = port,
            username = username, password = password, extras = extras)

    private fun parse(json: String): JsonObject = Json.parseToJsonElement(json).jsonObject

    @Test
    fun `vmess outbound contains vnext user and local socks inbound`() {
        val cfg = config(Protocol.VMESS, extras = mapOf("uuid" to "12345678-1234-1234-1234-1234567890ab", "network" to "ws", "wsPath" to "/tunnel", "security" to "tls", "sni" to "edge.example.com"))
        val built = parse(XrayConfigBuilder.build(cfg, 23456))
        val inbound = built.getValue("inbounds").jsonArray.single().jsonObject
        assertEquals("socks", inbound.getValue("protocol").jsonPrimitive.content)
        assertEquals(23456, inbound.getValue("port").jsonPrimitive.int)
        assertEquals("127.0.0.1", inbound.getValue("listen").jsonPrimitive.content)
        val outbound = built.getValue("outbounds").jsonArray.single().jsonObject
        assertEquals("vmess", outbound.getValue("protocol").jsonPrimitive.content)
        val vnext = outbound.getValue("settings").jsonObject.getValue("vnext").jsonArray.single().jsonObject
        assertEquals("example.com", vnext.getValue("address").jsonPrimitive.content)
        val user = vnext.getValue("users").jsonArray.single().jsonObject
        assertEquals("12345678-1234-1234-1234-1234567890ab", user.getValue("id").jsonPrimitive.content)
        val stream = outbound.getValue("streamSettings").jsonObject
        assertEquals("ws", stream.getValue("network").jsonPrimitive.content)
        assertEquals("tls", stream.getValue("security").jsonPrimitive.content)
        assertEquals("edge.example.com", stream.getValue("tlsSettings").jsonObject.getValue("serverName").jsonPrimitive.content)
        assertEquals("/tunnel", stream.getValue("wsSettings").jsonObject.getValue("path").jsonPrimitive.content)
    }

    @Test
    fun `vless reality requires pbk and produces realitySettings`() {
        val withoutKey = config(Protocol.VLESS, extras = mapOf("uuid" to "12345678-1234-1234-1234-1234567890ab", "security" to "reality", "network" to "tcp"))
        assertTrue(XrayConfigBuilder.validate(withoutKey).any { it.contains("public key") })

        val cfg = withoutKey.copy(extras = withoutKey.extras + ("publicKey" to "abcDEF123_-xyz") + ("shortId" to "1a2b3c4d") + ("sni" to "reality.example.com"))
        assertEquals(emptyList<String>(), XrayConfigBuilder.validate(cfg))
        val outbound = parse(XrayConfigBuilder.build(cfg, 10808))
            .getValue("outbounds").jsonArray.single().jsonObject
        val stream = outbound.getValue("streamSettings").jsonObject
        assertEquals("reality", stream.getValue("security").jsonPrimitive.content)
        val reality = stream.getValue("realitySettings").jsonObject
        assertEquals("abcDEF123_-xyz", reality.getValue("publicKey").jsonPrimitive.content)
        assertEquals("1a2b3c4d", reality.getValue("shortId").jsonPrimitive.content)
        assertEquals("reality.example.com", reality.getValue("serverName").jsonPrimitive.content)
    }

    @Test
    fun `reality rejects ws transport`() {
        val cfg = config(Protocol.VLESS, extras = mapOf("uuid" to "12345678-1234-1234-1234-1234567890ab", "security" to "reality", "network" to "ws", "publicKey" to "abc"))
        assertTrue(XrayConfigBuilder.validate(cfg).any { it.contains("REALITY only supports") })
    }

    @Test
    fun `shadowsocks 2022 method requires 32 byte base64 key`() {
        val shortKey = "aGVsbG8=" // "hello" = 5 bytes
        val cfg = config(Protocol.SHADOWSOCKS_2022, password = shortKey,
            extras = mapOf("method" to "2022-blake3-aes-256-gcm"))
        assertTrue(XrayConfigBuilder.validate(cfg).any { it.contains("32 bytes") })

        val goodKey = java.util.Base64.getEncoder().encodeToString(ByteArray(32) { 7 })
        val ok = cfg.copy(password = goodKey)
        assertEquals(emptyList<String>(), XrayConfigBuilder.validate(ok))
        val outbound = parse(XrayConfigBuilder.build(ok, 10808))
            .getValue("outbounds").jsonArray.single().jsonObject
        assertEquals("2022-blake3-aes-256-gcm",
            outbound.getValue("settings").jsonObject.getValue("servers").jsonArray.single().jsonObject.getValue("method").jsonPrimitive.content)
    }

    @Test
    fun `shadowsocks legacy method is accepted`() {
        val cfg = config(Protocol.SHADOWSOCKS, password = "any-password",
            extras = mapOf("method" to "aes-256-gcm", "network" to "tcp"))
        assertEquals(emptyList<String>(), XrayConfigBuilder.validate(cfg))
    }

    @Test
    fun `wireguard outbound emits endpoint peers and noKernelTun`() {
        val priv = java.util.Base64.getEncoder().encodeToString(ByteArray(32) { 1 })
        val pub = java.util.Base64.getEncoder().encodeToString(ByteArray(32) { 2 })
        val cfg = config(Protocol.WIREGUARD, host = "wg.example.com", port = 51820,
            extras = mapOf("privateKey" to priv, "peerPublicKey" to pub, "allowedIps" to "0.0.0.0/0", "keepAlive" to "25", "mtu" to "1380", "addresses" to "10.7.0.2/32"))
        assertEquals(emptyList<String>(), XrayConfigBuilder.validate(cfg))
        val outbound = parse(XrayConfigBuilder.build(cfg, 10808))
            .getValue("outbounds").jsonArray.single().jsonObject
        assertEquals("wireguard", outbound.getValue("protocol").jsonPrimitive.content)
        val settings = outbound.getValue("settings").jsonObject
        assertEquals(priv, settings.getValue("secretKey").jsonPrimitive.content)
        assertEquals("10.7.0.2/32", settings.getValue("address").jsonArray.first().jsonPrimitive.content)
        assertEquals(1380, settings.getValue("mtu").jsonPrimitive.int)
        assertEquals("true", settings.getValue("noKernelTun").jsonPrimitive.content)
        val peer = settings.getValue("peers").jsonArray.single().jsonObject
        assertEquals("wg.example.com:51820", peer.getValue("endpoint").jsonPrimitive.content)
        assertEquals(25, peer.getValue("keepAlive").jsonPrimitive.int)
    }

    @Test
    fun `trojan outbound carries password`() {
        val cfg = config(Protocol.TROJAN, password = "s3cret",
            extras = mapOf("network" to "tcp", "security" to "tls", "sni" to "trojan.example.com"))
        assertEquals(emptyList<String>(), XrayConfigBuilder.validate(cfg))
        val outbound = parse(XrayConfigBuilder.build(cfg, 10808))
            .getValue("outbounds").jsonArray.single().jsonObject
        val server = outbound.getValue("settings").jsonObject.getValue("servers").jsonArray.single().jsonObject
        assertEquals("s3cret", server.getValue("password").jsonPrimitive.content)
    }

    @Test
    fun `raw xray mode injects local inbound and keeps user outbounds`() {
        val raw = """{"log":{"loglevel":"info"},"outbounds":[{"tag":"proxy","protocol":"freedom","settings":{}}]}"""
        val cfg = config(Protocol.RAW_XRAY, host = "unused.example.com", port = 443,
            extras = mapOf("rawJson" to raw))
        assertEquals(emptyList<String>(), XrayConfigBuilder.validate(cfg))
        val built = parse(XrayConfigBuilder.build(cfg, 19000))
        assertEquals("19000", built.getValue("inbounds").jsonArray.single().jsonObject.getValue("port").jsonPrimitive.content)
        assertEquals("freedom", built.getValue("outbounds").jsonArray.single().jsonObject.getValue("protocol").jsonPrimitive.content)
        assertEquals("info", built.getValue("log").jsonObject.getValue("loglevel").jsonPrimitive.content)
    }

    @Test
    fun `raw xray mode reports structural errors`() {
        val cfg = config(Protocol.RAW_XRAY, extras = mapOf("rawJson" to "{\"inbounds\":[]}"))
        assertTrue(XrayConfigBuilder.validate(cfg).any { it.contains("outbounds") })
    }

    @Test
    fun `invalid uuid is rejected`() {
        val cfg = config(Protocol.VMESS, extras = mapOf("uuid" to "not-a-uuid"))
        assertTrue(XrayConfigBuilder.validate(cfg).any { it.contains("UUID") })
    }

    @Test
    fun `removed transports are rejected with guidance`() {
        val cfg = config(Protocol.VLESS, extras = mapOf("uuid" to "12345678-1234-1234-1234-1234567890ab", "network" to "http"))
        assertTrue(XrayConfigBuilder.validate(cfg).any { it.contains("network must be one of") })
    }

    @Test
    fun `wireguard validation requires private key`() {
        val cfg = config(Protocol.WIREGUARD, extras = mapOf("peerPublicKey" to "abc"))
        val errors = XrayConfigBuilder.validate(cfg)
        assertTrue(errors.any { it.contains("private key") })
    }
}
