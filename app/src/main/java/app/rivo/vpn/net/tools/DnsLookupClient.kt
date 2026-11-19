package app.rivo.vpn.net.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.security.SecureRandom

data class DnsLookupResult(
    val success: Boolean,
    val server: String,
    val records: List<DnsPacket.DnsRecord> = emptyList(),
    val rCodeLabel: String = "",
    val elapsedMs: Long = 0,
    val error: String? = null
)

class DnsLookupClient {
    private val random = SecureRandom()

    suspend fun lookup(hostname: String, type: Int, server: String = "1.1.1.1", timeoutMs: Int = 5_000): DnsLookupResult =
        withContext(Dispatchers.IO) {
            val cleanHost = hostname.trim().trimEnd('.')
            if (cleanHost.isEmpty()) {
                return@withContext DnsLookupResult(false, server, error = "Hostname must not be empty")
            }
            val serverAddress = runCatching { InetAddress.getByName(server.trim()) }.getOrNull()
                ?: return@withContext DnsLookupResult(false, server, error = "Resolver '$server' could not be resolved as an IP address")

            val id = random.nextInt(0xFFFF)
            val query = DnsPacket.buildQuery(id, cleanHost, type)
            val start = System.currentTimeMillis()
            val socket = DatagramSocket()
            try {
                socket.soTimeout = timeoutMs
                socket.send(DatagramPacket(query, query.size, serverAddress, 53))
                val buffer = ByteArray(4096)
                val packet = DatagramPacket(buffer, buffer.size)
                socket.receive(packet)
                val elapsed = System.currentTimeMillis() - start
                val response = DnsPacket.parseResponse(buffer.copyOf(packet.length))
                if (response.id != id) {
                    return@withContext DnsLookupResult(false, server, error = "DNS response ID mismatch (possible spoofing)")
                }
                DnsLookupResult(
                    success = response.isSuccess,
                    server = server,
                    records = response.answers,
                    rCodeLabel = response.rCodeLabel,
                    elapsedMs = elapsed
                )
            } catch (e: java.net.SocketTimeoutException) {
                DnsLookupResult(false, server, error = "Resolver $server did not answer within ${timeoutMs}ms")
            } catch (e: Exception) {
                DnsLookupResult(false, server, error = e.message ?: e.javaClass.simpleName)
            } finally {
                runCatching { socket.close() }
            }
        }
}
