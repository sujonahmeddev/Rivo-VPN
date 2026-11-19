package app.rivo.vpn.net.parsers

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.net.tools.DnsPacket
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import app.rivo.vpn.core.security.Base64Codec

class ShareLinkParserTest {

    @Test
    fun `vmess link parses host, port, uuid`() {
        val payload = """{"v":"2","ps":"My Server","add":"vmess.example.com","port":"443","id":"12345678-1234-1234-1234-1234567890ab","aid":"0","scy":"auto","net":"ws","type":"none","host":"cdn.example.com","path":"/tunnel","tls":"tls","sni":"sni.example.com"}"""
        val link = "vmess://" + Base64Codec.encode(payload.toByteArray(Charsets.UTF_8))
        when (val result = ShareLinkParser.parse(link)) {
            is ShareLinkResult.Success -> {
                val config = result.configs.single()
                assertEquals(Protocol.VMESS, config.protocol)
                assertEquals("vmess.example.com", config.host)
                assertEquals(443, config.port)
                assertEquals("12345678-1234-1234-1234-1234567890ab", config.extras["uuid"])
                assertEquals("ws", config.extras["network"])
                assertEquals("/tunnel", config.extras["wsPath"])
                assertEquals("cdn.example.com", config.extras["wsHost"])
                assertEquals("tls", config.extras["security"])
            }
            is ShareLinkResult.Error -> throw AssertionError("expected success, got ${result.message}")
        }
    }

    @Test
    fun `vless link parses uuid, sni and network`() {
        val link = "vless://12345678-1234-1234-1234-1234567890ab@vless.example.com:8443?type=ws&path=%2Fws&security=tls&sni=edge.example.com#My%20Node"
        when (val result = ShareLinkParser.parse(link)) {
            is ShareLinkResult.Success -> {
                val config = result.configs.single()
                assertEquals(Protocol.VLESS, config.protocol)
                assertEquals("vless.example.com", config.host)
                assertEquals(8443, config.port)
                assertEquals("ws", config.extras["network"])
                assertEquals("/ws", config.extras["wsPath"])
                assertEquals("edge.example.com", config.extras["sni"])
                assertEquals("My Node", config.name)
            }
            is ShareLinkResult.Error -> throw AssertionError("expected success, got ${result.message}")
        }
    }

    @Test
    fun `trojan link parses password and sni`() {
        val link = "trojan://topsecret@trojan.example.com:443?security=tls&sni=trojan.example.com#TrojanNode"
        when (val result = ShareLinkParser.parse(link)) {
            is ShareLinkResult.Success -> {
                val config = result.configs.single()
                assertEquals(Protocol.TROJAN, config.protocol)
                assertEquals("topsecret", config.password)
                assertEquals("trojan.example.com", config.host)
                assertEquals(443, config.port)
            }
            is ShareLinkResult.Error -> throw AssertionError("expected success, got ${result.message}")
        }
    }

    @Test
    fun `shadowsocks sip002 link parses method and password`() {
        val userInfo = Base64Codec.encode("aes-256-gcm:ss-password-1".toByteArray(Charsets.UTF_8)).trimEnd('=')
        val link = "ss://$userInfo@ss.example.com:8388#ShadowNode"
        when (val result = ShareLinkParser.parse(link)) {
            is ShareLinkResult.Success -> {
                val config = result.configs.single()
                assertEquals(Protocol.SHADOWSOCKS, config.protocol)
                assertEquals("ss.example.com", config.host)
                assertEquals(8388, config.port)
                assertEquals("aes-256-gcm", config.extras["method"])
                assertEquals("ss-password-1", config.password)
            }
            is ShareLinkResult.Error -> throw AssertionError("expected success, got ${result.message}")
        }
    }

    @Test
    fun `garbage input returns an error, never crashes`() {
        assertTrue(ShareLinkParser.parse("") is ShareLinkResult.Error)
        assertTrue(ShareLinkParser.parse("not a link at all") is ShareLinkResult.Error)
        assertTrue(ShareLinkParser.parse("vmess://!!!notbase64!!!") is ShareLinkResult.Error)
    }
}

class WireGuardConfParserTest {

