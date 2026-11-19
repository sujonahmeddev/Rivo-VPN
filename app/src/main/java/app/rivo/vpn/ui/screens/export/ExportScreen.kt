package app.rivo.vpn.ui.screens.export

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import app.rivo.vpn.core.security.DeviceTokenCodec
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.components.ProtocolBadge
import app.rivo.vpn.ui.components.RivoSectionLabel
import app.rivo.vpn.ui.imports.ImportProcessor
import app.rivo.vpn.ui.theme.RivoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    target: String,
    onBack: () -> Unit,
    onExported: (String) -> Unit
) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()

    val settings by graph.preferences.settings.collectAsState(initial = app.rivo.vpn.data.prefs.RivoSettings())

    var configs by remember { mutableStateOf<List<VpnConfig>>(emptyList()) }
    var resolvedLabel by remember { mutableStateOf("All configurations") }
    var loadingTarget by remember { mutableStateOf(true) }

    var title by remember { mutableStateOf("RIVO backup") }
    var passwordEnabled by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var expiryDays by remember { mutableStateOf(0) }
    var recipientInput by remember { mutableStateOf("") }
    var recipientError by remember { mutableStateOf<String?>(null) }
    var recipients by remember { mutableStateOf<List<String>>(emptyList()) }
    var exporting by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    // Resolve target once on entry.
    androidx.compose.runtime.LaunchedEffect(target) {
        val all = withContext(Dispatchers.IO) { graph.configRepository.getAll() }
        when {
            target == "all" -> { configs = all; resolvedLabel = "All configurations (${all.size})" }
            target.startsWith("ids:") -> {
                val ids = target.removePrefix("ids:").split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                configs = all.filter { it.id in ids }
                resolvedLabel = if (configs.size == 1) "Selected configuration" else "Selected configurations (${configs.size})"
            }
            target.startsWith("collection:") -> {
                val collectionId = target.removePrefix("collection:")
                val name = graph.collectionRepository.observeAll().first().find { it.id == collectionId }?.name
                configs = all.filter { it.collectionId == collectionId }
                resolvedLabel = "Collection “${name ?: "…"}” (${configs.size})"
            }
            else -> { configs = all; resolvedLabel = "All configurations (${all.size})" }
        }
        title = when {
            configs.size == 1 -> configs.first().name
            target.startsWith("collection:") -> "collection backup"
            else -> "RIVO backup"
        }
        passwordEnabled = settings.exportPasswordProtection
        expiryDays = settings.exportExpiryDays
        loadingTarget = false
    }

    val saveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            exporting = true
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        val bytes = ImportProcessor.buildExport(
                            title = title.trim().ifEmpty { "RIVO export" },
                            configurations = configs,
                            recipients = recipients,
                            password = if (passwordEnabled) password else null,
                            expiryDays = expiryDays.takeIf { it > 0 }
                        )
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "export.rivo"
                        fileName to bytes.size
                    }
                }
                exporting = false
                result.onSuccess { (fileName, size) ->
                    status = "Saved ${fileName} (${size / 1024 + 1} KB)"
                    onExported(fileName)
                }.onFailure { error ->
                    status = "Export failed: ${error.message ?: "unknown error"}"
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Text("Export .rivo", fontWeight = FontWeight.ExtraBold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 30.dp)
        ) {
            if (loadingTarget) {
                Row(Modifier.padding(top = 30.dp)) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.size(12.dp))
                    Text("Resolving selection…", color = RivoColors.SecondaryText)
                }
                return@Column
            }

            Text("Everything is encrypted on-device (AES-256-GCM). Passwords never leave the device in plain text.", style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText)

            Spacer(Modifier.height(14.dp))
            RivoSectionLabel("Included configurations")
            GlassCard(Modifier.fillMaxWidth().padding(top = 6.dp), radius = 16.dp) {
                Column(Modifier.padding(12.dp)) {
                    Text(resolvedLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryPurpleDark)
                    configs.take(8).forEach { config ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("•  ${config.name}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            ProtocolBadge(config.protocol)
                        }
                    }
                    if (configs.size > 8) Text("…and ${configs.size - 8} more", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                }
            }

            if (configs.isEmpty()) {
                Spacer(Modifier.height(18.dp))
                Text("Nothing to export — the selection resolved to zero configurations.", color = RivoColors.Error, style = MaterialTheme.typography.bodyMedium)
                return@Column
            }

            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("File title")
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                shape = RoundedCornerShape(14.dp)
            )

            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("Protection")
            GlassCard(Modifier.fillMaxWidth().padding(top = 6.dp), radius = 16.dp) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = RivoColors.PrimaryPurple)
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Password protect", fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
                            Text("Recipient devices with the password can open the file", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                        }
                        Switch(checked = passwordEnabled, onCheckedChange = { passwordEnabled = it; passwordError = null })
                    }
                    if (passwordEnabled) {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; passwordError = null },
                            label = { Text("Password (min 6 characters)") },
                            isError = passwordError != null,
                            supportingText = passwordError?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 12.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("Recipients (optional)")
            GlassCard(Modifier.fillMaxWidth().padding(top = 6.dp), radius = 16.dp) {
                Column(Modifier.padding(14.dp)) {
                    Text("Restrict this file to specific devices. Paste a recipient's access token (RIVO1-…). No recipient selected = anyone with the file can open it.", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = recipientInput,
                            onValueChange = { recipientInput = it.uppercase(); recipientError = null },
                            label = { Text("RIVO1-XXXX-…") },
                            isError = recipientError != null,
                            supportingText = recipientError?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                val normalized = DeviceTokenCodec.normalize(recipientInput)
                                if (normalized == null) {
                                    recipientError = "Not a valid RIVO token (expected RIVO1-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX-XXXX)"
                                } else if (recipients.contains(normalized)) {
                                    recipientError = "Recipient already added"
                                } else {
                                    recipients = recipients + normalized
                                    recipientInput = ""
                                }
                            },
                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(RivoColors.PrimaryPurple)
                        ) { Icon(Icons.Filled.Add, contentDescription = "Add recipient", tint = Color.White) }
                    }
                    recipients.forEach { token ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = RivoColors.SecondaryText, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.size(8.dp))
                            Text(token.take(14) + "…" + token.takeLast(4), style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText, modifier = Modifier.weight(1f))
                            IconButton(onClick = { recipients = recipients - token }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = RivoColors.Error, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("Expiry")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                listOf(0 to "Never", 7 to "7 days", 30 to "30 days", 90 to "90 days", 365 to "1 year").forEach { (days, label) ->
                    androidx.compose.material3.FilterChip(
                        selected = expiryDays == days,
                        onClick = { expiryDays = days },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    if (passwordEnabled && password.length < 6) {
                        passwordError = "Password must be at least 6 characters"
                        return@Button
                    }
                    val suggested = (title.trim().ifEmpty { "rivo-export" }).replace(Regex("[^A-Za-z0-9._-]+"), "-").lowercase() + ".rivo"
                    saveLauncher.launch(suggested)
                },
                enabled = !exporting,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RivoColors.PrimaryPurple),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (exporting) {
                    CircularProgressIndicator(modifier = Modifier.size(19.dp), strokeWidth = 2.dp, color = Color.White)
                    Spacer(Modifier.size(10.dp))
                    Text("Encrypting…")
                } else {
                    Icon(Icons.Filled.FileDownload, contentDescription = null)
                    Spacer(Modifier.size(10.dp))
                    Text("Export .rivo", fontWeight = FontWeight.Bold)
                }
            }
            status?.let { message ->
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = RivoColors.Success, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(8.dp))
                    Text(message, style = MaterialTheme.typography.bodySmall, color = RivoColors.Success)
                }
            }
            if (recipients.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = RivoColors.Warning, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Only the selected devices will be able to decrypt this file. Keep a copy if you need it too — add your own token as a recipient as well.", style = MaterialTheme.typography.labelSmall, color = RivoColors.Warning)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
