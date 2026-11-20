package app.rivo.vpn.engine

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.net.SocketTimeoutException

/**
 * HTTP (CONNECT) and SOCKS4/SOCKS5 proxy engines — real proxy handshakes.
 *
 * HTTP proxy: TCP connect + optional Proxy-Authorization, CONNECT issued per flow.
 * SOCKS proxy: SOCKS5 with no-auth or user/password auth; SOCKS4/SOCKS4a with the
 * remote host sent as IPv4 (0.0.0.x marks a domain name per the SOCKS4a convention).
 * Optional proxy chaining via extras:
 *   upstreamHost / upstreamPort / upstreamUsername / upstreamPassword (SOCKS5 only)
 */
abstract class ProxyTunnelEngine(protocol: Protocol, private val forcedVersion: SocksVersion? = null) : BaseTunnelEngine(protocol) {

    enum class SocksVersion { SOCKS4, SOCKS5, HTTP }

    /**
     * Effective wire protocol for [config]. HTTP and explicitly-forced engines are
     * fixed; the SOCKS engine is config-driven via `extras["socksVersion"]`
     * ("5" default, "4"/"4a" for SOCKS4(a)) so a saved configuration — not the
     * engine class — decides which SOCKS dialect is spoken. Previously SOCKS4
     * existed only as dead code: no configuration could ever select it.
     */
    protected fun versionFor(config: VpnConfig?): SocksVersion {
        forcedVersion?.let { return it }
        return when (config?.extras?.get("socksVersion")?.trim()?.lowercase()) {
            "4", "4a", "socks4" -> SocksVersion.SOCKS4
            else -> SocksVersion.SOCKS5
        }
    }

    override suspend fun validateConfiguration(config: VpnConfig): ValidationResult {
        val errors = validateHostAndPort(config).toMutableList()
        if (protocol == Protocol.SOCKS_PROXY) {
            when (config.extras["socksVersion"]?.trim()?.lowercase()) {
                null, "", "5", "socks5", "4", "4a", "socks4" -> Unit
                else -> errors += "socksVersion must be 4 or 5"
            }
            // Cross-field rule: SOCKS4 has a userid field but no password concept
            // (RFC 1928 auth exists only in SOCKS5). Refuse the combination instead
            // of silently dropping the password.
            if (versionFor(config) == SocksVersion.SOCKS4 && config.password.isNotBlank()) {
                errors += "SOCKS4 does not support password authentication — clear the password or switch to SOCKS5"
            }
            if (versionFor(config) == SocksVersion.SOCKS4 && config.username.toByteArray(Charsets.US_ASCII).size > 255) {
                errors += "SOCKS4 user ID is too long"
            }
        }
        config.extras["upstreamPort"]?.toIntOrNull()?.let { if (it !in 1..65535) errors += "upstreamPort must be between 1 and 65535" }
        return if (errors.isEmpty()) ValidationResult.ok() else ValidationResult.fail(errors)
    }

    override suspend fun connect(config: VpnConfig): ConnectionResult = withContext(Dispatchers.IO) {
        this@ProxyTunnelEngine.config = config
        val validation = validateConfiguration(config)
        if (!validation.valid) return@withContext ConnectionResult(false, validation.errors.joinToString("; "))

        setState(EngineState.CONNECTING, "Contacting proxy ${config.host}:${config.port}")
        val started = System.currentTimeMillis()
        val version = versionFor(config)
        try {
            when (version) {
                SocksVersion.SOCKS5 -> {
                    // Authenticate the session once so credentials are verified up-front.
                    val socket = openSocket(config.host, config.port, timeoutMs(config))
                    try {
                        socks5Greeting(socket, config.username, config.password)
                    } finally {
                        runCatching { socket.close() }
                    }
                }
                SocksVersion.SOCKS4 -> {
                    val socket = openSocket(config.host, config.port, timeoutMs(config))
                    runCatching { socket.close() }
                }
                SocksVersion.HTTP -> {
                    val socket = openSocket(config.host, config.port, timeoutMs(config))
                    runCatching { socket.close() }
                }
            }
            sessionStartedAt = System.currentTimeMillis()
            setState(EngineState.READY, "Proxy reachable")
            log("INFO", "Proxy transport ready (${version}) in ${System.currentTimeMillis() - started} ms")
            ConnectionResult(true, latencyMs = System.currentTimeMillis() - started)
        } catch (e: SocketTimeoutException) {
            setState(EngineState.FAILED, e.message)
            ConnectionResult(false, "Proxy ${config.host}:${config.port} did not respond in time")
        } catch (e: Exception) {
            val detail = e.message ?: e.javaClass.simpleName
            setState(EngineState.FAILED, detail)
            log("ERROR", "Proxy connect failed: $detail")
            ConnectionResult(false, "Proxy connection failed: $detail")
        }
    }