    private val conf = """
        [Interface]
        PrivateKey = cPrivateKeyBase64ValueHere1234567890ab==
        Address = 10.10.0.2/32
        DNS = 1.1.1.1, 1.0.0.1
        MTU = 1420

        [Peer]
        PublicKey = cPeerKeyBase64ValueHere1234567890abcde==
        AllowedIPs = 0.0.0.0/0, ::/0
        Endpoint = wg.example.com:51820
        PersistentKeepalive = 25
    """.trimIndent()

    @Test
    fun `wg-quick conf parses into a wireguard config`() {
        when (val result = WireGuardConfParser.parse(conf, name = "wg-test")) {
            is WireGuardConfResult.Success -> {
                val config = result.config
                assertEquals(Protocol.WIREGUARD, config.protocol)
                assertEquals("wg.example.com", config.host)
                assertEquals(51820, config.port)
                assertEquals("cPrivateKeyBase64ValueHere1234567890ab==", config.extras["privateKey"])
                assertEquals("cPeerKeyBase64ValueHere1234567890abcde==", config.extras["peerPublicKey"])
                assertTrue(config.extras["allowedIps"]!!.contains("0.0.0.0/0"))
                assertEquals("1.1.1.1, 1.0.0.1", config.extras["dns"])
            }
            is WireGuardConfResult.Error -> throw AssertionError("expected success, got ${result.message}")
        }
    }

    @Test
    fun `missing peer endpoint is an error`() {
        val broken = "[Interface]\nPrivateKey = abc\n"
        assertTrue(WireGuardConfParser.parse(broken) is WireGuardConfResult.Error)
    }
}

class DnsPacketTest {

    @Test
    fun `build query writes the header and labels`() {
        val query = DnsPacket.buildQuery(0x1234, "example.com", DnsPacket.TYPE_A)
        assertEquals(0x12.toByte(), query[0])
        assertEquals(0x34.toByte(), query[1])
        assertEquals(0, query[4].toInt())
        assertEquals(1, query[5].toInt()) // QDCOUNT = 1
        val text = String(query, Charsets.ISO_8859_1)
        assertTrue(text.contains("example"))
        assertTrue(text.contains("com"))
    }

    @Test
    fun `response parser reads a hand-built NOERROR answer`() {
        val question = java.io.ByteArrayOutputStream()
        for (label in listOf("example", "com")) {
            question.write(label.length)
            question.write(label.toByteArray(Charsets.US_ASCII))
        }
        question.write(0)
        u16(question, DnsPacket.TYPE_A)   // QTYPE A
        u16(question, 1)                   // QCLASS IN

        val answer = java.io.ByteArrayOutputStream()
        answer.write(0xC0); answer.write(0x0C) // name pointer → offset 12
        u16(answer, DnsPacket.TYPE_A)
        u16(answer, 1)
        answer.write(0); answer.write(0); answer.write(0x01); answer.write(0x2C) // TTL = 300
        u16(answer, 4)                      // RDLENGTH
        answer.write(93); answer.write(184); answer.write(216); answer.write(34)

        val header = java.io.ByteArrayOutputStream()
        u16(header, 0x1234)
        u16(header, 0x8180) // standard response, recursion available, NOERROR
        u16(header, 1)      // QDCOUNT
        u16(header, 1)      // ANCOUNT
        u16(header, 0)
        u16(header, 0)

        val packet = header.toByteArray() + question.toByteArray() + answer.toByteArray()
        val response = DnsPacket.parseResponse(packet)
        assertEquals(0, response.rCode)
        assertEquals(1, response.answers.size)
        assertEquals("93.184.216.34", response.answers[0].value)
        assertEquals(300L, response.answers[0].ttl)
        assertEquals("example.com", response.answers[0].name)
    }

    @Test
    fun `nxdomain response parses with rcode 3`() {
        val question = "example.com".split('.').fold(java.io.ByteArrayOutputStream()) { out, label ->
            out.write(label.length); out.write(label.toByteArray(Charsets.US_ASCII)); out
        }
        question.write(0); u16(question, 1); u16(question, 1)
        val header = java.io.ByteArrayOutputStream()
        u16(header, 0xBEEF); u16(header, 0x8183); u16(header, 1); u16(header, 0); u16(header, 0); u16(header, 0)
        val packet = header.toByteArray() + question.toByteArray()
        val response = DnsPacket.parseResponse(packet)
        assertEquals(3, response.rCode)
        assertTrue(response.answers.isEmpty())
    }

    private fun u16(out: java.io.ByteArrayOutputStream, v: Int) {
        out.write(v ushr 8); out.write(v and 0xFF)
    }
}
