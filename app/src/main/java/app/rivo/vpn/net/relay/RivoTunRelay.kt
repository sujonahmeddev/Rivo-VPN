package app.rivo.vpn.net.relay

import android.os.ParcelFileDescriptor
import app.rivo.vpn.data.repository.AppLog
import app.rivo.vpn.engine.TunnelEngine
import app.rivo.vpn.engine.TunnelStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** Aggregate counters for the active session. Read by the service every second. */
class RelayStats {
    val bytesUp = AtomicLong(0)
    val bytesDown = AtomicLong(0)
    val packetsUp = AtomicLong(0)
    val packetsDown = AtomicLong(0)
    val flowsOpened = AtomicLong(0)
    val activeFlows = AtomicLong(0)

    fun reset() {
        bytesUp.set(0); bytesDown.set(0); packetsUp.set(0); packetsDown.set(0)
        flowsOpened.set(0); activeFlows.set(0)
    }
}

/**
 * Userspace IPv4-over-TCP relay. Reads raw packets from the Android TUN interface,
 * terminates the client side of each TCP flow locally and carries the payload through
 * a [TunnelEngine] stream (SSH direct-tcpip, SOCKS CONNECT or HTTP CONNECT).
 *
 * Deliberate design limits (README → "Platform and protocol limitations"):
 *  - IPv4 only; non-DNS UDP is answered with ICMP "port unreachable"; other IP
 *    protocols get ICMP "protocol unreachable". IPv6 is not relayed.
 *  - TCP supports in-order delivery only — the app-side peer (a local TUN) does not
 *    drop or reorder packets in practice.
 *  - Out-of-order client segments are dropped and re-ACKed (client retransmits).
 *  - No retransmission of our own outbound segments; the client's stack handles loss.
 */
