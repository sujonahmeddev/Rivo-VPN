package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.net.parsers.ShareLinkParser
import app.rivo.vpn.net.parsers.ShareLinkResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

/**
 * Loopback integration tests for the built-in proxy engines.
 *
 * These run REAL wire protocols against minimal in-test servers on 127.0.0.1:
 * the engine performs its genuine SOCKS5/SOCKS4/HTTP-CONNECT handshake and the
 * test verifies byte-level traffic through the resulting stream. This verifies
 * the engine + handshake + stream path (ENGINE VERIFIED). It does NOT verify
 * the Android TUN/VpnService path — that remains NOT TESTED (no device).
 */
class ProxyEngineIntegrationTest {

    private val executor = Executors.newCachedThreadPool { r -> Thread(r, "proxy-test").apply { isDaemon = true } }

    // ------------------------------------------------------------ helpers

    private fun pipe(from: InputStream, to: OutputStream) {
        executor.execute {
            try {
                val buf = ByteArray(8192)
                while (true) {
                    val n = from.read(buf)
                    if (n < 0) break
                    to.write(buf, 0, n); to.flush()
                }
            } catch (_: Exception) {
            } finally {
                runCatching { to.close() }
            }
        }
    }

    /** TCP echo server; returns its port. */
    private fun startEchoServer(): Int {
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        executor.execute {
            while (!server.isClosed) {
                val client = try { server.accept() } catch (_: Exception) { break }
                pipe(client.getInputStream(), client.getOutputStream())
            }
        }
        return server.localPort
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var off = 0
        while (off < count) {
            val n = input.read(buf, off, count - off)
            if (n < 0) throw IOException("eof")
            off += n
        }
        return buf
    }

    private fun connectThrough(server: Socket, targetHost: String, targetPort: Int) {
        val target = Socket(targetHost, targetPort)
        pipe(server.getInputStream(), target.getOutputStream())
        pipe(target.getInputStream(), server.getOutputStream())
    }

    /** Minimal SOCKS5 server. requireAuth=null → no-auth only; else username→password map. */
    private fun startSocks5Server(requireAuth: Map<String, String>?): Int {
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        executor.execute {
            while (!server.isClosed) {
                val client = try { server.accept() } catch (_: Exception) { break }
                executor.execute { handleSocks5(client, requireAuth) }
            }
        }
        return server.localPort
    }

