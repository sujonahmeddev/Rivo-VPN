package app.rivo.vpn.ui.screens.custom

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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.engine.EngineFactory
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoSectionLabel
import app.rivo.vpn.ui.theme.RivoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Custom configuration builder.
 *
 * Form fields per protocol family map onto [VpnConfig] + extras exactly as the engines
 * read them. Saving runs the REAL engine validation (EngineFactory → validateConfiguration)
 * — a configuration that fails validation is refused, never silently stored as broken.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomConfigScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()

    var protocol by remember { mutableStateOf(Protocol.SSH) }
    var protocolMenu by remember { mutableStateOf(false) }

    // Common fields
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("22") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }

    // SSH extras
    var privateKey by remember { mutableStateOf("") }
    var hostKeyFingerprint by remember { mutableStateOf("") }
    var keepAlive by remember { mutableStateOf("30") }
    var timeout by remember { mutableStateOf("10") }

    // Xray / shadowsocks extras
    var uuid by remember { mutableStateOf("") }
    var method by remember { mutableStateOf("aes-256-gcm") }
    var network by remember { mutableStateOf("tcp") }
    var wsPath by remember { mutableStateOf("") }
    var wsHost by remember { mutableStateOf("") }
    var sni by remember { mutableStateOf("") }
    var security by remember { mutableStateOf("tls") }
    var fingerprint by remember { mutableStateOf("chrome") }
    var publicKey by remember { mutableStateOf("") }
    var shortId by remember { mutableStateOf("") }
    var serviceName by remember { mutableStateOf("") }
    var flow by remember { mutableStateOf("") }

    // WireGuard extras
    var peerPublicKey by remember { mutableStateOf("") }
    var allowedIps by remember { mutableStateOf("0.0.0.0/0, ::/0") }
    var wgDns by remember { mutableStateOf("") }
    var wgKeepAlive by remember { mutableStateOf("25") }

    // SlowDNS / DNSTT extras
    var nameserver by remember { mutableStateOf("") }
    var tunnelKey by remember { mutableStateOf("") }

    // Shadowsocks 2022 / SSR / Hysteria2 / RAW JSON extras
    var ssProtocol by remember { mutableStateOf("auth_aes128_md5") }
    var ssObfs by remember { mutableStateOf("tls1.2_ticket_auth") }
    var obfsPassword by remember { mutableStateOf("") }
    var upMbps by remember { mutableStateOf("100") }
    var downMbps by remember { mutableStateOf("100") }
    var allowInsecure by remember { mutableStateOf(false) }
    var rawJson by remember { mutableStateOf("""{"outbounds": [{"tag": "proxy", "protocol": "freedom", "settings": {}}]}""") }
    var wsTls by remember { mutableStateOf("true") }
    var wgMtu by remember { mutableStateOf("1380") }
    var wgAddresses by remember { mutableStateOf("10.7.0.2/32") }

    // SOCKS dialect (SOCKS_PROXY only): "5" = SOCKS5 (default), "4" = SOCKS4/a
    var socksVersion by remember { mutableStateOf("5") }

    // Upstream chaining (proxy protocols)
    var upstreamHost by remember { mutableStateOf("") }
    var upstreamPort by remember { mutableStateOf("") }
    var upstreamUsername by remember { mutableStateOf("") }
    var upstreamPassword by remember { mutableStateOf("") }

    var setActive by remember { mutableStateOf(false) }
    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var saving by remember { mutableStateOf(false) }

    val portValid = port.toIntOrNull()?.let { it in 1..65535 } == true

    fun buildConfig(): VpnConfig {
        val extras = mutableMapOf<String, String>()
        when (protocol) {
            Protocol.SSH, Protocol.SSH_SSL, Protocol.SSH_WS -> {
                privateKey.trim().takeIf { it.isNotBlank() }?.let { extras["privateKey"] = it }
                hostKeyFingerprint.trim().takeIf { it.isNotBlank() }?.let { extras["hostKeyFingerprint"] = it }
                keepAlive.toIntOrNull()?.let { extras["keepAlive"] = it.toString() }
                timeout.toIntOrNull()?.let { extras["timeout"] = it.toString() }
                when (protocol) {
                    Protocol.SSH_SSL -> {
                        sni.trim().takeIf { it.isNotBlank() }?.let { extras["sni"] = it }
                        if (allowInsecure) extras["allowInsecure"] = "true"
                    }
                    Protocol.SSH_WS -> {
                        wsPath.trim().takeIf { it.isNotBlank() }?.let { extras["wsPath"] = it }
                        wsHost.trim().takeIf { it.isNotBlank() }?.let { extras["wsHost"] = it }
                        extras["wsTls"] = if (wsTls.equals("false", true)) "false" else "true"
                        if (allowInsecure) extras["allowInsecure"] = "true"
                    }
                    else -> Unit
                }
            }
            Protocol.HTTP_PROXY, Protocol.SOCKS_PROXY -> {
                timeout.toIntOrNull()?.let { extras["timeout"] = it.toString() }
                upstreamHost.trim().takeIf { it.isNotBlank() }?.let { extras["upstreamHost"] = it }
                upstreamPort.toIntOrNull()?.let { extras["upstreamPort"] = it.toString() }
                upstreamUsername.takeIf { it.isNotBlank() }?.let { extras["upstreamUsername"] = it }
                upstreamPassword.takeIf { it.isNotBlank() }?.let { extras["upstreamPassword"] = it }
            }
            Protocol.VMESS, Protocol.VLESS, Protocol.TROJAN -> {
                uuid.trim().takeIf { it.isNotBlank() }?.let { extras["uuid"] = it }
                extras["network"] = network
                wsPath.trim().takeIf { it.isNotBlank() }?.let { extras["wsPath"] = it }
                wsHost.trim().takeIf { it.isNotBlank() }?.let { extras["wsHost"] = it }
                serviceName.trim().takeIf { it.isNotBlank() }?.let { extras["serviceName"] = it }
                sni.trim().takeIf { it.isNotBlank() }?.let { extras["sni"] = it }
                extras["security"] = security
                fingerprint.trim().takeIf { it.isNotBlank() }?.let { extras["fingerprint"] = it }
                publicKey.trim().takeIf { it.isNotBlank() }?.let { extras["publicKey"] = it }
                shortId.trim().takeIf { it.isNotBlank() }?.let { extras["shortId"] = it }
                flow.trim().takeIf { it.isNotBlank() }?.let { extras["flow"] = it }
            }
            Protocol.SHADOWSOCKS, Protocol.SHADOWSOCKS_2022 -> {
                method.trim().takeIf { it.isNotBlank() }?.let { extras["method"] = it }
                extras["network"] = network
                sni.trim().takeIf { it.isNotBlank() }?.let { extras["sni"] = it }
                extras["security"] = security
            }
            Protocol.SHADOWSOCKSR -> {
                method.trim().takeIf { it.isNotBlank() }?.let { extras["method"] = it }
                ssProtocol.trim().takeIf { it.isNotBlank() }?.let { extras["protocol"] = it }
                ssObfs.trim().takeIf { it.isNotBlank() }?.let { extras["obfs"] = it }
                extras["network"] = "tcp"
            }
            Protocol.HYSTERIA2 -> {
                sni.trim().takeIf { it.isNotBlank() }?.let { extras["sni"] = it }
                obfsPassword.trim().takeIf { it.isNotBlank() }?.let { extras["obfsPassword"] = it }
                upMbps.toIntOrNull()?.let { extras["upMbps"] = it.toString() }
                downMbps.toIntOrNull()?.let { extras["downMbps"] = it.toString() }
                if (allowInsecure) extras["allowInsecure"] = "true"
            }
            Protocol.RAW_XRAY -> {
                extras["rawJson"] = rawJson
            }
            Protocol.WIREGUARD -> {
                privateKey.trim().takeIf { it.isNotBlank() }?.let { extras["privateKey"] = it }
                peerPublicKey.trim().takeIf { it.isNotBlank() }?.let { extras["peerPublicKey"] = it }
                allowedIps.trim().takeIf { it.isNotBlank() }?.let { extras["allowedIps"] = it }
                wgDns.trim().takeIf { it.isNotBlank() }?.let { extras["dns"] = it }
                wgKeepAlive.toIntOrNull()?.let { extras["keepAlive"] = it.toString() }
                wgMtu.toIntOrNull()?.let { extras["mtu"] = it.toString() }
                wgAddresses.trim().takeIf { it.isNotBlank() }?.let { extras["addresses"] = it }
            }
            Protocol.SLOWDNS, Protocol.DNSTT -> {
                nameserver.trim().takeIf { it.isNotBlank() }?.let { extras["nameserver"] = it }
                tunnelKey.trim().takeIf { it.isNotBlank() }?.let { extras["publicKey"] = it }
            }
            Protocol.SSL_TLS -> {
                sni.trim().takeIf { it.isNotBlank() }?.let { extras["sni"] = it }
            }
            Protocol.OPENVPN -> Unit
        }
        return VpnConfig(
            name = name.trim(),
            protocol = protocol,
            host = host.trim(),
            port = port.toIntOrNull() ?: 0,
            username = username.trim(),
            // SOCKS4 has no password concept; never persist one for it (the form says so).
            password = if (protocol == Protocol.SOCKS_PROXY && socksVersion == "4") "" else password,
            comment = comment.trim(),
            extras = extras
        )
    }

    fun save() {
        val config = buildConfig()
        val nameError = if (config.name.isBlank()) listOf("Name must not be empty") else emptyList()
        val portError = if (!portValid) listOf("Port must be between 1 and 65535") else emptyList()
        if (nameError.isNotEmpty() || portError.isNotEmpty()) {
            errors = nameError + portError
            return
        }
        saving = true
        scope.launch {
            val engine = EngineFactory.create(config.protocol) { true }
            val validation = engine.validateConfiguration(config)
            val all = validation.errors.distinct()
            if (all.isNotEmpty()) {
                errors = all
                saving = false
                return@launch
            }
            withContext(Dispatchers.IO) { graph.configRepository.save(config) }
            if (setActive) graph.preferences.setActiveConfigId(config.id)
            saving = false
            onSaved()
        }
    }

    val bundled = protocol.engineBundled

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Text("Custom configuration", fontWeight = FontWeight.ExtraBold) },
            navigationIcon = { androidx.compose.material3.IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 34.dp)
        ) {
            // ------------------------------------------------ protocol picker
            RivoSectionLabel("Protocol")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White)
                    .border(1.dp, RivoColors.Border, RoundedCornerShape(16.dp))
                    .clickable { protocolMenu = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            protocol.label + if (bundled) "  ·  BUILT-IN ENGINE" else "  ·  ENGINE NOT BUNDLED",
                            fontWeight = FontWeight.ExtraBold,
                            color = if (bundled) RivoColors.Success else RivoColors.Warning
                        )
                        Text(protocol.engineNote, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Filled.ExpandMore, contentDescription = "Choose protocol")
                }
                DropdownMenu(expanded = protocolMenu, onDismissRequest = { protocolMenu = false }) {
                    Protocol.entries.forEach { candidate ->
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(candidate.label, modifier = Modifier.weight(1f))
                                    Text(
                                        if (candidate.engineBundled) "built-in" else "not bundled",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (candidate.engineBundled) RivoColors.Success else RivoColors.Warning
                                    )
                                }
                            },
                            leadingIcon = { if (candidate == protocol) Icon(Icons.Filled.Check, contentDescription = null, tint = RivoColors.PrimaryPurple) },
                            onClick = {
                                protocol = candidate
                                port = defaultPort(candidate, port)
                                protocolMenu = false
                                errors = emptyList()
                            }
                        )
                    }
                }
            }
            if (!bundled) {
                Spacer(Modifier.height(10.dp))
                GlassCard(Modifier.fillMaxWidth(), radius = 14.dp) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = RivoColors.Warning, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(
                            "This protocol is fully manageable (create, export, import, share) but its tunnel engine is not included in this build — connecting will fail with an explicit message, never a fake success. See docs/ENGINES.md.",
                            style = MaterialTheme.typography.labelSmall,
                            color = RivoColors.PrimaryText
                        )
                    }
                }
            }

            // ------------------------------------------------ common
            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("Basics")
            LabeledField("Name", name, { name = it }, "e.g. Istanbul relay", required = true)
            LabeledField("Host / address", host, { host = it }, "server.example.com or 203.0.113.10", required = true)
            LabeledField("Port", port, { port = it }, "1–65535", keyboardType = KeyboardType.Number, required = true)

            // ------------------------------------------------ credentials
            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("Credentials")
            when (protocol) {
                Protocol.SSH, Protocol.SSH_SSL, Protocol.SSH_WS -> {
                    LabeledField("Username", username, { username = it }, "SSH user", required = true)
                    LabeledField("Password", password, { password = it }, "Not required when using a private key", isSecret = true)
                    LabeledField("Private key (PEM, optional)", privateKey, { privateKey = it }, "-----BEGIN OPENSSH PRIVATE KEY-----", minLines = 4)
                    LabeledField("Host key fingerprint (optional)", hostKeyFingerprint, { hostKeyFingerprint = it }, "SHA-256 hex — pins the server key (recommended)")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabeledField("Keep-alive (s)", keepAlive, { keepAlive = it }, "30", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                        LabeledField("Timeout (s)", timeout, { timeout = it }, "10", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    }
                    if (protocol == Protocol.SSH_SSL) {
                        LabeledField("SNI (optional)", sni, { sni = it }, "sni.example.com — defaults to the host")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Switch(checked = allowInsecure, onCheckedChange = { allowInsecure = it })
                            Spacer(Modifier.size(10.dp))
                            Text("Ignore TLS certificate errors (insecure)", style = MaterialTheme.typography.bodySmall, color = RivoColors.Error)
                        }
                    }
                    if (protocol == Protocol.SSH_WS) {
                        LabeledField("WebSocket path", wsPath, { wsPath = it }, "/ws", required = true)
                        LabeledField("Host header (optional)", wsHost, { wsHost = it }, "cdn.example.com")
                        LabeledField("TLS on the outer socket (wss)", wsTls, { wsTls = it }, "true | false")
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.Switch(checked = allowInsecure, onCheckedChange = { allowInsecure = it })
                            Spacer(Modifier.size(10.dp))
                            Text("Ignore outer TLS errors (insecure)", style = MaterialTheme.typography.bodySmall, color = RivoColors.Error)
                        }
                    }
                }
                Protocol.HTTP_PROXY, Protocol.SOCKS_PROXY -> {
                    LabeledField("Username (optional)", username, { username = it }, if (protocol == Protocol.HTTP_PROXY) "HTTP Basic auth — only sent to your proxy" else "SOCKS5 username (RFC 1929)")
                    LabeledField("Password (optional)", password, { password = it }, "", isSecret = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabeledField("Timeout (s)", timeout, { timeout = it }, "10", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    RivoSectionLabel("Upstream SOCKS5 chain (optional)")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabeledField("Upstream host", upstreamHost, { upstreamHost = it }, "", modifier = Modifier.weight(2f))
                        LabeledField("Port", upstreamPort, { upstreamPort = it }, "1080", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabeledField("Upstream user", upstreamUsername, { upstreamUsername = it }, "", modifier = Modifier.weight(1f))
                        LabeledField("Upstream password", upstreamPassword, { upstreamPassword = it }, "", isSecret = true, modifier = Modifier.weight(1f))
                    }
                }
                Protocol.VMESS, Protocol.VLESS -> {
                    LabeledField("UUID", uuid, { uuid = it }, "00000000-0000-0000-0000-000000000000", required = true)
                    if (protocol == Protocol.VLESS) LabeledField("Flow (optional)", flow, { flow = it }, "e.g. xtls-rprx-vision")
                    LabeledField("Network", network, { network = it }, "tcp | ws | grpc | httpupgrade | kcp")
                    LabeledField("WebSocket path", wsPath, { wsPath = it }, "/path (ws only)")
                    LabeledField("WebSocket / Host header", wsHost, { wsHost = it }, "cdn.example.com")
                    LabeledField("gRPC service name", serviceName, { serviceName = it }, "my-service (grpc only)")
                    LabeledField("SNI", sni, { sni = it }, "sni.example.com")
                    LabeledField("Security", security, { security = it }, "none | tls | reality")
                    LabeledField("Fingerprint", fingerprint, { fingerprint = it }, "chrome | firefox | randomized")
                    LabeledField("Reality public key", publicKey, { publicKey = it }, "base64 (reality only)")
                    LabeledField("Reality short ID", shortId, { shortId = it }, "hex (reality only)")
                }
                Protocol.TROJAN -> {
                    LabeledField("Password", password, { password = it }, "", isSecret = true, required = true)
                    LabeledField("Network", network, { network = it }, "tcp | ws | grpc")
                    LabeledField("SNI", sni, { sni = it }, "sni.example.com")
                    LabeledField("Security", security, { security = it }, "tls | reality")
                    LabeledField("WebSocket path", wsPath, { wsPath = it }, "/path (ws only)")
                    LabeledField("Fingerprint", fingerprint, { fingerprint = it }, "chrome")
                }
                Protocol.SHADOWSOCKS -> {
                    LabeledField("Password", password, { password = it }, "", isSecret = true, required = true)
                    LabeledField("Method", method, { method = it }, "aes-256-gcm | chacha20-ietf-poly1305 | …", required = true)
                    LabeledField("Network", network, { network = it }, "tcp | ws")
                    LabeledField("SNI", sni, { sni = it }, "")
                }
                Protocol.SHADOWSOCKS_2022 -> {
                    LabeledField("Password / PSK (base64)", password, { password = it }, "16-byte (aes-128-gcm) or 32-byte keys", isSecret = true, required = true)
                    LabeledField("Method", method, { method = it }, "2022-blake3-aes-128-gcm | 2022-blake3-aes-256-gcm | 2022-blake3-chacha20-poly1305", required = true)
                    LabeledField("Network", network, { network = it }, "tcp | ws")
                    LabeledField("SNI", sni, { sni = it }, "")
                }
                Protocol.SHADOWSOCKSR -> {
                    LabeledField("Password", password, { password = it }, "", isSecret = true, required = true)
                    LabeledField("Method", method, { method = it }, "aes-256-cfb | chacha20-ietf | …", required = true)
                    LabeledField("Protocol", ssProtocol, { ssProtocol = it }, "auth_aes128_md5 | auth_aes128_sha1 | auth_chain_a | …", required = true)
                    LabeledField("Obfuscation", ssObfs, { ssObfs = it }, "plain | http_simple | tls1.2_ticket_auth | …", required = true)
                }
                Protocol.HYSTERIA2 -> {
                    LabeledField("Authentication password", password, { password = it }, "", isSecret = true, required = true)
                    LabeledField("SNI", sni, { sni = it }, "sni.example.com")
                    LabeledField("Obfuscation password (optional)", obfsPassword, { obfsPassword = it }, "", isSecret = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LabeledField("Up (Mbps)", upMbps, { upMbps = it }, "100", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                        LabeledField("Down (Mbps)", downMbps, { downMbps = it }, "100", keyboardType = KeyboardType.Number, modifier = Modifier.weight(1f))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Switch(checked = allowInsecure, onCheckedChange = { allowInsecure = it })
                        Spacer(Modifier.size(10.dp))
                        Text("Ignore TLS errors (insecure)", style = MaterialTheme.typography.bodySmall, color = RivoColors.Error)
                    }
                }
                Protocol.RAW_XRAY -> {
                    LabeledField("Xray JSON", rawJson, { rawJson = it }, "outbounds JSON", minLines = 12)
                }

                Protocol.WIREGUARD -> {
                    LabeledField("Private key", privateKey, { privateKey = it }, "base64, 44 chars", isSecret = true, required = true)
                    LabeledField("Peer (server) public key", peerPublicKey, { peerPublicKey = it }, "base64, 44 chars", required = true)
                    LabeledField("Tunnel addresses", wgAddresses, { wgAddresses = it }, "10.7.0.2/32 (required by xray-core)")
                    LabeledField("Allowed IPs", allowedIps, { allowedIps = it }, "0.0.0.0/0, ::/0")
                    LabeledField("MTU", wgMtu, { wgMtu = it }, "1380", keyboardType = KeyboardType.Number)
                    LabeledField("DNS (optional)", wgDns, { wgDns = it }, "1.1.1.1")
                    LabeledField("Persistent keep-alive (s)", wgKeepAlive, { wgKeepAlive = it }, "25", keyboardType = KeyboardType.Number)
                }
                Protocol.SLOWDNS, Protocol.DNSTT -> {
                    if (protocol == Protocol.DNSTT) {
                        // DNSTT tunnels an SSH session: credentials are mandatory engine
                        // inputs (the dedicated DNSTT + SSH form requires them too). This
                        // branch previously never asked, so configs saved from here
                        // could never pass engine validation.
                        LabeledField("SSH username", username, { username = it }, "SSH user at the tunnel endpoint", required = true)
                        LabeledField("SSH password", password, { password = it }, "SSH password", isSecret = true)
                    }
                    LabeledField("Nameserver (tunnel NS domain)", nameserver, { nameserver = it }, "ns.example.com", required = true)
                    LabeledField(
                        if (protocol == Protocol.DNSTT) "Tunnel public key" else "Public key (optional)",
                        tunnelKey, { tunnelKey = it },
                        if (protocol == Protocol.DNSTT) "64 hex digits (dnstt-server public key)" else "Public key"
                    )
                }
                Protocol.SSL_TLS -> LabeledField("SNI", sni, { sni = it }, "sni.example.com")
                Protocol.OPENVPN -> Text("OpenVPN configurations are imported from .ovpn files or .rivo archives; this build does not edit profiles inline.", style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText)
            }

            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("Notes & activation")
            LabeledField("Comment (optional)", comment, { comment = it }, "Shown in lists and exports")
            Row(
                modifier = Modifier.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.Switch(checked = setActive, onCheckedChange = { setActive = it })
                Spacer(Modifier.size(10.dp))
                Text("Set as active configuration after saving", style = MaterialTheme.typography.bodyMedium)
            }

            if (errors.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                GlassCard(Modifier.fillMaxWidth(), radius = 14.dp) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Cannot save — fix the following:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RivoColors.Error)
                        errors.forEach { Text("•  $it", style = MaterialTheme.typography.bodySmall, color = RivoColors.Error) }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { save() },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RivoColors.PrimaryPurple),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(if (saving) "Validating…" else "Save configuration", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun defaultPort(protocol: Protocol, current: String): String = when (protocol) {
    Protocol.SSH -> "22"
    Protocol.HTTP_PROXY -> "8080"
    Protocol.SOCKS_PROXY -> "1080"
    Protocol.WIREGUARD -> "51820"
    Protocol.TROJAN -> "443"
    Protocol.VMESS, Protocol.VLESS -> "443"
    Protocol.SHADOWSOCKS, Protocol.SHADOWSOCKS_2022 -> "8388"
    Protocol.SSH_SSL, Protocol.SSH_WS -> "443"
    Protocol.HYSTERIA2 -> "443"
    Protocol.RAW_XRAY -> "443"
    Protocol.SLOWDNS, Protocol.DNSTT -> "53"
    Protocol.OPENVPN -> "1194"
    else -> if (current.toIntOrNull() != null) current else "443"
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    isSecret: Boolean = false,
    required: Boolean = false,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label + if (required) " *" else "") },
        placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder) }) else null,
        singleLine = minLines <= 1,
        minLines = minLines,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        visualTransformation = if (isSecret) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = RivoColors.PrimaryPurple,
            cursorColor = RivoColors.PrimaryPurple
        )
    )
}
