package app.rivo.vpn.ui.screens.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.net.tools.ConfigTester
import app.rivo.vpn.net.tools.ConnectionDiagnostics
import app.rivo.vpn.net.tools.StageStatus
import app.rivo.vpn.net.tools.DnsLookupClient
import app.rivo.vpn.net.tools.DnsPacket
import app.rivo.vpn.net.tools.HostChecker
import app.rivo.vpn.net.tools.IpLookup
import app.rivo.vpn.net.tools.NetworkInspector
import app.rivo.vpn.net.tools.PortChecker
import app.rivo.vpn.net.tools.SpeedTest
import app.rivo.vpn.net.tools.TcpPing
import app.rivo.vpn.net.tools.TlsInspector
import app.rivo.vpn.net.tools.Traceroute
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoDivider
import app.rivo.vpn.ui.theme.RivoColors
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ToolDetailScreen(toolId: String, onBack: () -> Unit) {
    val spec = TOOLS.find { it.id == toolId }
    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Text(spec?.title ?: "Tool", fontWeight = FontWeight.ExtraBold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
            when (toolId) {
                "ip" -> IpLookupTool()
                "ping" -> PingTool()
                "speed" -> SpeedTool()
                "host" -> HostCheckerTool()
                "dns" -> DnsTool()
                "port" -> PortCheckerTool()
                "tls" -> TlsTool()
                "traceroute" -> TracerouteTool()
                "netinfo" -> NetworkInfoTool()
                "diagnostics" -> DiagnosticsTool()
                "validate" -> ConfigValidatorTool()
                "tester" -> ConfigTesterTool()
                "json" -> JsonValidatorTool()
                else -> Text("Unknown tool", color = RivoColors.Error)
            }
            Spacer(Modifier.height(30.dp))
        }
    }
}

// ------------------------------------------------------------ shared bits

@Composable
private fun InfoNote(text: String) {
    Row(verticalAlignment = Alignment.Top, modifier = Modifier.padding(vertical = 8.dp)) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = RivoColors.SecondaryText, modifier = Modifier.size(14.dp))
        Spacer(Modifier.size(6.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
    }
}

@Composable
private fun ActionButton(text: String, loading: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        enabled = !loading,
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(containerColor = RivoColors.PrimaryPurple)
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
            Spacer(Modifier.size(8.dp))
        }
        Text(text)
    }
}

@Composable
private fun ResultCard(content: @Composable () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), radius = 18.dp) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun ResultLine(label: String, value: String, valueColor: Color = RivoColors.PrimaryText) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.fillMaxWidth(0.42f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = valueColor, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
    RivoDivider()
}

@Composable
private fun LoadingLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 10.dp)) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Spacer(Modifier.size(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText)
    }
}

@Composable
private fun ErrorLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 10.dp)) {
        Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = RivoColors.Error, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = RivoColors.Error)
    }
}

// ------------------------------------------------------------ IP lookup

@Composable
private fun IpLookupTool() {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<app.rivo.vpn.net.tools.PublicIpInfo?>(null) }

    Text("See the IP address the world sees for this connection — with the tunnel up, this is your exit node.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(10.dp))
    ActionButton("Look up public IP", loading, {
        loading = true
        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            result = IpLookup.lookup()
            loading = false
        }
    })
    result?.let { r ->
        ResultCard {
            if (r.success) {
                Text(r.ip ?: "—", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryPurpleDark)
                Spacer(Modifier.height(8.dp))
                r.country?.let { ResultLine("Country", it) }
                r.city?.let { ResultLine("City", it) }
                r.isp?.let { ResultLine("ISP", it) }
            } else {
                ErrorLine(r.error ?: "Lookup failed")
            }
        }
    }
    InfoNote("Queries api.ipify.org and ipwho.is over HTTPS. Nothing is sent except what a normal web request discloses.")
}

// ------------------------------------------------------------ ping

@Composable
private fun PingTool() {
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("1.1.1.1") }
    var port by remember { mutableStateOf("443") }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<TcpPing.PingResult?>(null) }

    Text("Measures TCP connect latency from this device. ICMP echo needs privileges Android apps don't have, so RIVO probes TCP instead.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host") }, singleLine = true, modifier = Modifier.weight(2f))
        OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    ActionButton("Ping 4 times", loading, {
        loading = true
        scope.launch {
            result = TcpPing.ping(host, port.toIntOrNull() ?: 443, attempts = 4)
            loading = false
        }
    })
    result?.let { r ->
        if (r.error != null) {
            ResultCard { ErrorLine(r.error) }
        } else {
            ResultCard {
                ResultLine("Transmitted / received", "${r.transmitted} / ${r.received}")
                ResultLine("Min latency", if (r.min >= 0) "${r.min} ms" else "—")
                ResultLine("Avg latency", if (r.avg >= 0) "${r.avg} ms" else "—", RivoColors.PrimaryPurpleDark)
                ResultLine("Max latency", if (r.max >= 0) "${r.max} ms" else "—")
                ResultLine("Loss", "${r.lossPercent}%", if (r.lossPercent > 0) RivoColors.Error else RivoColors.Success)
                Text("Attempts: " + r.latencies.joinToString("  ") { if (it < 0) "timeout" else "${it} ms" }, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
            }
        }
    }
}