    private fun handleSocks5(client: Socket, requireAuth: Map<String, String>?) {
        try {
            val inp = client.getInputStream(); val out = client.getOutputStream()
            val head = readExact(inp, 2)
            val methods = readExact(inp, head[1].toInt() and 0xFF)
            if (requireAuth == null) {
                if (!methods.contains(0.toByte())) { out.write(byteArrayOf(0x05, 0xFF.toByte())); return }
                out.write(byteArrayOf(0x05, 0x00)); out.flush()
            } else {
                if (!methods.contains(2.toByte())) { out.write(byteArrayOf(0x05, 0xFF.toByte())); return }
                out.write(byteArrayOf(0x05, 0x02)); out.flush()
                val authHead = readExact(inp, 2)
                val user = String(readExact(inp, authHead[1].toInt() and 0xFF), Charsets.UTF_8)
                val passLen = readExact(inp, 1)[0].toInt() and 0xFF
                val pass = String(readExact(inp, passLen), Charsets.UTF_8)
                if (requireAuth[user] != pass) { out.write(byteArrayOf(0x01, 0x01)); out.flush(); return }
                out.write(byteArrayOf(0x01, 0x00)); out.flush()
            }
            val req = readExact(inp, 4)
            val atyp = req[3].toInt()
            val host = when (atyp) {
                0x01 -> readExact(inp, 4).joinToString(".") { (it.toInt() and 0xFF).toString() }
                0x03 -> { val len = readExact(inp, 1)[0].toInt() and 0xFF; String(readExact(inp, len), Charsets.UTF_8) }
                else -> return
            }
            val portBytes = readExact(inp, 2)
            val port = ((portBytes[0].toInt() and 0xFF) shl 8) or (portBytes[1].toInt() and 0xFF)
            out.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1, 0, 0)); out.flush()
            connectThrough(client, host, port)
        } catch (_: Exception) {
            runCatching { client.close() }
        }
    }

    /** Minimal SOCKS4/4a server (CONNECT only). */
    private fun startSocks4Server(): Int {
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        executor.execute {
            while (!server.isClosed) {
                val client = try { server.accept() } catch (_: Exception) { break }
                executor.execute {
                    try {
                        val inp = client.getInputStream(); val out = client.getOutputStream()
                        val req = readExact(inp, 8)
                        // consume null-terminated userid
                        while (inp.read() > 0) { /* until 0 */ }
                        var host = req.slice(4..7).joinToString(".") { (it.toInt() and 0xFF).toString() }
                        if (req[4].toInt() == 0 && req[7].toInt() != 0) {
                            // SOCKS4a: null-terminated domain follows the userid
                            val sb = StringBuilder()
                            while (true) { val b = inp.read(); if (b <= 0) break; sb.append(b.toChar()) }
                            host = sb.toString()
                        }
                        val port = ((req[2].toInt() and 0xFF) shl 8) or (req[3].toInt() and 0xFF)
                        out.write(byteArrayOf(0x00, 0x5A, req[2], req[3], req[4], req[5], req[6], req[7])); out.flush()
                        connectThrough(client, host, port)
                    } catch (_: Exception) {
                        runCatching { client.close() }
                    }
                }
            }
        }
        return server.localPort
    }

    /** Minimal HTTP CONNECT proxy; expectedAuth=null → no auth, else required Basic value. */
    private fun startHttpProxyServer(expectedAuth: String?): Int {
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        executor.execute {
            while (!server.isClosed) {
                val client = try { server.accept() } catch (_: Exception) { break }
                executor.execute {
                    try {
                        val inp = client.getInputStream(); val out = client.getOutputStream()
                        val sb = StringBuilder()
                        val buf = ByteArray(1)
                        while (!sb.endsWith("\r\n\r\n") && sb.length < 16384) {
                            val n = inp.read(buf); if (n < 0) break; sb.append(buf[0].toInt().toChar())
                        }
                        val request = sb.toString()
                        val firstLine = request.substringBefore("\r\n")
                        val target = firstLine.split(" ")[1]
                        val host = target.substringBefore(":"); val port = target.substringAfter(":").toInt()
                        if (expectedAuth != null && !request.contains("Proxy-Authorization: Basic $expectedAuth")) {
                            out.write("HTTP/1.1 407 Proxy Authentication Required\r\n\r\n".toByteArray()); out.flush()
                            runCatching { client.close() }
                        } else {
                            out.write("HTTP/1.1 200 OK\r\n\r\n".toByteArray()); out.flush()
                            connectThrough(client, host, port)
                        }
                    } catch (_: Exception) {
                        runCatching { client.close() }
                    }
                }
            }
        }
        return server.localPort
    }

    private fun socksConfig(port: Int, username: String = "", password: String = "", version: String? = null) = VpnConfig(
        name = "test", protocol = Protocol.SOCKS_PROXY, host = "127.0.0.1", port = port,
        username = username, password = password,
        extras = if (version == null) emptyMap() else mapOf("socksVersion" to version)
    )

    private fun assertEcho(engine: TunnelEngine, echoPort: Int) {
        runBlocking {
            try {
                val stream = engine.openStream("127.0.0.1", echoPort)
                val payload = "rivo-loopback-check".toByteArray(Charsets.UTF_8)
                stream.output.write(payload); stream.output.flush()
                val reply = readExact(stream.input, payload.size)
                assertEquals(String(payload, Charsets.UTF_8), String(reply, Charsets.UTF_8))
                stream.close()
            } catch (e: Exception) {
                throw AssertionError(
                    "echo through ${engine.protocol} failed: ${e.javaClass.simpleName}: ${e.message}; " +
                        "engine status=${engine.getStatus()}; engine logs=${engine.getLogs().map { "${it.level}:${it.message}" }}",
                    e
                )
            }
        }
    }

    // ------------------------------------------------------------ SOCKS5

    @Test(timeout = 30_000)
    fun `socks5 no-auth handshake and traffic`() {
        val echoPort = startEchoServer()
        val proxyPort = startSocks5Server(null)
        val engine = EngineFactory.create(Protocol.SOCKS_PROXY) { true }
        runBlocking {
            val result = engine.connect(socksConfig(proxyPort))
            assertTrue("connect failed: ${result.error}", result.success)
        }
        assertEcho(engine, echoPort)
    }

    @Test(timeout = 30_000)
    fun `socks5 username-password auth succeeds with correct credentials`() {
        val echoPort = startEchoServer()
        val proxyPort = startSocks5Server(mapOf("alice" to "s3cret"))
        val engine = EngineFactory.create(Protocol.SOCKS_PROXY) { true }
        runBlocking {
            val result = engine.connect(socksConfig(proxyPort, "alice", "s3cret"))
            assertTrue("connect failed: ${result.error}", result.success)
        }
        assertEcho(engine, echoPort)
    }

    @Test(timeout = 30_000)
    fun `socks5 wrong password is rejected at connect`() {
        val proxyPort = startSocks5Server(mapOf("alice" to "s3cret"))
        val engine = EngineFactory.create(Protocol.SOCKS_PROXY) { true }
        runBlocking {
            val result = engine.connect(socksConfig(proxyPort, "alice", "wrong"))
            assertTrue("wrong password must not connect", !result.success)
            assertTrue(result.error!!.contains("authentication", ignoreCase = true))
        }
    }

    @Test(timeout = 30_000)
    fun `socks5 auth-required server rejects credential-less config`() {
        val proxyPort = startSocks5Server(mapOf("alice" to "s3cret"))
        val engine = EngineFactory.create(Protocol.SOCKS_PROXY) { true }
        runBlocking {
            val result = engine.connect(socksConfig(proxyPort))
            assertTrue(!result.success)
        }
    }

    // ------------------------------------------------------------ SOCKS4

    @Test(timeout = 30_000)
    fun `socks4a handshake and traffic via domain name`() {
        val echoPort = startEchoServer()
        val proxyPort = startSocks4Server()
        val engine = EngineFactory.create(Protocol.SOCKS_PROXY) { true }
        runBlocking {
            val result = engine.connect(socksConfig(proxyPort, username = "alice", version = "4"))
            assertTrue("connect failed: ${result.error}", result.success)
            // openStream targets a domain on purpose: exercises the SOCKS4a path.
            val stream = engine.openStream("localhost", echoPort)
            val payload = "socks4a-check".toByteArray(Charsets.UTF_8)
            stream.output.write(payload); stream.output.flush()
            assertEquals("socks4a-check", String(readExact(stream.input, payload.size), Charsets.UTF_8))
            stream.close()
        }
    }

    @Test(timeout = 30_000)
    fun `socks4 with a password fails validation and connect`() {
        val engine = EngineFactory.create(Protocol.SOCKS_PROXY) { true }
        val config = socksConfig(1080, username = "alice", password = "secret", version = "4")
        runBlocking {
            val validation = engine.validateConfiguration(config)
            assertTrue(
                "SOCKS4+password must be invalid, errors=${validation.errors}, extras=${config.extras}, engine=${engine.javaClass.name}",
                !validation.valid
            )
            assertTrue(
                "expected the SOCKS4 password rule, errors=${validation.errors}",
                validation.errors.any { it.contains("SOCKS4 does not support password") }
            )
            val result = engine.connect(config)
            assertTrue("SOCKS4+password must not connect, error=${result.error}", !result.success)
        }
    }

    @Test(timeout = 30_000)
    fun `invalid socksVersion fails validation`() {
        val engine = EngineFactory.create(Protocol.SOCKS_PROXY) { true }
        runBlocking {
            val validation = engine.validateConfiguration(socksConfig(1080, version = "6"))
            assertTrue(!validation.valid)
            assertTrue(validation.errors.any { it.contains("socksVersion") })
        }
    }

    // ------------------------------------------------------------ HTTP CONNECT

    @Test(timeout = 30_000)
    fun `socks share links stamp their dialect into the config`() {
        val socks5 = (ShareLinkParser.parse("socks5://alice:s3cret@127.0.0.1:1080#five") as ShareLinkResult.Success).configs.single()
        assertEquals("5", socks5.extras["socksVersion"])
        val socks4 = (ShareLinkParser.parse("socks4://alice@127.0.0.1:1080#four") as ShareLinkResult.Success).configs.single()
        assertEquals("4", socks4.extras["socksVersion"])
        assertEquals("", socks4.password)
        val generic4 = (ShareLinkParser.parse("socks://alice@127.0.0.1:1080?version=4#g") as ShareLinkResult.Success).configs.single()
        assertEquals("4", generic4.extras["socksVersion"])
    }

    @Test(timeout = 30_000)
    fun `http connect handshake and traffic`() {
        val echoPort = startEchoServer()
        val proxyPort = startHttpProxyServer(null)
        val engine = EngineFactory.create(Protocol.HTTP_PROXY) { true }
        runBlocking {
            val config = VpnConfig(name = "test", protocol = Protocol.HTTP_PROXY, host = "127.0.0.1", port = proxyPort)
            val result = engine.connect(config)
            assertTrue("connect failed: ${result.error}", result.success)
        }
        assertEcho(engine, echoPort)
    }

    @Test(timeout = 30_000)
    fun `http proxy 407 surfaces as an authentication error`() {
        val echoPort = startEchoServer()
        val expected = java.util.Base64.getEncoder().encodeToString("alice:s3cret".toByteArray(Charsets.UTF_8))
        val proxyPort = startHttpProxyServer(expected)
        val engine = EngineFactory.create(Protocol.HTTP_PROXY) { true }
        runBlocking {
            val config = VpnConfig(name = "test", protocol = Protocol.HTTP_PROXY, host = "127.0.0.1", port = proxyPort, username = "alice", password = "wrong")
            engine.connect(config)
            try {
                engine.openStream("127.0.0.1", echoPort)
                fail("expected the 407 to abort the stream")
            } catch (expected407: IOException) {
                assertTrue(expected407.message!!.contains("authentication", ignoreCase = true))
            }
        }
    }
}