    override suspend fun openStream(host: String, port: Int): TunnelStream = withContext(Dispatchers.IO) {
        val config = this@ProxyTunnelEngine.config ?: throw IllegalStateException("Engine not connected")
        val timeout = timeoutMs(config)
        val socket = when (versionFor(config)) {
            SocksVersion.SOCKS5 -> openChainedSocket(config, timeout).also { chained ->
                // RFC 1928: every new connection starts with the greeting/auth
                // negotiation. openStream previously skipped it and sent CONNECT
                // directly — the connect() probe greets on a throwaway socket, which
                // masked the bug: any spec-compliant server waits for the greeting
                // and the flow hung until timeout. With chaining, the upstream leg
                // was already negotiated inside openChainedSocket; the target proxy
                // still needs its own greeting here.
                socks5Greeting(chained, config.username, config.password)
                socks5Connect(chained, host, port)
            }
            SocksVersion.SOCKS4 -> openChainedSocket(config, timeout).also { socks4Connect(it, host, port, config.username) }
            SocksVersion.HTTP -> openChainedSocket(config, timeout).also { httpConnect(it, host, port, config) }
        }
        socket.tcpNoDelay = true
        // Handshake done: switch to unbounded reads for streaming (idle-safe).
        socket.soTimeout = 0
        log("INFO", "Proxy channel open → $host:$port")
        countingStream("${protocol.name.lowercase()}:$host:$port", socket.getInputStream(), socket.getOutputStream()).let { counting ->
            object : TunnelStream {
                override val remoteDescription: String get() = counting.remoteDescription
                override val input: InputStream get() = counting.input
                override val output: OutputStream get() = counting.output
                override fun close() {
                    runCatching { counting.close() }
                    runCatching { socket.close() }
                }
                override fun closeWriteSide() {
                    runCatching { socket.shutdownOutput() }
                }
            }
        }
    }

    override suspend fun disconnect() {
        sessionStartedAt = null
        setState(EngineState.CLOSED, "Disconnected")
        log("INFO", "Proxy engine disconnected")
    }

    override fun cleanup() {
        sessionStartedAt = null
        super.cleanup()
    }

    private fun timeoutMs(config: VpnConfig): Int =
        (config.extras["timeout"]?.toIntOrNull() ?: (config.extras["connectTimeout"]?.toIntOrNull()) ?: 10).coerceIn(1, 120) * 1000

    private fun openSocket(host: String, port: Int, timeoutMs: Int): Socket {
        val socket = protectedSocket(host, port, timeoutMs)
        socket.soTimeout = timeoutMs // handshake deadlines; openStream() clears it afterwards
        return socket
    }

    /** Opens a socket to the proxy, optionally through an upstream SOCKS5 proxy (chaining). */
    private fun openChainedSocket(config: VpnConfig, timeoutMs: Int): Socket {
        val upstreamHost = config.extras["upstreamHost"]?.takeIf { it.isNotBlank() }
        if (upstreamHost == null) return openSocket(config.host, config.port, timeoutMs)
        val upstreamPort = config.extras["upstreamPort"]?.toIntOrNull() ?: 1080
        log("INFO", "Chaining through upstream SOCKS5 $upstreamHost:$upstreamPort")
        val socket = openSocket(upstreamHost, upstreamPort, timeoutMs)
        try {
            socks5Greeting(socket, config.extras["upstreamUsername"] ?: "", config.extras["upstreamPassword"] ?: "")
            socks5Connect(socket, config.host, config.port)
        } catch (e: Exception) {
            runCatching { socket.close() }
            throw IOException("Upstream SOCKS5 $upstreamHost:$upstreamPort failed: ${e.message}", e)
        }
        return socket
    }

    // ------------------------------------------------------------ SOCKS5

