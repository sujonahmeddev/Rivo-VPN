package app.rivo.vpn.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.RestorePage
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.screens.about.appVersionName
import app.rivo.vpn.ui.theme.RivoSectionLabel
import kotlinx.coroutines.launch

private enum class SettingsDialog { NONE, DNS, MTU, TIMEOUT, LANGUAGE, EXPORT_EXPIRY, CLEAR_HISTORY, CLEAR_LOGS }

@Composable
fun SettingsScreen(
    onOpenDeviceAccess: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenPerApp: () -> Unit,
    onOpenSplitTunneling: () -> Unit,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val preferences = graph.preferences
    val scope = rememberCoroutineScope()

    val settings by preferences.settings.collectAsState(initial = app.rivo.vpn.data.prefs.RivoSettings())
    var dialog by remember { mutableStateOf(SettingsDialog.NONE) }
    var ssidEditorOpen by remember { mutableStateOf(false) }
    var ssidDraft by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RivoColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 16.dp, bottom = 34.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryText)

        // ---------------------------------------------------------- General
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("General")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                NavRow(Icons.Filled.Language, "Language", "English (only language shipped in this build)") { dialog = SettingsDialog.LANGUAGE }
                RowDivider()
                ToggleRow(Icons.Filled.Animation, "Animations", "Ring sweep, pulse and graph motion", settings.animationsEnabled) {
                    scope.launch { preferences.setAnimationsEnabled(it) }
                }
                RowDivider()
                ToggleRow(Icons.Filled.Vibration, "Haptic feedback", "Subtle vibration on connect/disconnect actions", settings.hapticFeedback) {
                    scope.launch { preferences.setHapticFeedback(it) }
                }
            }
        }

        // ---------------------------------------------------------- Connection
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("Connection")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                ToggleRow(Icons.Filled.AutoMode, "Auto connect", "Reconnect to the last configuration on app launch and after boot", settings.autoConnect) {
                    scope.launch { preferences.setAutoConnect(it) }
                }
                RowDivider()
                ToggleRow(Icons.Filled.Tune, "Auto reconnect", "Rebuild the tunnel automatically when the default network changes (up to 3 attempts)", settings.autoReconnect) {
                    scope.launch { preferences.setAutoReconnect(it) }
                }
                RowDivider()
                NavRow(Icons.Filled.Dns, "DNS", "Resolver used by the tunnel: ${settings.dns}") { dialog = SettingsDialog.DNS }
                RowDivider()
                NavRow(Icons.Filled.Speed, "MTU", "Tunnel MTU: ${settings.mtu} bytes") { dialog = SettingsDialog.MTU }
                RowDivider()
                NavRow(Icons.Filled.Timer, "Connect timeout", "Engine handshake timeout: ${settings.connectTimeoutSeconds}s") { dialog = SettingsDialog.TIMEOUT }
                RowDivider()
                NavRow(
                    Icons.Filled.Apps,
                    "Per-app routing",
                    if (settings.perAppEnabled) {
                        val mode = if (settings.perAppMode == "include") "Only" else "Exclude"
                        "$mode selected · ${settings.perAppPackages.size} app(s) — applies on next connect"
                    } else {
                        "All traffic uses the tunnel — tap to choose apps to exclude or include"
                    },
                    onOpenPerApp
                )
                RowDivider()
                NavRow(
                    Icons.Filled.CallSplit,
                    "Smart Split Tunneling",
                    app.rivo.vpn.service.PerAppRouting.modeLabel(settings.perAppEnabled, settings.perAppMode, settings.perAppPackages.size) + " — same routing, visual overview",
                    onOpenSplitTunneling
                )
                RowDivider()
                ToggleRow(
                    Icons.Filled.Shield,
                    "Kill switch",
                    "If the tunnel dies unexpectedly, hold a blocking interface so traffic cannot leave unprotected. App-level protection — for OS lockdown also enable \"Block connections without VPN\" in Android's VPN settings for Rivo VPN.",
                    settings.killSwitchEnabled
                ) {
                    scope.launch { preferences.setKillSwitchEnabled(it) }
                }
            }
        }

        // ---------------------------------------------------------- Auto connect rules
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("Auto-connect rules")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                ToggleRow(Icons.Filled.Wifi, "On Wi-Fi", "Connect the saved configuration when a Wi-Fi network becomes the default (needs \"Auto connect\" on)", settings.autoConnectWifi) {
                    scope.launch { preferences.setAutoConnectWifi(it) }
                }
                RowDivider()
                ToggleRow(Icons.Filled.SignalCellularAlt, "On mobile data", "Connect the saved configuration when mobile data becomes the default (needs \"Auto connect\" on)", settings.autoConnectMobile) {
                    scope.launch { preferences.setAutoConnectMobile(it) }
                }
                RowDivider()
                NavRow(
                    Icons.Filled.Wifi,
                    "Selected Wi-Fi networks",
                    if (settings.autoConnectSsids.isEmpty()) "None — tap to add network names (SSIDs) that always trigger a connection"
                    else settings.autoConnectSsids.sorted().joinToString(", "),
                    { ssidDraft = settings.autoConnectSsids.sorted().joinToString(", "); ssidEditorOpen = true }
                )
            }
        }
        Text(
            "Rules run while the app process is alive and after boot. Android can always stop background apps — no VPN app can guarantee a reaction while force-stopped.",
            style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText,
            modifier = Modifier.padding(top = 6.dp)
        )

        // ---------------------------------------------------------- Config Management
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("Config Management")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                NavRow(Icons.Filled.RssFeed, "Subscriptions", "Auto-updating share-link feeds (v2rayNG-compatible)", onOpenSubscriptions)
                RowDivider()
                InfoRow(Icons.Filled.FolderSpecial, "Import duplicates", "Identical configurations (same protocol, host, port, user and SNI/path) are skipped automatically on import.")
                RowDivider()
                ToggleRow(Icons.Filled.FolderSpecial, "Password-protect exports", "New .rivo exports require a password by default", settings.exportPasswordProtection) {
                    scope.launch { preferences.setExportPasswordProtection(it) }
                }
                RowDivider()
                NavRow(Icons.Filled.FolderSpecial, "Default export expiry", if (settings.exportExpiryDays == 0) "No default expiry" else "Exports expire after ${settings.exportExpiryDays} days") { dialog = SettingsDialog.EXPORT_EXPIRY }
            }
        }

        // ---------------------------------------------------------- Backup & Restore
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("Backup & Restore")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                NavRow(Icons.Filled.Archive, "Export configuration backup (.rivo)", "Encrypt all configurations into a portable, optionally password-protected archive", onBackup)
                RowDivider()
                NavRow(Icons.Filled.RestorePage, "Restore from backup (.rivo)", "Import an exported .rivo archive — recipient-restricted files enforce this device's access token", onRestore)
            }
        }

        // ---------------------------------------------------------- Access Token Manager
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("Access Token Manager")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            NavRow(Icons.Filled.Fingerprint, "Access token", "View, copy and understand this device's token — required for recipient-restricted .rivo files", onOpenDeviceAccess)
        }

        // ---------------------------------------------------------- Security
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("Security")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                InfoRow(Icons.Filled.Shield, "Encrypted storage", "Passwords, private keys and tokens are stored on-device encrypted with AES-256-GCM (seed derived from this device). Nothing is uploaded.")
                RowDivider()
                InfoRow(Icons.Filled.Shield, "Transport verification", "SSH host keys can be pinned by SHA-256 fingerprint (recommended); TLS transports verify certificates by default — insecure mode is explicit opt-in per configuration.")
                RowDivider()
                InfoRow(Icons.Filled.Shield, "Token honesty note", "Device tokens gate which devices may open recipient-restricted exports. They are client-side controls, not server-enforced licensing — a determined attacker with the file could strip them.")
            }
        }

        // ---------------------------------------------------------- Notifications
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("Notifications")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                ToggleRow(Icons.Filled.NotificationsActive, "Connection notifications", "Show the persistent notification while the tunnel is up", settings.notifyConnection) {
                    scope.launch { preferences.setNotifyConnection(it) }
                }
                RowDivider()
                ToggleRow(Icons.Filled.Speed, "Traffic notifications", "Include live byte counts in the notification", settings.notifyTraffic) {
                    scope.launch { preferences.setNotifyTraffic(it) }
                }
                RowDivider()
                ToggleRow(Icons.Filled.Notifications, "Error notifications", "Alert when the tunnel drops or authentication fails", settings.notifyError) {
                    scope.launch { preferences.setNotifyError(it) }
                }
            }
        }

        // ---------------------------------------------------------- Privacy
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("Privacy")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                InfoRow(Icons.Filled.Devices, "Local data only", "Configurations, history and logs never leave this device. No analytics, no accounts, no tracking.")
                RowDivider()
                NavRow(Icons.Filled.DeleteSweep, "Clear connection history", "Delete the local history of past sessions") { dialog = SettingsDialog.CLEAR_HISTORY }
                RowDivider()
                NavRow(Icons.Filled.DeleteSweep, "Clear logs", "Delete stored connection and engine logs") { dialog = SettingsDialog.CLEAR_LOGS }
                RowDivider()
                NavRow(Icons.Filled.NotificationsNone, "Open log viewer", "Inspect or export the current logs", onOpenLogs)
            }
        }

        // ---------------------------------------------------------- Debug & Diagnostics
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("Debug & Diagnostics")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                NavRow(Icons.Filled.Description, "Debug logs", "Ring-buffer of connection and engine logs — copy for support", onOpenLogs)
                RowDivider()
                NavRow(Icons.Filled.BugReport, "Export diagnostic report", "Logs capture every engine and connection event; for live end-to-end probes use Tools → Connection Diagnostics", onOpenLogs)
            }
        }

        // ---------------------------------------------------------- About
        Spacer(Modifier.height(16.dp))
        RivoSectionLabel("About")
        GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
            Column {
                NavRow(Icons.Filled.Info, "About Rivo VPN", "Version ${appVersionName(context)} — Apache-2.0", onOpenAbout)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Rivo VPN • sujonahmeddev/Rivo-VPN\nNo analytics. No accounts. No cloud.",
            style = MaterialTheme.typography.labelSmall,
            color = RivoColors.SecondaryText,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }

    // ------------------------------------------------------------- dialogs
    if (ssidEditorOpen) {
        AlertDialog(
            onDismissRequest = { ssidEditorOpen = false },
            title = { Text("Selected Wi-Fi networks") },
            text = {
                Column {
                    Text(
                        "Comma-separated network names (SSIDs). Joining one of these networks triggers an auto-connect even when the generic Wi-Fi rule is off. Matching needs the SSID Android reports (Android 12+); on older versions only the generic rules apply.",
                        style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = ssidDraft,
                        onValueChange = { ssidDraft = it },
                        placeholder = { Text("HomeWiFi, OfficeNet") },
                        singleLine = false
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { preferences.setAutoConnectSsids(ssidDraft.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()) }
                    ssidEditorOpen = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { ssidEditorOpen = false }) { Text("Cancel") } }
        )
    }

    when (dialog) {
        SettingsDialog.DNS -> RadioDialog(
            title = "Tunnel DNS resolver",
            options = listOf("1.1.1.1" to "Cloudflare — fast, privacy-respecting",
                "1.0.0.1" to "Cloudflare (secondary)",
                "8.8.8.8" to "Google Public DNS",
                "9.9.9.9" to "Quad9 — blocks malicious domains"),
            current = settings.dns,
            onPick = { scope.launch { preferences.setDns(it) } },
            onCustom = { scope.launch { preferences.setDns(it) } },
            onDismiss = { dialog = SettingsDialog.NONE }
        )
        SettingsDialog.MTU -> RadioDialog(
            title = "Tunnel MTU",
            options = listOf("1500" to "Standard Ethernet", "1420" to "WireGuard-style headroom", "1280" to "Safe for cellular/PPPoE", "576" to "Maximum compatibility"),
            current = settings.mtu.toString(),
            isNumericInput = true,
            inputLabel = "Custom MTU (576–9000)",
            onPick = { scope.launch { preferences.setMtu(it.toInt()) } },
            onCustom = { value -> value.toIntOrNull()?.let { scope.launch { preferences.setMtu(it) } } },
            onDismiss = { dialog = SettingsDialog.NONE }
        )
        SettingsDialog.TIMEOUT -> RadioDialog(
            title = "Connect timeout",
            options = listOf("5" to "5 seconds", "10" to "10 seconds", "15" to "15 seconds", "30" to "30 seconds"),
            current = settings.connectTimeoutSeconds.toString(),
            isNumericInput = true,
            inputLabel = "Custom seconds (1–120)",
            onPick = { scope.launch { preferences.setConnectTimeoutSeconds(it.toInt()) } },
            onCustom = { value -> value.toIntOrNull()?.let { scope.launch { preferences.setConnectTimeoutSeconds(it) } } },
            onDismiss = { dialog = SettingsDialog.NONE }
        )
        SettingsDialog.LANGUAGE -> AlertDialog(
            onDismissRequest = { dialog = SettingsDialog.NONE },
            title = { Text("Language") },
            confirmButton = { TextButton(onClick = { dialog = SettingsDialog.NONE }) { Text("OK") } },
            text = { Text("This build ships English only. Additional languages can be added by translating res/values/strings.xml — see README.md.") }
        )
        SettingsDialog.EXPORT_EXPIRY -> RadioDialog(
            title = "Default export expiry",
            options = listOf("0" to "No expiry", "7" to "7 days", "30" to "30 days", "90" to "90 days", "365" to "1 year"),
            current = settings.exportExpiryDays.toString(),
            onPick = { scope.launch { preferences.setExportExpiryDays(it.toInt()) } },
            onCustom = { },
            onDismiss = { dialog = SettingsDialog.NONE }
        )
        SettingsDialog.CLEAR_HISTORY -> ConfirmDialog(
            title = "Clear connection history?",
            body = "Every recorded session (configuration, duration, bytes transferred) will be deleted from this device.",
            confirm = "Clear history"
        ) {
            scope.launch { graph.historyRepository.clear() }
            dialog = SettingsDialog.NONE
        }
        SettingsDialog.CLEAR_LOGS -> ConfirmDialog(
            title = "Clear logs?",
            body = "Stored connection and engine logs will be deleted from this device.",
            confirm = "Clear logs"
        ) {
            scope.launch { graph.logsRepository.clear() }
            dialog = SettingsDialog.NONE
        }
        SettingsDialog.NONE -> Unit
    }
}

