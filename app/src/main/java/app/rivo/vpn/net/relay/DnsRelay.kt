package app.rivo.vpn.net.relay

import app.rivo.vpn.data.repository.AppLog
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

/**
 * Intercepts UDP/53 queries from the tun so devices can resolve names through the
 * tunnel. The tunnel is IPv4-only, so AAAA queries are answered with NODATA (an
 * empty NOERROR response) — this keeps dual-stack apps on IPv4 instead of hanging
 * on unreachable v6 routes. Everything else is forwarded to the configured resolver
 * over a VpnService-protected datagram socket.
 */
class DnsRelay(
    private val dnsServer: String,
    private val protectDatagramSocket: (DatagramSocket) -> Boolean,
    private val injectPacket: (ByteArray) -> Unit
) {
    private val dnsIp: InetAddress = runCatching { InetAddress.getByName(dnsServer.trim()) }
        .getOrDefault(InetAddress.getByName("1.1.1.1"))
    private val executor = Executors.newFixedThreadPool(8) { r -> Thread(r, "rivo-dns-relay").apply { isDaemon = true } }
    private val inFlight = AtomicInteger(0)

    fun shutdown() {
        executor.shutdownNow()
    }

    /**
     * Handle a UDP packet arriving from the tun destined to port 53.
     * @param packet parsed IPv4 packet view
     * @param raw full packet buffer
     */
    fun handleUdp53(packet: Ipv4Packet, raw: ByteArray) {
        val buffer = raw.copyOf(packet.length)
        if (inFlight.incrementAndGet() > 64) {
            inFlight.decrementAndGet()
            return // shed load rather than exhaust threads
        }
        executor.execute {
            try {
                forward(buffer, packet)
            } finally {
                inFlight.decrementAndGet()
            }
        }
    }

    private fun forward(raw: ByteArray, packet: Ipv4Packet) {
        val udpOffset = packet.payloadOffset
        val udpLength = packet.payloadLength
        if (udpLength < 8) return
        val srcPort = u16(raw, udpOffset)
        val dstPort = u16(raw, udpOffset + 2)
        if (dstPort != DNS_PORT) return
        val dnsPayload = raw.copyOfRange(udpOffset + 8, udpOffset + udpLength)

        val qType = queryType(dnsPayload)
        if (qType == TYPE_AAAA) {
            respondNodata(dnsPayload, srcPort, packet)
            return
        }

        val socket = try {
            DatagramSocket().also { s ->
                protectDatagramSocket(s)
                s.soTimeout = 5_000
            }
        } catch (e: Exception) {
            AppLog.warn("DnsRelay", "Cannot open protected DNS socket: ${e.message}")
            return
        }
        try {
            socket.send(DatagramPacket(dnsPayload, dnsPayload.size, dnsIp, DNS_PORT))
            val response = ByteArray(4096)
            val incoming = DatagramPacket(response, response.size)
            socket.receive(incoming)
            injectUdpResponse(
                response.copyOf(incoming.length),
                srcPort,
                packet.sourceAddress,
                dnsIp.address
            )
        } catch (e: Exception) {
            AppLog.warn("DnsRelay", "DNS query failed: ${e.message}")
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun respondNodata(query: ByteArray, clientPort: Int, packet: Ipv4Packet) {
        val response = query.copyOf()
        if (response.size < 12) return
        response[2] = 0x81.toByte() // QR=1, RD=1, RA=1
        response[3] = 0x80.toByte() // NOERROR, RA
        // ANCOUNT / NSCOUNT / ARCOUNT = 0
        response[6] = 0; response[7] = 0
        response[8] = 0; response[9] = 0
        response[10] = 0; response[11] = 0
        injectUdpResponse(response, clientPort, packet.sourceAddress, dnsIp.address)
    }

    private fun injectUdpResponse(dnsResponse: ByteArray, clientPort: Int, clientIp: ByteArray, resolverIp: ByteArray) {
        val udpPayload = ByteArray(8 + dnsResponse.size)
        putU16(udpPayload, 0, DNS_PORT)
        putU16(udpPayload, 2, clientPort)
        putU16(udpPayload, 4, udpPayload.size)
        putU16(udpPayload, 6, 0) // checksum disabled (valid for IPv4)
        dnsResponse.copyInto(udpPayload, 8)
        val ipPacket = IpUtils.buildIpv4Packet(
            src = resolverIp, dst = clientIp, protocol = 17,
            identification = IpIdGenerator.next(), ttl = 64, payload = udpPayload
        )
        injectPacket(ipPacket)
    }

    /** Minimal DNS question parser — returns the qtype, or -1 when unparsable. */
    private fun queryType(dns: ByteArray): Int {
        if (dns.size < 12 + 1) return -1
        var offset = 12
        while (offset < dns.size) {
            val len = dns[offset].toInt() and 0xFF
            if (len == 0) {
                offset += 1
                break
            }
            if (len and 0xC0 != 0) { offset += 2; break } // compression pointer in question is invalid; bail
            offset += 1 + len
        }
        if (offset + 4 > dns.size) return -1
        return ((dns[offset].toInt() and 0xFF) shl 8) or (dns[offset + 1].toInt() and 0xFF)
    }

    private fun u16(buffer: ByteArray, at: Int): Int =
        ((buffer[at].toInt() and 0xFF) shl 8) or (buffer[at + 1].toInt() and 0xFF)

    private fun putU16(buffer: ByteArray, at: Int, value: Int) {
        buffer[at] = ((value ushr 8) and 0xFF).toByte()
        buffer[at + 1] = (value and 0xFF).toByte()
    }

    companion object {
        const val DNS_PORT = 53
        const val TYPE_AAAA = 28
    }
}