class RivoTunRelay(
    private val tunInterface: ParcelFileDescriptor,
    private val engine: TunnelEngine,
    private val dnsServer: String,
    val stats: RelayStats,
    protectSocket: (Socket) -> Boolean,
    protectDatagramSocket: (DatagramSocket) -> Boolean
) {
    private val tunnelMtu = 1500
    private val maxPayload = tunnelMtu - 40
    private val windowSize = 65535
    private val maxFlows = 512
    private val flowIdleTimeoutMs = 10 * 60 * 1000L

    @Volatile private var running = false
    @Volatile private var readThread: Thread? = null

    private val outputLock = Any()
    private lateinit var outputStream: FileOutputStream
    private val flows = ConcurrentHashMap<String, TcpFlow>()

    private val dnsRelay = DnsRelay(dnsServer, protectDatagramSocket) { packet -> inject(packet) }

    fun start() {
        if (running) return
        running = true
        outputStream = FileOutputStream(tunInterface.fileDescriptor)
        readThread = Thread({ readLoop() }, "rivo-tun-reader").apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false
        readThread?.interrupt()
        val snapshot = flows.values.toList()
        flows.clear()
        snapshot.forEach { it.closeFlow(remove = false) }
        stats.activeFlows.set(0)
        dnsRelay.shutdown()
        try { tunInterface.close() } catch (_: Exception) {}
    }

    fun flowCount(): Int = flows.size

    // ------------------------------------------------------------ read side

    private fun readLoop() {
        val input = FileInputStream(tunInterface.fileDescriptor)
        val buffer = ByteArray(32767)
        while (running) {
            val length = try {
                input.read(buffer)
            } catch (e: Exception) {
                if (running) AppLog.warn("RivoTunRelay", "TUN read ended: ${e.message}")
                break
            }
            if (length <= 0) continue
            handlePacket(buffer.copyOf(length), length)
        }
    }

    private fun handlePacket(raw: ByteArray, length: Int) {
        val packet = Ipv4Packet(raw, length)
        if (!packet.isValid()) return
        when (packet.protocol) {
            Ipv4Packet.PROTOCOL_TCP -> handleTcp(packet, raw)
            Ipv4Packet.PROTOCOL_UDP -> {
                if (packet.payloadLength >= 8) {
                    val udpOffset = packet.payloadOffset
                    val dstPort = ((raw[udpOffset + 2].toInt() and 0xFF) shl 8) or (raw[udpOffset + 3].toInt() and 0xFF)
                    if (dstPort == DnsRelay.DNS_PORT) {
                        dnsRelay.handleUdp53(packet, raw)
                        return
                    }
                }
                sendIcmpUnreachable(packet, raw, ICMP_DEST_PORT_UNREACHABLE)
            }
            else -> sendIcmpUnreachable(packet, raw, ICMP_DEST_PROTOCOL_UNREACHABLE)
        }
    }

    // ------------------------------------------------------------ TCP

    private fun handleTcp(packet: Ipv4Packet, raw: ByteArray) {
        val segment = TcpSegment(raw, packet.payloadOffset, packet.length)
        val key = flowKey(packet, segment)

        if (segment.hasSyn && !segment.hasAck) {
            flows[key]?.let { existing -> existing.onSynRetransmit(segment); return }
            if (flows.size >= maxFlows) {
                AppLog.warn("RivoTunRelay", "Flow table full ($maxFlows) — dropping SYN to $key")
                return
            }
            val flow = TcpFlow(
                key = key,
                sourceIp = packet.sourceAddress.copyOf(),
                destinationIp = packet.destinationAddress.copyOf(),
                sourcePort = segment.sourcePort,
                destinationPort = segment.destinationPort,
                clientIsn = segment.sequenceNumber,
                relay = this
            )
            flows[key] = flow
            stats.flowsOpened.incrementAndGet()
            stats.activeFlows.incrementAndGet()
            flow.onSyn()
            return
        }

        val flow = flows[key]
        if (flow == null) {
            if (!segment.hasRst) sendRst(packet, segment)
            return
        }
        flow.onClientSegment(segment, raw, packet.length)
    }

    private fun flowKey(packet: Ipv4Packet, segment: TcpSegment): String =
        "${IpUtils.ipToString(packet.sourceAddress, 0)}:${segment.sourcePort}>${IpUtils.ipToString(packet.destinationAddress, 0)}:${segment.destinationPort}"

    internal fun inject(packet: ByteArray) {
        synchronized(outputLock) {
            if (::outputStream.isInitialized) {
                runCatching {
                    outputStream.write(packet)
                    outputStream.flush()
                }
            }
        }
    }

    internal fun removeFlow(key: String) {
        if (flows.remove(key) != null) stats.activeFlows.decrementAndGet()
    }

    internal fun openEngineStream(host: String, port: Int): TunnelStream? = try {
        kotlinx.coroutines.runBlocking { engine.openStream(host, port) }
    } catch (e: Exception) {
        AppLog.warn("RivoTunRelay", "Engine stream to $host:$port failed: ${e.message}")
        null
    }

    internal fun sendTcpSegment(flow: TcpFlow, flags: Int, sequenceNumber: Long, acknowledgmentNumber: Long,
                                payload: ByteArray, payloadOffset: Int, payloadLength: Int) {
        val tcp = TcpSegment.buildSegment(
            srcIp = flow.destinationIp, dstIp = flow.sourceIp,
            srcPort = flow.destinationPort, dstPort = flow.sourcePort,
            sequenceNumber = sequenceNumber, acknowledgmentNumber = acknowledgmentNumber,
            flags = flags, windowSize = windowSize,
            payload = payload, payloadOffset = payloadOffset, payloadLength = payloadLength
        )
        val ip = IpUtils.buildIpv4Packet(
            src = flow.destinationIp, dst = flow.sourceIp, protocol = 6,
            identification = IpIdGenerator.next(), ttl = 64, payload = tcp
        )
        stats.packetsDown.incrementAndGet()
        stats.bytesDown.addAndGet(payloadLength.toLong())
        inject(ip)
    }

    internal fun sendRstForFlow(flow: TcpFlow) {
        val tcp = TcpSegment.buildSegment(
            srcIp = flow.destinationIp, dstIp = flow.sourceIp,
            srcPort = flow.destinationPort, dstPort = flow.sourcePort,
            sequenceNumber = flow.ourSequence(), acknowledgmentNumber = flow.expectedSequence(),
            flags = TcpSegment.FLAG_RST or TcpSegment.FLAG_ACK, windowSize = 0, payload = ByteArray(0)
        )
        inject(
            IpUtils.buildIpv4Packet(
                src = flow.destinationIp, dst = flow.sourceIp, protocol = 6,
                identification = IpIdGenerator.next(), ttl = 64, payload = tcp
            )
        )
    }

    private fun sendRst(packet: Ipv4Packet, segment: TcpSegment) {
        val tcp = TcpSegment.buildSegment(
            srcIp = packet.destinationAddress, dstIp = packet.sourceAddress,
            srcPort = segment.destinationPort, dstPort = segment.sourcePort,
            sequenceNumber = if (segment.hasAck) segment.acknowledgmentNumber else 0L,
            acknowledgmentNumber = segment.sequenceNumber + segment.payloadLength +
                (if (segment.hasSyn || segment.hasFin) 1 else 0),
            flags = TcpSegment.FLAG_RST or TcpSegment.FLAG_ACK, windowSize = 0, payload = ByteArray(0)
        )
        inject(
            IpUtils.buildIpv4Packet(
                src = packet.destinationAddress, dst = packet.sourceAddress, protocol = 6,
                identification = IpIdGenerator.next(), ttl = 64, payload = tcp
            )
        )
    }

    private fun sendIcmpUnreachable(packet: Ipv4Packet, raw: ByteArray, code: Int) {
        // ICMP error must quote the original IP header + first 8 payload bytes (RFC 792).
        val original = packet.payloadLength.coerceAtMost(8)
        val icmp = ByteArray(8 + packet.ihl + original)
        icmp[0] = 3 // destination unreachable
        icmp[1] = code.toByte()
        raw.copyInto(icmp, destinationOffset = 8, startIndex = 0, endIndex = packet.ihl + original)
        val checksum = IpUtils.checksum(icmp)
        icmp[2] = ((checksum ushr 8) and 0xFF).toByte()
        icmp[3] = (checksum and 0xFF).toByte()
        inject(
            IpUtils.buildIpv4Packet(
                src = packet.destinationAddress, dst = packet.sourceAddress, protocol = 1,
                identification = IpIdGenerator.next(), ttl = 64, payload = icmp
            )
        )
    }

    fun reapIdleFlows() {
        val now = System.currentTimeMillis()
        flows.values.filter { now - it.lastActivityAt > flowIdleTimeoutMs }.forEach { flow ->
            AppLog.info("RivoTunRelay", "Reaping idle flow ${flow.key}")
            flow.closeFlow()
        }
    }

    private fun tcpBefore(a: Long, b: Long): Boolean = (a - b) and 0x80000000L != 0L
    private fun tcpAfterOrEqual(a: Long, b: Long): Boolean = (a - b) and 0x80000000L == 0L

    companion object {
        const val ICMP_DEST_PORT_UNREACHABLE = 3
        const val ICMP_DEST_PROTOCOL_UNREACHABLE = 2
    }

    // ------------------------------------------------------------ flow

    private enum class FlowState { SYN_RECEIVED, ESTABLISHED, CLOSING_WRITE, CLOSING_READ, CLOSED }

    inner class TcpFlow(
        val key: String,
        val sourceIp: ByteArray,
        val destinationIp: ByteArray,
        val sourcePort: Int,
        val destinationPort: Int,
        private val clientIsn: Long,
        private val relay: RivoTunRelay
    ) {
        private var state = FlowState.SYN_RECEIVED
        private var expectedClientSeq = clientIsn + 1
        private var ourIsn = (System.nanoTime() and 0x7FFFFFFFL)
        private var ourSeq = ourIsn + 1 // SYN consumes one sequence number
        private var lastClientAck = ourIsn + 1
        private var clientWindow = windowSize
        private var clientFinReceived = false
        private var proxyEof = false
        private var openInFlight = false

        @Volatile var lastActivityAt: Long = System.currentTimeMillis()
            private set

        private var tunnelStream: TunnelStream? = null
        private val writeQueue = LinkedBlockingQueue<ByteArray>(256)
        private val writerLock = Any()
        private val openLock = Any()
        @Volatile private var writerStarted = false

        fun expectedSequence(): Long = synchronized(this) { expectedClientSeq }
        fun ourSequence(): Long = synchronized(this) { ourSeq }

        fun onSyn() {
            lastActivityAt = System.currentTimeMillis()
            sendControl(TcpSegment.FLAG_SYN or TcpSegment.FLAG_ACK)
            AppLog.info("RivoTunRelay", "SYN → ${IpUtils.ipToString(destinationIp, 0)}:$destinationPort")
        }

        fun onSynRetransmit(segment: TcpSegment) {
            lastActivityAt = System.currentTimeMillis()
            if (segment.sequenceNumber == clientIsn) sendControl(TcpSegment.FLAG_SYN or TcpSegment.FLAG_ACK)
        }

        fun onClientSegment(segment: TcpSegment, raw: ByteArray, packetLength: Int) {
            lastActivityAt = System.currentTimeMillis()
            var deliver: ByteArray? = null
            var finReceived = false
            var needsAck = false

            synchronized(this) {
                if (state == FlowState.CLOSED) return

                if (segment.hasRst) {
                    closeFlow()
                    return
                }

                if (segment.hasAck) {
                    val ack = segment.acknowledgmentNumber
                    if (tcpAfterOrEqual(ack, lastClientAck)) lastClientAck = ack
                    clientWindow = segment.windowSize
                    if (state == FlowState.SYN_RECEIVED && ack == ourIsn + 1) state = FlowState.ESTABLISHED
                    (this as java.lang.Object).notifyAll()
                }

                val isRetransmission = segment.sequenceNumber < expectedClientSeq

                if (segment.payloadLength > 0) {
                    when {
                        segment.sequenceNumber == expectedClientSeq -> {
                            val chunk = ByteArray(segment.payloadLength)
                            raw.copyInto(chunk, 0, segment.payloadOffset, segment.payloadOffset + segment.payloadLength)
                            deliver = chunk
                            expectedClientSeq += segment.payloadLength
                            stats.packetsUp.incrementAndGet()
                            stats.bytesUp.addAndGet(chunk.size.toLong())
                            needsAck = true
                        }
                        tcpBefore(segment.sequenceNumber, expectedClientSeq) -> needsAck = true // retransmitted data: re-ACK
                        else -> { sendAckLocked(); return } // out-of-order: drop
                    }
                }

                if (segment.hasFin && !isRetransmission && segment.sequenceNumber + segment.payloadLength == expectedClientSeq) {
                    expectedClientSeq += 1
                    clientFinReceived = true
                    finReceived = true
                    needsAck = true
                }

                if (deliver != null || needsAck) sendAckLocked()
            }

            deliver?.let { enqueueClientData(it) }
            if (finReceived) onClientFin()
        }

        private fun enqueueClientData(chunk: ByteArray) {
            if (!writeQueue.offer(chunk)) {
                AppLog.warn("RivoTunRelay", "Flow $key outbound queue full — dropping (client will retransmit)")
                return
            }
            ensureTunnelStream()
        }

        private fun ensureTunnelStream() {
            synchronized(openLock) {
                if (tunnelStream != null || openInFlight) return
                openInFlight = true
            }
            val dstHost = IpUtils.ipToString(destinationIp, 0)
            val dstPort = destinationPort
            Thread({
                val stream = relay.openEngineStream(dstHost, dstPort)
                synchronized(openLock) {
                    openInFlight = false
                    tunnelStream = stream
                }
                if (stream == null) {
                    resetAndClose()
                    return@Thread
                }
                startProxyReader(stream)
                ensureWriterThread()
            }, "rivo-stream-open-$key").apply { isDaemon = true }.start()
        }

        private fun ensureWriterThread() {
            if (writerStarted) return
            synchronized(writerLock) {
                if (writerStarted) return
                writerStarted = true
                Thread({
                    while (true) {
                        var stream = tunnelStream
                        if (stream == null) {
                            if (state == FlowState.CLOSED) return@Thread
                            try { Thread.sleep(25) } catch (ie: InterruptedException) { return@Thread }
                            continue
                        }
                        val chunk = try {
                            writeQueue.poll(5, TimeUnit.SECONDS)
                        } catch (e: InterruptedException) {
                            if (state == FlowState.CLOSED) return@Thread else continue
                        } ?: continue
                        try {
                            stream.output.write(chunk)
                            stream.output.flush()
                        } catch (e: Exception) {
                            AppLog.warn("RivoTunRelay", "Tunnel write failed for $key: ${e.message}")
                            resetAndClose()
                            return@Thread
                        }
                    }
                }, "rivo-flow-writer-$key").apply { isDaemon = true; start() }
            }
        }

        private fun startProxyReader(stream: TunnelStream) {
            Thread({
                val buffer = ByteArray(maxPayload)
                try {
                    while (state != FlowState.CLOSED) {
                        val read = try {
                            stream.input.read(buffer, 0, buffer.size)
                        } catch (_: Exception) {
                            break
                        }
                        if (read < 0) break
                        sendProxyData(buffer, 0, read)
                    }
                } finally {
                    onProxyEof()
                }
            }, "rivo-flow-reader-$key").apply { isDaemon = true; start() }
        }

        private fun sendProxyData(buffer: ByteArray, offset: Int, length: Int) {
            val deadline = System.currentTimeMillis() + 60_000
            synchronized(this) {
                while (ourSeq - lastClientAck >= clientWindow.toLong()) {
                    if (state == FlowState.CLOSED) return
                    if (System.currentTimeMillis() > deadline) {
                        AppLog.warn("RivoTunRelay", "Window stall on $key — closing flow")
                        closeFlow()
                        return
                    }
                    (this as java.lang.Object).wait(1000)
                }
            }
            sendControlWithData(TcpSegment.FLAG_PSH or TcpSegment.FLAG_ACK, buffer, offset, length)
        }

        private fun onProxyEof() {
            val shouldClose: Boolean
            synchronized(this) {
                if (state == FlowState.CLOSED) return
                proxyEof = true
                sendSegmentLocked(TcpSegment.FLAG_FIN or TcpSegment.FLAG_ACK, ByteArray(0), 0, 0)
                state = if (clientFinReceived) FlowState.CLOSED else FlowState.CLOSING_READ
                shouldClose = state == FlowState.CLOSED
            }
            if (shouldClose) closeFlow()
        }

        private fun onClientFin() {
            runCatching { tunnelStream?.closeWriteSide() }
            val shouldClose = synchronized(this) {
                if (state == FlowState.CLOSED) return
                state = FlowState.CLOSING_WRITE
                proxyEof
            }
            if (shouldClose) closeFlow()
        }

        private fun resetAndClose() {
            runCatching { relay.sendRstForFlow(this) }
            closeFlow()
        }

        private fun sendControl(flags: Int) = sendControlWithData(flags, ByteArray(0), 0, 0)

        private fun sendControlWithData(flags: Int, payload: ByteArray, offset: Int, length: Int) =
            synchronized(this) { sendSegmentLocked(flags, payload, offset, length) }

        /** Must be called while holding `this` monitor. */
        private fun sendSegmentLocked(flags: Int, payload: ByteArray, offset: Int, length: Int) {
            if (state == FlowState.CLOSED) return
            val sequence = ourSeq
            relay.sendTcpSegment(this, flags, sequence, expectedClientSeq, payload, offset, length)
            ourSeq += length + ((if (flags and TcpSegment.FLAG_SYN != 0 || flags and TcpSegment.FLAG_FIN != 0) 1L else 0L))
        }

        private fun sendAckLocked() = sendSegmentLocked(TcpSegment.FLAG_ACK, ByteArray(0), 0, 0)

        fun closeFlow(remove: Boolean = true) {
            synchronized(this) {
                if (state == FlowState.CLOSED) return
                state = FlowState.CLOSED
                (this as java.lang.Object).notifyAll()
            }
            runCatching { tunnelStream?.close() }
            tunnelStream = null
            if (remove) relay.removeFlow(key)
        }
    }
}
