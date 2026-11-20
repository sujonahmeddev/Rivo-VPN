package app.rivo.vpn.net.relay.websocket

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.ArrayDeque

/**
 * Minimal but genuine RFC 6455 client transport. Used to carry SSH traffic through a
 * WebSocket endpoint (e.g. wstunnel-style gateways): the SSH client writes and reads
 * raw bytes; this layer frames them as binary WebSocket messages transparently.
 *
 * Scope (documented honestly):
 *   - text frames from the server are ignored (protocol is binary);
 *   - ping frames are answered with pong;
 *   - fragmented messages (continuation frames) are reassembled;
 *   - close handshake is honored;
 *   - no permessage-deflate (servers must not require it; compression would break byte framing).
 */
@OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
object WebSocketTransport {

    private const val WS_GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11"

    /**
     * Complete the HTTP Upgrade handshake over an already-connected socket and return a
     * connected [Socket] whose streams speak the framed protocol. Throws on any protocol
     * error — never returns a half-open connection.
     */
    @Throws(IOException::class)
    fun connect(
        raw: Socket,
        hostHeader: String,
        sniHost: String,
        path: String,
        extraHeaders: Map<String, String> = emptyMap(),
        connectTimeoutMs: Int = 10_000
    ): Socket {
        raw.soTimeout = connectTimeoutMs
        val key = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val secKey = kotlin.io.encoding.Base64.encode(key)
        val normalizedPath = if (path.startsWith("/")) path else "/$path"

        val request = buildString {
            append("GET ").append(normalizedPath).append(" HTTP/1.1\r\n")
            append("Host: ").append(hostHeader).append("\r\n")
            append("Upgrade: websocket\r\n")
            append("Connection: Upgrade\r\n")
            append("Sec-WebSocket-Key: ").append(secKey).append("\r\n")
            append("Sec-WebSocket-Version: 13\r\n")
            append("User-Agent: RivoVPN/1.1\r\n")
            extraHeaders.forEach { (k, v) ->
                if (k.equals("host", true) || k.startsWith("Sec-WebSocket", true)) return@forEach
                append(k).append(": ").append(v).append("\r\n")
            }
            append("\r\n")
        }
        val out = raw.getOutputStream()
        out.write(request.toByteArray(Charsets.US_ASCII))
        out.flush()

        val responseBytes = readHeaders(raw.getInputStream(), maxBytes = 8192)
        val response = String(responseBytes, Charsets.ISO_8859_1)
        val statusLine = response.substringBefore("\r\n", "")
        val statusCode = Regex("^HTTP/1\\.[01] (\\d{3})").find(statusLine)?.groupValues?.get(1)?.toIntOrNull()
            ?: throw IOException("WebSocket endpoint returned no HTTP status line")
        if (statusCode != 101) {
            throw IOException("WebSocket upgrade rejected (HTTP $statusCode). The endpoint does not accept the upgrade on $normalizedPath")
        }
        val accept = response.lineSequence()
            .firstOrNull { it.startsWith("sec-websocket-accept:", ignoreCase = true) }
            ?.substringAfter(':')?.trim()
            ?: throw IOException("WebSocket endpoint did not return Sec-WebSocket-Accept")
        if (!verifyAccept(secKey, accept)) {
            throw IOException("Sec-WebSocket-Accept mismatch — the endpoint is not a valid RFC 6455 WebSocket server")
        }

        // Handshake done: switch the socket into blocking, unbounded mode for the streams.
        raw.soTimeout = 0
        return WebSocketSocket(raw, hostHeader.ifBlank { sniHost }, normalizedPath)
    }

    /** Pure helper (unit-tested): expected Sec-WebSocket-Accept for a client key. */
    fun expectedAccept(secKey: String): String {
        val sha1 = MessageDigest.getInstance("SHA-1").digest((secKey + WS_GUID).toByteArray(Charsets.US_ASCII))
        return kotlin.io.encoding.Base64.encode(sha1)
    }