    private fun socks5Greeting(socket: Socket, username: String, password: String) {
        val out = socket.getOutputStream()
        val input = socket.getInputStream()
        val useAuth = username.isNotEmpty()
        val greeting = if (useAuth) byteArrayOf(0x05, 0x02, 0x00, 0x02) else byteArrayOf(0x05, 0x01, 0x00)
        out.write(greeting); out.flush()
        val response = readExact(input, 2, socket.soTimeout)
        if (response[0].toInt() != 0x05) throw IOException("SOCKS5 greeting refused (bad version byte)")
        when (response[1].toInt()) {
            0x00 -> Unit // no auth required
            0x02 -> {
                if (!useAuth) throw IOException("SOCKS5 server requires authentication — set username and password")
                val user = username.toByteArray(Charsets.UTF_8)
                val pass = password.toByteArray(Charsets.UTF_8)
                require(user.size <= 255 && pass.size <= 255) { "SOCKS5 credentials too long" }
                val auth = ByteArray(3 + user.size + pass.size)
                auth[0] = 0x01; auth[1] = user.size.toByte()
                System.arraycopy(user, 0, auth, 2, user.size)
                auth[2 + user.size] = pass.size.toByte()
                System.arraycopy(pass, 0, auth, 3 + user.size, pass.size)
                out.write(auth); out.flush()
                val authResponse = readExact(input, 2, socket.soTimeout)
                if (authResponse[1].toInt() != 0x00) throw IOException("SOCKS5 authentication failed")
            }
            0xFF -> throw IOException("SOCKS5 server accepts no supported authentication methods")
            else -> throw IOException("SOCKS5 server selected unsupported auth method 0x${"%02x".format(response[1])}")
        }
    }

    private fun socks5Connect(socket: Socket, host: String, port: Int) {
        val out = socket.getOutputStream()
        val input = socket.getInputStream()
        val addressBytes = host.toByteArray(Charsets.US_ASCII)
        val isIpv4 = host.matches(Regex("^(\\d{1,3}\\.){3}\\d{1,3}$"))
        val request: ByteArray = if (isIpv4) {
            val ip = host.split('.').map { it.toInt() and 0xFF }
            byteArrayOf(0x05, 0x01, 0x00, 0x01, ip[0].toByte(), ip[1].toByte(), ip[2].toByte(), ip[3].toByte(),
                ((port shr 8) and 0xFF).toByte(), (port and 0xFF).toByte())
        } else {
            require(addressBytes.size <= 255) { "SOCKS5 host name too long" }
            ByteArray(6 + addressBytes.size).also { buf ->
                buf[0] = 0x05; buf[1] = 0x01; buf[2] = 0x00; buf[3] = 0x03; buf[4] = addressBytes.size.toByte()
                System.arraycopy(addressBytes, 0, buf, 5, addressBytes.size)
                buf[5 + addressBytes.size] = ((port shr 8) and 0xFF).toByte()
                buf[6 + addressBytes.size] = (port and 0xFF).toByte()
            }
        }
        out.write(request); out.flush()

        val head = readExact(input, 4, socket.soTimeout)
        if (head[0].toInt() != 0x05) throw IOException("SOCKS5 reply has wrong version")
        val reply = head[1].toInt()
        if (reply != 0x00) throw IOException("SOCKS5 CONNECT failed: ${socks5ReplyMessage(reply)}")
        // Consume the bound address so the stream starts at the remote payload.
        val atyp = head[3].toInt()
        val skip: Int = when (atyp) {
            0x01 -> 4
            0x03 -> { val len = readExact(input, 1, socket.soTimeout)[0].toInt() and 0xFF; len }
            0x04 -> 16
            else -> throw IOException("SOCKS5 reply has invalid address type 0x${"%02x".format(atyp)}")
        }
        readExact(input, skip + 2, socket.soTimeout)
    }

    private fun socks5ReplyMessage(reply: Int): String = when (reply) {
        0x01 -> "general SOCKS server failure"
        0x02 -> "connection not allowed by ruleset"
        0x03 -> "network unreachable"
        0x04 -> "host unreachable"
        0x05 -> "connection refused"
        0x06 -> "TTL expired"
        0x07 -> "command not supported"
        0x08 -> "address type not supported"
        else -> "error code 0x${"%02x".format(reply)}"
    }

    // ------------------------------------------------------------ SOCKS4(a)

    private fun socks4Connect(socket: Socket, host: String, port: Int, username: String) {
        val out = socket.getOutputStream()
        val input = socket.getInputStream()
        val user = username.toByteArray(Charsets.US_ASCII)
        val isIpv4 = host.matches(Regex("^(\\d{1,3}\\.){3}\\d{1,3}$"))
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val request: ByteArray = buildSocks4Request(host, port, user, isIpv4, hostBytes)
        out.write(request); out.flush()
        val response = readExact(input, 8, socket.soTimeout)
        if (response[0].toInt() != 0x00) throw IOException("SOCKS4 malformed reply")
        if (response[1].toInt() != 0x5A) throw IOException("SOCKS4 CONNECT rejected (code 0x${"%02x".format(response[1])})")
    }

