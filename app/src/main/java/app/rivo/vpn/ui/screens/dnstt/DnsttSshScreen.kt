package app.rivo.vpn.ui.screens.dnstt

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.engine.EngineFactory
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.theme.RivoSectionLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * DNSTT + SSH configuration screen.
 *
 * Exactly six primary fields, per product spec: Remarks, DNS Address (default
 * 8.8.8.8), Nameserver, Public Key, Username, Password. Top-left Cancel,
 * top-right Save. A help icon sits next to DNS Address. Password has a
 * visibility toggle. Everything beyond the six fields lives under
 * "Advanced Settings".
 *
 * Saving runs the real engine validation (EngineFactory → DnsSshEngine):
 * invalid configurations are refused, never silently stored.
 *
 * Runtime path (real, not simulated): the engine starts the source-built dnstt
 * client → local TCP endpoint on 127.0.0.1 → JSch SSH through the tunnel →
 * per-flow direct-tcpip channels → the VPN service relays them into the TUN.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DnsttSshScreen(
    onCancel: () -> Unit,
    onSaved: () -> Unit
) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()

    // ---- the six fields
    var remarks by remember { mutableStateOf("DNSTT + SSH") }
    var dnsAddress by remember { mutableStateOf("8.8.8.8") }
    var nameserver by remember { mutableStateOf("") }
    var publicKey by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var dnsHelpVisible by remember { mutableStateOf(false) }

    // ---- advanced settings
    var advancedOpen by remember { mutableStateOf(false) }
    var sshPort by remember { mutableStateOf("22") }
    var dnsTransport by remember { mutableStateOf("udp") }
    var dohUrl by remember { mutableStateOf("https://dns.google/dns-query") }
    var hostKeyFingerprint by remember { mutableStateOf("") }
    var keepAlive by remember { mutableStateOf("30") }
    var timeout by remember { mutableStateOf("15") }
    var privateKey by remember { mutableStateOf("") }

    var errors by remember { mutableStateOf<List<String>>(emptyList()) }
    var saving by remember { mutableStateOf(false) }

    fun buildConfig(): VpnConfig {
        val extras = mutableMapOf(
            "nameserver" to nameserver.trim(),
            "publicKey" to publicKey.trim(),
            "sshPort" to sshPort.trim(),
            "dnsTransport" to dnsTransport,
            "keepAlive" to keepAlive.trim(),
            "timeout" to timeout.trim()
        )
        if (dnsTransport == "doh") extras["dohUrl"] = dohUrl.trim()
        hostKeyFingerprint.trim().takeIf { it.isNotBlank() }?.let { extras["hostKeyFingerprint"] = it }
        privateKey.trim().takeIf { it.isNotBlank() }?.let { extras["privateKey"] = it }
        return VpnConfig(
            name = remarks.trim(),
            protocol = Protocol.DNSTT,
            host = dnsAddress.trim(),
            port = 53,
            username = username.trim(),
            password = password,
            extras = extras
        )
    }

    fun save() {
        val config = buildConfig()
        saving = true
        scope.launch {
            val engine = EngineFactory.create(config.protocol) { true }
            val validation = engine.validateConfiguration(config)
            if (!validation.valid) {
                errors = validation.errors
                saving = false
                return@launch
            }
            withContext(Dispatchers.IO) { graph.configRepository.save(config) }
            app.rivo.vpn.data.repository.AppLog.info("DNSTT+SSH", "Saved configuration \"${config.name}\"")
            saving = false
            onSaved()
        }
    }

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Text("DNSTT + SSH", fontWeight = FontWeight.ExtraBold) },
            navigationIcon = {
                TextButton(onClick = onCancel) { Text("Cancel", color = RivoColors.SecondaryText, fontWeight = FontWeight.SemiBold) }
            },
            actions = {
                TextButton(onClick = { save() }, enabled = !saving) {
                    Text(if (saving) "Saving…" else "Save", color = RivoColors.PrimaryPurple, fontWeight = FontWeight.ExtraBold)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 32.dp)
        ) {
            Spacer(Modifier.height(6.dp))
            RivoSectionLabel("DNS tunnel fields")

            Field(
                label = "Remarks",
                value = remarks,
                onValueChange = { remarks = it; errors = emptyList() },
                placeholder = "e.g. My DNS tunnel",
                required = true
            )

            Field(
                label = "DNS Address",
                value = dnsAddress,
                onValueChange = { dnsAddress = it; errors = emptyList() },
                placeholder = "8.8.8.8",
                required = true,
                keyboardType = KeyboardType.Number,
                trailing = {
                    IconButton(onClick = { dnsHelpVisible = true }) {
                        Icon(Icons.Filled.HelpOutline, contentDescription = "What is DNS Address?", tint = RivoColors.PrimaryPurple)
                    }
                }
            )

            Field(
                label = "Nameserver",
                value = nameserver,
                onValueChange = { nameserver = it; errors = emptyList() },
                placeholder = "ns.example.com — the NS record of your tunnel",
                required = true
            )

            Field(
                label = "Public Key",
                value = publicKey,
                onValueChange = { publicKey = it.filter { ch -> ch.isLetterOrDigit() }; errors = emptyList() },
                placeholder = "64 hex digits (dnstt-server -gen-key)",
                required = true,
                monospace = true
            )

            Field(
                label = "Username",
                value = username,
                onValueChange = { username = it; errors = emptyList() },
                placeholder = "SSH username",
                required = true
            )

            Field(
                label = "Password",
                value = password,
                onValueChange = { password = it; errors = emptyList() },
                placeholder = "SSH password",
                required = true,
                isSecret = true,
                trailing = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (passwordVisible) "Hide password" else "Show password",
                            tint = RivoColors.SecondaryText
                        )
                    }
                },
                forcePlain = passwordVisible
            )

            // ------------------------------------------------ advanced
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, RivoColors.Border, RoundedCornerShape(14.dp))
                    .background(RivoColors.SoftPurple.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Advanced Settings", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryText, modifier = Modifier.weight(1f))
                Switch(checked = advancedOpen, onCheckedChange = { advancedOpen = it })
            }

            if (advancedOpen) {
                Spacer(Modifier.height(10.dp))
                Field(
                    label = "SSH Port",
                    value = sshPort,
                    onValueChange = { sshPort = it.filter { ch -> ch.isDigit() }; errors = emptyList() },
                    placeholder = "22",
                    keyboardType = KeyboardType.Number
                )
                RivoSectionLabel("DNS transport")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("udp" to "UDP :53", "dot" to "DoT :853", "doh" to "DoH (HTTPS)").forEach { (value, label) ->
                        FilterChip(
                            selected = dnsTransport == value,
                            onClick = { dnsTransport = value },
                            label = { Text(label) }
                        )
                    }
                }
                if (dnsTransport == "doh") {
                    Field(
                        label = "DoH URL",
                        value = dohUrl,
                        onValueChange = { dohUrl = it; errors = emptyList() },
                        placeholder = "https://resolver.example/dns-query"
                    )
                }
                Field(
                    label = "Host key fingerprint (optional)",
                    value = hostKeyFingerprint,
                    onValueChange = { hostKeyFingerprint = it; errors = emptyList() },
                    placeholder = "SHA-256 hex — pins the SSH server key"
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Field(
                        label = "Keep-alive (s)",
                        value = keepAlive,
                        onValueChange = { keepAlive = it.filter { ch -> ch.isDigit() }; errors = emptyList() },
                        placeholder = "30",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                    Field(
                        label = "Timeout (s)",
                        value = timeout,
                        onValueChange = { timeout = it.filter { ch -> ch.isDigit() }; errors = emptyList() },
                        placeholder = "15",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f)
                    )
                }
                Field(
                    label = "Private key (optional, PEM)",
                    value = privateKey,
                    onValueChange = { privateKey = it; errors = emptyList() },
                    placeholder = "-----BEGIN OPENSSH PRIVATE KEY-----",
                    minLines = 3
                )
            }

            if (errors.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                GlassCard(Modifier.fillMaxWidth(), radius = 14.dp) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Cannot save — fix the following:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RivoColors.Error)
                        errors.forEach { Text("•  $it", style = MaterialTheme.typography.bodySmall, color = RivoColors.Error) }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.fillMaxWidth(), radius = 14.dp) {
                Text(
                    "How it works: the bundled, source-built dnstt client carries SSH inside DNS queries to your recursive resolver. " +
                        "Your traffic never leaves the tunnel except as DNS. If the tunnel cannot be established, connecting fails with an explicit error — nothing is simulated.",
                    style = MaterialTheme.typography.labelSmall,
                    color = RivoColors.SecondaryText,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }

    if (dnsHelpVisible) {
        AlertDialog(
            onDismissRequest = { dnsHelpVisible = false },
            confirmButton = { TextButton(onClick = { dnsHelpVisible = false }) { Text("Got it") } },
            title = { Text("DNS Address") },
            text = {
                Column {
                    Text("The recursive DNS resolver this device will query — not your tunnel.", fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text("Default: 8.8.8.8 (Google Public DNS). Any resolver that answers from your network works; a fast nearby resolver reduces latency. Append :port to change the port (default 53 for UDP).")
                    Spacer(Modifier.height(8.dp))
                    Text("If your carrier blocks or poisons UDP/53, switch DNS transport to DoT (853) or DoH under Advanced Settings.")
                    Spacer(Modifier.height(8.dp))
                    Text("Nameserver is your tunnel's NS domain (e.g. t.example.com) — the domain you delegated to the dnstt server. Public Key is the server's 32-byte public key as 64 hex digits.", style = MaterialTheme.typography.bodySmall)
                }
            }
        )
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    isSecret: Boolean = false,
    forcePlain: Boolean = false,
    monospace: Boolean = false,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    trailing: (@Composable () -> Unit)? = null
) {
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label + if (required) " *" else "") },
        placeholder = { Text(placeholder) },
        singleLine = minLines <= 1,
        minLines = minLines,
        modifier = modifier.fillMaxWidth(),
        trailingIcon = trailing,
        shape = RoundedCornerShape(14.dp),
        visualTransformation = if (isSecret && !forcePlain) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = if (monospace) {
            MaterialTheme.typography.bodyMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp))
        } else {
            MaterialTheme.typography.bodyMedium
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = RivoColors.PrimaryPurple,
            cursorColor = RivoColors.PrimaryPurple
        )
    )
}