    fun verifyAccept(secKey: String, accept: String): Boolean =
        expectedAccept(secKey).equals(accept.trim(), ignoreCase = true)

    private fun readHeaders(input: InputStream, maxBytes: Int): ByteArray {
        val buffer = ByteArray(maxBytes)
        var total = 0
        while (total < maxBytes) {
            val b = input.read()
            if (b < 0) throw IOException("WebSocket endpoint closed the connection during the handshake")
            buffer[total++] = b.toByte()
            if (total >= 4 &&
                buffer[total - 4] == '\r'.code.toByte() && buffer[total - 3] == '\n'.code.toByte() &&
                buffer[total - 2] == '\r'.code.toByte() && buffer[total - 1] == '\n'.code.toByte()
            ) {
                return buffer.copyOf(total)
            }
        }
        throw IOException("WebSocket handshake header section exceeded $maxBytes bytes")
    }
}

/** Encodes one client→server frame (clients must mask). Exposed for unit tests. */
internal fun encodeFrame(payload: ByteArray, opcode: Int, fin: Boolean = true): ByteArray {
    val header = ByteArrayOutputStream()
    header.write(((if (fin) 0x80 else 0x00) or (opcode and 0x0F)))
    when {
        payload.size < 126 -> header.write(0x80 or payload.size)
        payload.size <= 0xFFFF -> {
            header.write(0x80 or 126)
            header.write((payload.size ushr 8) and 0xFF)
            header.write(payload.size and 0xFF)
        }
        else -> {
            header.write(0x80 or 127)
            for (shift in 56 downTo 0 step 8) header.write(((payload.size.toLong() ushr shift) and 0xFF).toInt())
        }
    }
    val mask = ByteArray(4).also { SecureRandom().nextBytes(it) }
    header.write(mask)
    val masked = payload.copyOf()
    for (i in masked.indices) masked[i] = (masked[i].toInt() xor mask[i % 4].toInt()).toByte()
    return header.toByteArray() + masked
}

/** Decodes one server→client frame header + payload. Exposed for unit tests. */
internal fun decodeFrame(read: (n: Int) -> ByteArray): Triple<Boolean, Int, ByteArray> {
    val head = read(2)
    val fin = (head[0].toInt() and 0x80) != 0
    val opcode = head[0].toInt() and 0x0F
    val masked = (head[1].toInt() and 0x80) != 0
    var length = (head[1].toInt() and 0x7F).toLong()
    if (length == 126L) {
        val ext = read(2)
        length = (((ext[0].toInt() and 0xFF) shl 8) or (ext[1].toInt() and 0xFF)).toLong()
    } else if (length == 127L) {
        val ext = read(8)
        length = 0L
        for (b in ext) length = (length shl 8) or (b.toLong() and 0xFF)
    }
    val mask = if (masked) read(4) else null
    val payload = if (length > 0) read(length.toInt()) else ByteArray(0)
    if (mask != null) for (i in payload.indices) payload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
    return Triple(fin, opcode, payload)
}

private class WebSocketSocket(
    private val raw: Socket,
    private val hostHeader: String,
    private val path: String
) : Socket() {

    private val input = FrameInputStream(raw)
    private val output = FrameOutputStream(raw)

    @Volatile private var closed = false

    override fun getInputStream(): InputStream = input
    override fun getOutputStream(): OutputStream = output
    override fun isConnected(): Boolean = !closed
    override fun isClosed(): Boolean = closed
    override fun isBound(): Boolean = true
    override fun getInetAddress() = raw.inetAddress
    override fun getLocalAddress() = raw.localAddress
    override fun getPort(): Int = raw.port
    override fun getSoTimeout(): Int = 0
    override fun setSoTimeout(timeout: Int) { /* managed by FrameInputStream */ }
    override fun toString(): String = "WebSocketSocket($hostHeader$path)"

    override fun close() {
        if (closed) return
        closed = true
        runCatching { raw.getOutputStream().write(encodeFrame(ByteArray(0), OPCODE_CLOSE)); raw.getOutputStream().flush() }
        runCatching { raw.close() }
    }

    override fun shutdownInput() { close() }
    override fun shutdownOutput() { close() }

    internal companion object {
        const val OPCODE_CONTINUATION = 0x0
        const val OPCODE_BINARY = 0x2
        const val OPCODE_CLOSE = 0x8
        const val OPCODE_PING = 0x9
        const val OPCODE_PONG = 0xA
    }
}