    private fun buildSocks4Request(host: String, port: Int, user: ByteArray, isIpv4: Boolean, hostBytes: ByteArray): ByteArray {
        val ipPart = if (isIpv4) ByteArray(4) { idx -> host.split('.')[idx].toInt().and(0xFF).toByte() }
        else byteArrayOf(0, 0, 0, 1) // SOCKS4a: non-zero last octet signals domain follows
        // Layout: VN(1) + CD(1) + port(2) + ip(4) + userid + NUL + [domain + NUL].
        // (Was 4+2+4+… — two phantom bytes were appended to every request and
        // echoed back as payload corruption; caught by the loopback wire test.)
        val size = 2 + 2 + 4 + user.size + 1 + (if (isIpv4) 0 else hostBytes.size + 1)
        val buffer = ByteArray(size)
        var at = 0
        buffer[at++] = 0x04; buffer[at++] = 0x01 // version, CONNECT
        buffer[at++] = ((port shr 8) and 0xFF).toByte(); buffer[at++] = (port and 0xFF).toByte()
        ipPart.copyInto(buffer, at); at += 4
        user.copyInto(buffer, at); at += user.size
        buffer[at++] = 0
        if (!isIpv4) {
            hostBytes.copyInto(buffer, at); at += hostBytes.size
            buffer[at] = 0
        }
        return buffer
    }

    // ------------------------------------------------------------ HTTP CONNECT

    private fun httpConnect(socket: Socket, host: String, port: Int, config: VpnConfig) {
        val out = socket.getOutputStream()
        val input = socket.getInputStream()
        val target = "$host:$port"
        val sb = StringBuilder()
        sb.append("CONNECT ").append(target).append(" HTTP/1.1\r\n")
        sb.append("Host: ").append(target).append("\r\n")
        sb.append("User-Agent: RIVO-VPN/1.0\r\n")
        sb.append("Proxy-Connection: keep-alive\r\n")
        if (config.username.isNotEmpty()) {
            val creds = base64("${config.username}:${config.password}".toByteArray(Charsets.UTF_8))
            sb.append("Proxy-Authorization: Basic ").append(creds).append("\r\n")
        }
        sb.append("\r\n")
        out.write(sb.toString().toByteArray(Charsets.US_ASCII)); out.flush()

        val response = readHttpHeaders(input, socket.soTimeout)
        val statusLine = response.substringBefore("\r\n")
        val code = Regex("HTTP/\\d(?:\\.\\d)?\\s+(\\d{3})").find(statusLine)?.groupValues?.get(1)?.toIntOrNull()
        if (code == null) throw IOException("HTTP proxy replied with an unparseable status line: $statusLine")
        if (code !in 200..299) {
            val message = if (code == 407) "proxy authentication required — check username and password"
            else "HTTP proxy CONNECT failed ($code)"
            throw IOException(message)
        }
    }

    private fun readHttpHeaders(input: InputStream, timeoutMs: Int): String {
        val buffer = java.io.ByteArrayOutputStream()
        val single = ByteArray(1)
        var matched = 0
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline && matched < 4) {
            val n = input.read(single)
            if (n < 0) break
            buffer.write(single[0].toInt())
            matched = when {
                single[0] == '\r'.code.toByte() && matched % 2 == 0 -> matched + 1
                single[0] == '\n'.code.toByte() && matched % 2 == 1 -> matched + 1
                else -> 0
            }
            if (buffer.size() > 16 * 1024) throw IOException("Proxy response headers too large")
        }
        return buffer.toString(Charsets.US_ASCII.name())
    }

    private fun readExact(input: InputStream, length: Int, timeoutMs: Int): ByteArray {
        val buffer = ByteArray(length)
        var offset = 0
        val deadline = System.currentTimeMillis() + timeoutMs.coerceAtLeast(1000)
        while (offset < length) {
            if (System.currentTimeMillis() > deadline) throw IOException("Timed out reading from proxy")
            val n = input.read(buffer, offset, length - offset)
            if (n < 0) throw IOException("Proxy closed the connection unexpectedly")
            offset += n
        }
        return buffer
    }
}

class HttpProxyEngine : ProxyTunnelEngine(Protocol.HTTP_PROXY, SocksVersion.HTTP)
class SocksProxyEngine : ProxyTunnelEngine(Protocol.SOCKS_PROXY)
class Socks4ProxyEngine : ProxyTunnelEngine(Protocol.SOCKS_PROXY, SocksVersion.SOCKS4)
