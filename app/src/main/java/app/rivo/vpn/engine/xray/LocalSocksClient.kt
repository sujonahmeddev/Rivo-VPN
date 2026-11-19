package app.rivo.vpn.engine.xray

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Minimal SOCKS5 (RFC 1928) CONNECT client used exclusively to reach Xray's own local
 * SOCKS inbound on 127.0.0.1 — no auth, domain or IPv4/IPv6 literal destinations.
 * This is the engine's per-flow egress path; remote DNS happens inside the core.
 */
internal object LocalSocksClient {

    fun connect(localPort: Int, host: String, port: Int, timeoutMs: Int): Socket {
        val socket = Socket()
        socket.tcpNoDelay = true
        socket.soTimeout = timeoutMs
        socket.connect(InetSocketAddress("127.0.0.1", localPort), timeoutMs)

        val out = socket.getOutputStream()
        val inp = socket.getInputStream()

        // Greeting: VER=5, NMETHODS=1, METHOD=noauth
        out.write(byteArrayOf(0x05, 0x01, 0x00))
        out.flush()
        val greeting = readExact(inp, 2)
        if (greeting[0].toInt() != 0x05 || greeting[1].toInt() != 0x00) {
            socket.close()
            throw IOException("Local SOCKS inbound refused no-auth negotiation (xray not listening on :$localPort?)")
        }

        val hostBytes = host.toByteArray(Charsets.UTF_8)
        val isIpv4 = host.matches(Regex("^(\\d{1,3}\\.){3}\\d{1,3}$"))
        val request = when {
            isIpv4 -> {
                val octets = host.split('.').map { it.toInt() and 0xFF }
                byteArrayOf(0x05, 0x01, 0x00, 0x01,
                    octets[0].toByte(), octets[1].toByte(), octets[2].toByte(), octets[3].toByte(),
                    (port ushr 8).toByte(), (port and 0xFF).toByte())
            }
            hostBytes.size <= 255 -> {
                byteArrayOf(0x05, 0x01, 0x00, 0x03, hostBytes.size.toByte()) +
                    hostBytes +
                    byteArrayOf((port ushr 8).toByte(), (port and 0xFF).toByte())
            }
            else -> {
                socket.close()
                throw IOException("Destination host is too long for SOCKS5")
            }
        }
        out.write(request)
        out.flush()

        val head = readExact(inp, 4)
        if (head[0].toInt() != 0x05) {
            socket.close()
            throw IOException("Local SOCKS inbound sent an invalid reply")
        }
        val reply = head[1].toInt()
        if (reply != 0x00) {
            socket.close()
            throw IOException("Local SOCKS inbound CONNECT to $host:$port failed with reply 0x${reply.toString(16)}")
        }
        // Consume the bound-address field (ATYP + addr + port).
        when (head[3].toInt()) {
            0x01 -> readExact(inp, 6)                    // IPv4 + port
            0x04 -> readExact(inp, 18)                   // IPv6 + port
            0x03 -> { val len = inp.read(); if (len < 0) throw IOException("Local SOCKS reply truncated"); readExact(inp, len + 2) }
            else -> { socket.close(); throw IOException("Local SOCKS inbound sent unknown ATYP ${head[3]}") }
        }
        socket.soTimeout = 0
        return socket
    }

    private fun readExact(input: java.io.InputStream, count: Int): ByteArray {
        val buffer = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val n = input.read(buffer, offset, count - offset)
            if (n < 0) throw IOException("Local SOCKS inbound closed the connection unexpectedly")
            offset += n
        }
        return buffer
    }
}