// ------------------------------------------------------------ speed test

@Composable
private fun SpeedTool() {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var resultOk by remember { mutableStateOf(true) }

    Text("Streams 10 MB down / 5 MB up through speed.cloudflare.com and computes real throughput for this connection (through the tunnel, when connected).", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ActionButton("Test download", loading, {
            loading = true; result = null
            scope.launch {
                val r = SpeedTest.downloadTest()
                result = if (r.success) "Download: ${String.format(java.util.Locale.US, "%.1f", r.megabitsPerSecond)} Mbps (${app.rivo.vpn.core.util.Formatters.bytes(r.bytesTransferred)} in ${r.elapsedMs} ms)" else r.error ?: "Download failed"
                resultOk = r.success
                loading = false
            }
        }, modifier = Modifier.weight(1f))
        ActionButton("Test upload", loading, {
            loading = true; result = null
            scope.launch {
                val r = SpeedTest.uploadTest()
                result = if (r.success) "Upload: ${String.format(java.util.Locale.US, "%.1f", r.megabitsPerSecond)} Mbps (${app.rivo.vpn.core.util.Formatters.bytes(r.bytesTransferred)} in ${r.elapsedMs} ms)" else r.error ?: "Upload failed"
                resultOk = r.success
                loading = false
            }
        }, modifier = Modifier.weight(1f))
    }
    if (loading) LoadingLine("Measuring — this can take up to 25 seconds…")
    result?.let { r -> ResultCard { if (resultOk) ResultLine("Result", r, RivoColors.PrimaryPurpleDark) else ErrorLine(r) } }
    InfoNote("Uses Cloudflare's public speed-test endpoints (speed.cloudflare.com/__down and /__up). No account or key required.")
}

// ------------------------------------------------------------ host checker

@Composable
private fun HostCheckerTool() {
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<HostChecker.HostInfo?>(null) }

    Text("Resolves a hostname to its addresses and reports reverse DNS.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Hostname or IP (e.g. example.com)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    ActionButton("Check host", loading, {
        loading = true
        scope.launch {
            result = HostChecker.check(host)
            loading = false
        }
    })
    result?.let { r ->
        ResultCard {
            if (!r.success) {
                ErrorLine(r.error ?: "Resolution failed")
            } else {
                r.addresses.forEachIndexed { i, address -> ResultLine(if (i == 0) "Addresses" else "", address) }
                r.reverseDns?.let { ResultLine("Reverse DNS", it) }
            }
        }
    }
}

// ------------------------------------------------------------ DNS lookup

@Composable
private fun DnsTool() {
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("") }
    var server by remember { mutableStateOf("1.1.1.1") }
    var type by remember { mutableStateOf(DnsPacket.TYPE_A) }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<app.rivo.vpn.net.tools.DnsLookupResult?>(null) }

    val types = listOf(
        DnsPacket.TYPE_A to "A", DnsPacket.TYPE_AAAA to "AAAA", DnsPacket.TYPE_MX to "MX",
        DnsPacket.TYPE_NS to "NS", DnsPacket.TYPE_TXT to "TXT", DnsPacket.TYPE_CNAME to "CNAME"
    )

    Text("Raw DNS query to a resolver of your choice, parsed on-device.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Hostname (e.g. example.com)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(value = server, onValueChange = { server = it }, label = { Text("Resolver (IP)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        types.forEach { (recordType, label) ->
            FilterChip(selected = type == recordType, onClick = { type = recordType }, label = { Text(label) })
        }
    }
    Spacer(Modifier.height(10.dp))
    ActionButton("Look up", loading, {
        loading = true
        scope.launch {
            result = DnsLookupClient().lookup(host, type, server)
            loading = false
        }
    })
    result?.let { r ->
        ResultCard {
            if (!r.success) {
                ErrorLine(r.error ?: r.rCodeLabel.ifEmpty { "Query failed" })
            } else if (r.records.isEmpty()) {
                Text("NOERROR — no records of this type (${r.rCodeLabel})", color = RivoColors.SecondaryText, style = MaterialTheme.typography.bodySmall)
            } else {
                r.records.forEach { record ->
                    ResultLine("${record.typeLabel}  ·  TTL ${record.ttl}s", record.value)
                }
                Text("Answered by ${r.server} in ${r.elapsedMs} ms", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
            }
        }
    }
}