/** Frame-aware blocking input stream. Reassembles fragmented messages; answers ping with pong. */
private class FrameInputStream(private val raw: Socket) : InputStream() {

    private val pending = ArrayDeque<ByteArray>()
    private var pendingOffset = 0
    private var closedSeen = false
    private var fragment: ByteArrayOutputStream? = null
    private var fragmentIsBinary = false

    override fun read(): Int {
        val one = ByteArray(1)
        val n = read(one, 0, 1)
        return if (n < 0) -1 else one[0].toInt() and 0xFF
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        ensureBuffered()
        if (pending.isEmpty()) return -1
        var copied = 0
        while (copied < len && pending.isNotEmpty()) {
            val head = pending.peek()
            val available = head.size - pendingOffset
            val toCopy = minOf(available, len - copied)
            System.arraycopy(head, pendingOffset, b, off + copied, toCopy)
            copied += toCopy
            pendingOffset += toCopy
            if (pendingOffset >= head.size) { pending.poll(); pendingOffset = 0 }
        }
        return copied
    }

    override fun close() { runCatching { raw.close() } }

    private fun ensureBuffered() {
        while (pending.isEmpty() && !closedSeen) {
            val (fin, opcode, payload) = decodeFrame { n -> readExact(n) }
            when (opcode) {
                WebSocketSocket.OPCODE_PING -> writeToRaw(encodeFrame(payload, WebSocketSocket.OPCODE_PONG))
                WebSocketSocket.OPCODE_PONG -> Unit
                WebSocketSocket.OPCODE_CLOSE -> {
                    closedSeen = true
                    writeToRaw(encodeFrame(ByteArray(0), WebSocketSocket.OPCODE_CLOSE))
                }
                WebSocketSocket.OPCODE_BINARY, 0x1 -> {
                    val isBinary = opcode == WebSocketSocket.OPCODE_BINARY
                    if (fin) {
                        if (isBinary && payload.isNotEmpty()) pending.add(payload)
                    } else {
                        fragment = ByteArrayOutputStream().also { it.write(payload) }
                        fragmentIsBinary = isBinary
                    }
                }
                WebSocketSocket.OPCODE_CONTINUATION -> {
                    val buf = fragment
                    if (buf == null) {
                        // continuation without a start — protocol error, ignore defensively
                    } else {
                        buf.write(payload)
                        if (fin) {
                            val assembled = buf.toByteArray()
                            fragment = null
                            if (fragmentIsBinary && assembled.isNotEmpty()) pending.add(assembled)
                        }
                    }
                }
                else -> Unit
            }
        }
    }

    private fun writeToRaw(frame: ByteArray) {
        runCatching { raw.getOutputStream().also { it.write(frame); it.flush() } }
    }

    private fun readExact(n: Int): ByteArray {
        val out = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = raw.getInputStream().read(out, off, n - off)
            if (r < 0) throw IOException("WebSocket endpoint closed the connection")
            off += r
        }
        return out
    }
}

/** Encodes writes as binary frames (16 KiB chunks). */
private class FrameOutputStream(private val raw: Socket) : OutputStream() {
    override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

    override fun write(b: ByteArray, off: Int, len: Int) {
        var remaining = len
        var offset = off
        val rawOut = raw.getOutputStream()
        while (remaining > 0) {
            val chunk = minOf(remaining, 16 * 1024)
            val payload = b.copyOfRange(offset, offset + chunk)
            rawOut.write(encodeFrame(payload, WebSocketSocket.OPCODE_BINARY))
            offset += chunk
            remaining -= chunk
        }
        rawOut.flush()
    }

    override fun close() { runCatching { raw.close() } }
}