@Composable
private fun RowContainer(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.padding(vertical = 4.dp), content = content)

@Composable
private fun RowDivider() {
    androidx.compose.material3.HorizontalDivider(color = RivoColors.Border.copy(alpha = 0.7f), thickness = 1.dp)
}

@Composable
private fun ToggleRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(21.dp))
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun NavRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(21.dp))
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
        }
        androidx.compose.material3.IconButton(onClick = onClick) {
            Icon(Icons.Filled.ChevronRight, contentDescription = "Open", tint = RivoColors.SecondaryText)
        }
    }
}

@Composable
private fun InfoRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = RivoColors.SecondaryText, modifier = Modifier.size(21.dp))
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
        }
    }
}

@Composable
private fun RadioDialog(
    title: String,
    options: List<Pair<String, String>>,
    current: String,
    onPick: (String) -> Unit,
    onCustom: (String) -> Unit,
    onDismiss: () -> Unit,
    isNumericInput: Boolean = false,
    inputLabel: String? = null
) {
    var customValue by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        text = {
            Column {
                options.forEach { (value, label) ->
                    val selected = value == current
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) RivoColors.SoftPurple else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        androidx.compose.material3.RadioButton(selected = selected, onClick = { onPick(value) })
                        Spacer(Modifier.size(6.dp))
                        Column {
                            Text(label, style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText)
                            if (value != label) Text(value, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                        }
                    }
                }
                if (inputLabel != null) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customValue,
                        onValueChange = { customValue = it; error = null },
                        label = { Text(inputLabel) },
                        isError = error != null,
                        supportingText = error?.let { { Text(it) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(onClick = {
                        val trimmed = customValue.trim()
                        if (isNumericInput) {
                            val n = trimmed.toIntOrNull()
                            if (n == null || n <= 0) error = "Enter a valid number"
                            else { onCustom(trimmed); customValue = "" }
                        } else {
                            if (trimmed.isEmpty()) error = "Enter a value" else { onCustom(trimmed); customValue = "" }
                        }
                    }) { Text("Apply custom", color = RivoColors.PrimaryPurple) }
                }
            }
        }
    )
}

@Composable
private fun ConfirmDialog(title: String, body: String, confirm: String, onConfirm: () -> Unit) {
    var visible by remember { mutableStateOf(true) }
    if (!visible) return
    AlertDialog(
        onDismissRequest = { visible = false },
        title = { Text(title) },
        confirmButton = {
            TextButton(onClick = { visible = false; onConfirm() }) {
                Text(confirm, color = RivoColors.Error, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = { visible = false }) { Text("Cancel") } },
        text = { Text(body) }
    )
}