// ------------------------------------------------------------ port checker

@Composable
private fun PortCheckerTool() {
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("") }
    var portsText by remember { mutableStateOf("22, 80, 443, 8080, 8443") }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<List<PortChecker.PortResult>?>(null) }
    var hostError by remember { mutableStateOf(false) }

    Text("Tests whether TCP ports accept connections on a host.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(value = portsText, onValueChange = { portsText = it }, label = { Text("Ports (comma-separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    ActionButton("Check ports", loading, {
        loading = true; result = null; hostError = false
        val ports = portsText.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..65535 }.distinct().take(32)
        scope.launch {
            val (ok, results) = PortChecker.check(host, ports)
            hostError = !ok
            result = results
            loading = false
        }
    })
    if (hostError) ResultCard { ErrorLine("Host could not be resolved") }
    result?.let { ports ->
        if (ports.isNotEmpty()) {
            ResultCard {
                ports.forEach { r ->
                    ResultLine("Port ${r.port}", if (r.open) "OPEN — ${r.latencyMs} ms" else "closed / filtered", if (r.open) RivoColors.Success else RivoColors.SecondaryText)
                }
            }
        }
    }
}

// ------------------------------------------------------------ TLS checker

@Composable
private fun TlsTool() {
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("443") }
    var sni by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<app.rivo.vpn.net.tools.TlsReport?>(null) }

    Text("Performs a full TLS handshake and inspects the presented certificate chain.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host") }, singleLine = true, modifier = Modifier.weight(2f))
        OutlinedTextField(value = port, onValueChange = { port = it }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(1f))
    }
    Spacer(Modifier.height(8.dp))
    OutlinedTextField(value = sni, onValueChange = { sni = it }, label = { Text("SNI override (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    ActionButton("Inspect TLS", loading, {
        loading = true
        scope.launch {
            result = TlsInspector.inspect(host, port.toIntOrNull() ?: 443, sni.ifBlank { null })
            loading = false
        }
    })
    result?.let { r ->
        ResultCard {
            if (!r.success) {
                ErrorLine(r.error ?: "Handshake failed")
            } else {
                ResultLine("Protocol", r.protocol ?: "—")
                ResultLine("Cipher suite", r.cipherSuite ?: "—")
                ResultLine("Subject", r.subject ?: "—")
                ResultLine("Issuer", r.issuer ?: "—")
                ResultLine("Valid from", r.validFrom ?: "—")
                ResultLine("Valid to", r.validTo ?: "—", if ((r.daysUntilExpiry ?: 999) < 14) RivoColors.Warning else RivoColors.PrimaryText)
                r.daysUntilExpiry?.let { ResultLine("Days until expiry", "$it days", if (it < 14) RivoColors.Warning else RivoColors.Success) }
                if (r.subjectAltNames.isNotEmpty()) {
                    Text("Subject alt names (first 6):", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.padding(top = 6.dp))
                    r.subjectAltNames.take(6).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText) }
                }
            }
        }
    }
}

// ------------------------------------------------------------ traceroute

@Composable
private fun TracerouteTool() {
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<app.rivo.vpn.net.tools.TracerouteResult?>(null) }

    Text("Traces the route to a host using the system ping with increasing TTLs. Hops that stay silent are shown as timeouts.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host (e.g. 1.1.1.1 or example.com)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(10.dp))
    ActionButton("Trace route", loading, {
        loading = true
        scope.launch {
            result = Traceroute.trace(host)
            loading = false
        }
    })
    result?.let { r ->
        ResultCard {
            if (!r.success) {
                ErrorLine(r.error ?: "Trace failed")
            } else {
                r.hops.forEach { hop ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text("%2d".format(hop.ttl), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = RivoColors.SecondaryText, modifier = Modifier.size(30.dp))
                        Text(
                            hop.address ?: "* * *  (timeout)",
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                hop.reachedDestination -> RivoColors.Success
                                hop.address == null -> RivoColors.SecondaryText
                                else -> RivoColors.PrimaryText
                            },
                            modifier = Modifier.weight(1f)
                        )
                        hop.rttMs?.let { Text("${String.format(java.util.Locale.US, "%.1f", it)} ms", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText) }
                    }
                }
            }
        }
    }
    InfoNote("Requires the toybox ping binary (present on stock Android). Some carriers rate-limit or filter ICMP; missing hops are reported honestly.")
}

