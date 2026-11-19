package app.rivo.vpn.net.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.security.cert.X509Certificate
import java.text.DateFormat
import java.util.Date
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLParameters
import javax.net.ssl.SSLSocket

data class TlsReport(
    val success: Boolean,
    val host: String,
    val port: Int,
    val protocol: String? = null,
    val cipherSuite: String? = null,
    val issuer: String? = null,
    val subject: String? = null,
    val validFrom: String? = null,
    val validTo: String? = null,
    val daysUntilExpiry: Long? = null,
    val subjectAltNames: List<String> = emptyList(),
    val error: String? = null
)

/** Real TLS handshake inspection — connects, negotiates, and reads the presented certificate chain. */
object TlsInspector {

    suspend fun inspect(host: String, port: Int, sni: String? = null): TlsReport = withContext(Dispatchers.IO) {
        val cleanHost = host.trim()
        if (cleanHost.isEmpty()) return@withContext TlsReport(false, cleanHost, port, error = "Host must not be empty")
        if (port !in 1..65535) return@withContext TlsReport(false, cleanHost, port, error = "Port must be between 1 and 65535")

        var socket: SSLSocket? = null
        return@withContext try {
            val context = SSLContext.getDefault()
            socket = context.socketFactory.createSocket() as SSLSocket
            socket.connect(InetSocketAddress(cleanHost, port), 8_000)
            socket.soTimeout = 8_000
            if (!sni.isNullOrBlank()) {
                val params: SSLParameters = socket.sslParameters
                params.serverNames = listOf(SNIHostName(sni.trim()))
                socket.sslParameters = params
            }
            socket.startHandshake()
            val session = socket.session
            val cert = session.peerCertificates.firstOrNull() as? X509Certificate
            val now = System.currentTimeMillis()
            val df = DateFormat.getDateInstance(DateFormat.MEDIUM)
            TlsReport(
                success = true,
                host = cleanHost,
                port = port,
                protocol = session.protocol,
                cipherSuite = session.cipherSuite,
                issuer = cert?.issuerX500Principal?.name,
                subject = cert?.subjectX500Principal?.name,
                validFrom = cert?.notBefore?.let { df.format(it) },
                validTo = cert?.notAfter?.let { df.format(it) },
                daysUntilExpiry = cert?.let { (it.notAfter.time - now) / (1000 * 60 * 60 * 24) },
                subjectAltNames = cert?.subjectAlternativeNames?.mapNotNull { entry ->
                    // entry: [type, value]; type 2 = DNS name
                    if ((entry.getOrNull(0) as? Int) == 2) entry.getOrNull(1) as? String else null
                } ?: emptyList()
            )
        } catch (e: Exception) {
            TlsReport(false, cleanHost, port, error = e.message ?: "TLS handshake failed")
        } finally {
            runCatching { socket?.close() }
        }
    }
}