// ------------------------------------------------------------ network info

@Composable
private fun NetworkInfoTool() {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(NetworkInspector.snapshot(context)) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Live snapshot of the active network, as reported by Android.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText, modifier = Modifier.weight(1f))
        IconButton(onClick = { snapshot = NetworkInspector.snapshot(context) }) {
            Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = RivoColors.PrimaryPurple)
        }
    }
    Spacer(Modifier.height(8.dp))
    ResultCard {
        ResultLine("Transport", snapshot.transport)
        ResultLine("Metered", if (snapshot.metered) "Yes" else "No")
        ResultLine("Link downstream", if (snapshot.downstreamKbps > 0) "${snapshot.downstreamKbps / 1000} Mbps" else "Unknown")
        ResultLine("Link upstream", if (snapshot.upstreamKbps > 0) "${snapshot.upstreamKbps / 1000} Mbps" else "Unknown")
        ResultLine("IPv4 addresses", snapshot.ipv4Addresses.ifEmpty { listOf("None found") }.joinToString(", "))
    }
    InfoNote(snapshot.dnsServersNote)
}

// ------------------------------------------------------------ diagnostics

@Composable
private fun DiagnosticsTool() {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var items by remember { mutableStateOf<List<app.rivo.vpn.net.tools.DiagnosticItem>>(emptyList()) }

    val activeConfigId by graph.preferences.settings.collectAsState(initial = app.rivo.vpn.data.prefs.RivoSettings())
    val activeId = activeConfigId.activeConfigId

    Text("Real end-to-end checks: connectivity, DNS, VPN permission, the selected configuration's engine, and endpoint latency.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    ActionButton("Run diagnostics", loading, {
        loading = true
        scope.launch {
            val config = activeId?.let { graph.configRepository.getById(it) }
            items = ConnectionDiagnostics.run(context, config)
            loading = false
        }
    })
    if (loading) LoadingLine("Probing…")
    items.forEach { item ->
        ResultCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (item.ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = if (item.ok) RivoColors.Success else RivoColors.Error,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.size(10.dp))
                Column {
                    Text(item.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                    Text(item.detail, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                }
            }
        }
    }
}

// ------------------------------------------------------------ config validator

@Composable
private fun ConfigValidatorTool() {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<String>?>(null) }
    var loading by remember { mutableStateOf(false) }

    Text("Validate a configuration by pasting its share link (vmess://, vless://, trojan://, ss://, ssr://, hysteria2://, WireGuard .conf-ish text, or raw Xray JSON). The check runs the real engine validation — the same code path used when saving.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = input,
        onValueChange = { input = it; results = null },
        label = { Text("Share link or config text") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 3,
        shape = RoundedCornerShape(14.dp)
    )
    Spacer(Modifier.height(10.dp))
    ActionButton("Validate", loading, {
        val text = input.trim()
        loading = true
        scope.launch {
            results = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                if (text.isBlank()) return@withContext listOf("Nothing to validate — paste a share link or config text")
                when (val parsed = app.rivo.vpn.net.parsers.ShareLinkParser.parse(text)) {
                    is app.rivo.vpn.net.parsers.ShareLinkResult.Error -> listOf(parsed.message)
                    is app.rivo.vpn.net.parsers.ShareLinkResult.Success -> {
                        val configs = parsed.configs
                        val lines = mutableListOf<String>()
                        configs.forEachIndexed { index, config ->
                            val engine = app.rivo.vpn.engine.EngineFactory.create(config.protocol) { true }
                            val validation = engine.validateConfiguration(config)
                            if (validation.valid) {
                                lines += "Config ${index + 1} (${config.protocol.label}): valid ✓"
                            } else {
                                lines += "Config ${index + 1} (${config.protocol.label}):"
                                lines += validation.errors.map { "  • $it" }
                            }
                        }
                        if (lines.isEmpty()) listOf("The input was parsed but produced no configurations") else lines
                    }
                }
            }
            loading = false
        }
    })
    results?.let { lines ->
        Spacer(Modifier.height(8.dp))
        ResultCard {
            lines.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodySmall, color = if (line.trimStart().startsWith("•") || line.contains("Error") || line.contains("Invalid")) RivoColors.Error else RivoColors.PrimaryText)
            }
        }
    }
}

// ------------------------------------------------------------ JSON validator

@Composable
private fun JsonValidatorTool() {
    var input by remember { mutableStateOf("") }
    var report by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    Text("Validate raw JSON (e.g. an Xray-core outbounds document). Errors report line, column and the offending character offset when available.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText)
    Spacer(Modifier.height(12.dp))
    OutlinedTextField(
        value = input,
        onValueChange = { input = it; report = null },
        label = { Text("JSON document") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 6,
        shape = RoundedCornerShape(14.dp)
    )
    Spacer(Modifier.height(10.dp))
    ActionButton("Validate JSON", false, {
        report = runCatching {
            val element = kotlinx.serialization.json.Json.parseToJsonElement(input)
            val pretty = kotlinx.serialization.json.Json { prettyPrint = true }.encodeToString(kotlinx.serialization.json.JsonElement.serializer(), element)
            true to "Valid JSON — ${element.toString().length} chars when compact.\n\n$pretty"
        }.getOrElse { e ->
            val msg = e.message ?: e.toString()
            // kotlinx.serialization reports "at offset N" — convert to line/column
            val offset = Regex("offset (\\d+)").find(msg)?.groupValues?.get(1)?.toIntOrNull()
            val position = if (offset != null && offset <= input.length) {
                val before = input.substring(0, offset)
                val line = before.count { it == '\n' } + 1
                val col = offset - before.lastIndexOf('\n')
                " (line $line, column $col, offset $offset)"
            } else ""
            false to "Invalid JSON$position\n$msg"
        }
    })
    report?.let { (ok, text) ->
        Spacer(Modifier.height(8.dp))
        ResultCard {
            Text(text, style = MaterialTheme.typography.bodySmall, color = if (ok) RivoColors.Success else RivoColors.Error)
        }
    }
}


// ------------------------------------------------------------ config tester

@Composable
private fun ConfigTesterTool() {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()
    var configs by remember { mutableStateOf<List<app.rivo.vpn.core.model.VpnConfig>>(emptyList()) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<app.rivo.vpn.net.tools.StageResult>?>(null) }
    var running by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        configs = graph.configRepository.getAll()
        if (selectedId == null) selectedId = configs.firstOrNull()?.id
    }

    Text(
        "Runs eleven real stages against a saved configuration: syntax, required fields, format, cross-field validation, DNS resolution, reachability, engine init, handshake, authentication, tunnel establishment and traffic forwarding. A stage only passes if it actually executed. While a VPN session is active the network stages are blocked — the tester never interrupts your connection.",
        style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText
    )
    Spacer(Modifier.height(12.dp))

    if (configs.isEmpty()) {
        InfoNote("No saved configurations yet — import or create one in the Configs tab first.")
        return
    }

    configs.forEach { config ->
        val isSelected = config.id == selectedId
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (isSelected) RivoColors.SoftPurple else Color.Transparent)
                .clickable { selectedId = config.id; results = null }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(config.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${config.protocol.label} · ${config.endpointSummary()}", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
            }
            if (isSelected) Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = RivoColors.PrimaryPurple, modifier = Modifier.size(18.dp))
        }
    }

    Spacer(Modifier.height(12.dp))
    ActionButton(if (running) "Testing…" else "Run full test", running, onClick = {
        val config = configs.find { it.id == selectedId } ?: return@ActionButton
        running = true
        results = null
        scope.launch {
            results = ConfigTester.run(config)
            running = false
        }
    })

    results?.let { list ->
        Spacer(Modifier.height(16.dp))
        GlassCard(Modifier.fillMaxWidth(), radius = 18.dp) {
            Column(Modifier.padding(16.dp)) {
                Text(ConfigTester.verdict(list), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                Spacer(Modifier.height(8.dp))
                list.forEach { result ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                        val (chipColor, label) = when (result.status) {
                            StageStatus.PASS -> RivoColors.Success to "PASS"
                            StageStatus.FAIL -> RivoColors.Error to "FAIL"
                            StageStatus.WARNING -> RivoColors.Warning to "WARN"
                            StageStatus.NOT_TESTED -> RivoColors.SecondaryText to "NOT TESTED"
                            StageStatus.BLOCKED -> RivoColors.PrimaryPurple to "BLOCKED"
                        }
                        Box(
                            Modifier.clip(RoundedCornerShape(8.dp)).background(chipColor.copy(alpha = 0.15f)).padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = chipColor)
                        }
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(result.stage.label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
                            Text(result.detail, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                            result.suggestion?.let {
                                Text("Fix: $it", style = MaterialTheme.typography.labelSmall, color = RivoColors.PrimaryPurpleDark)
                            }
                        }
                    }
                }
            }
        }
    }
}
