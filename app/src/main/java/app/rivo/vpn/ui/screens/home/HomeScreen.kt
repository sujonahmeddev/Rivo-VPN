package app.rivo.vpn.ui.screens.home

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.core.model.ConnectionStatus
import app.rivo.vpn.core.util.Formatters
import app.rivo.vpn.data.db.HistoryEntity
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.components.GlowingRingButton
import app.rivo.vpn.ui.components.ProtocolBadge
import app.rivo.vpn.ui.theme.RivoDivider
import app.rivo.vpn.ui.components.SpeedGraph
import app.rivo.vpn.ui.components.StatusDot
import app.rivo.vpn.ui.components.DetailRow
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.theme.RivoPrimaryGradient
import app.rivo.vpn.ui.theme.RivoSectionLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

@Composable
fun HomeScreen(
    onOpenConfigs: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val vm: HomeViewModel = viewModel(factory = HomeViewModelFactory(graph))

    val status by vm.status.collectAsState()
    val errorMessage by vm.errorMessage.collectAsState()
    val activeConfigName by vm.activeConfigName.collectAsState()
    val activeHost by vm.activeHost.collectAsState()
    val activeProtocol by vm.activeProtocol.collectAsState()
    val sessionStartedAt by vm.sessionStartedAt.collectAsState()
    val bytesDown by vm.bytesDownloaded.collectAsState()
    val bytesUp by vm.bytesUploaded.collectAsState()
    val speedDown by vm.speedDown.collectAsState()
    val speedUp by vm.speedUp.collectAsState()
    val pingMs by vm.pingMs.collectAsState()
    val publicIp by vm.publicIp.collectAsState()
    val selectedConfig by vm.selectedConfig.collectAsState()
    val recentHistory by vm.recentHistory.collectAsState()
    val settings by vm.settings.collectAsState()
    val graphSamples by vm.graphSamples.collectAsState()

    val clipboard = LocalClipboardManager.current
    // VPN permission launcher
    val vpnPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        vm.connect(context)
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { /* granted or not, service shows what it can */ }

    fun toggleConnection() {
        if (status == ConnectionStatus.CONNECTED || status == ConnectionStatus.CONNECTING || status == ConnectionStatus.RECONNECTING) {
            vm.disconnect(context)
            return
        }
        if (Build.VERSION.SDK_INT >= 33) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val prepare = android.net.VpnService.prepare(context)
        if (prepare != null) vpnPermissionLauncher.launch(prepare) else vm.connect(context)
    }

    // Session timer
    var elapsedSeconds by remember { mutableStateOf(0L) }
    LaunchedEffect(sessionStartedAt, status) {
        while (true) {
            elapsedSeconds = sessionStartedAt?.let { (System.currentTimeMillis() - it) / 1000 } ?: 0L
            delay(1000)
        }
    }

    val isConnected = status == ConnectionStatus.CONNECTED
    val statusColor = when (status) {
        ConnectionStatus.DISCONNECTED -> RivoColors.SecondaryText
        ConnectionStatus.CONNECTING -> RivoColors.PrimaryPurple
        ConnectionStatus.CONNECTED -> RivoColors.Success
        ConnectionStatus.RECONNECTING -> RivoColors.Warning
        ConnectionStatus.DISCONNECTING -> RivoColors.SecondaryText
        ConnectionStatus.FAILED -> RivoColors.Error
        ConnectionStatus.BLOCKED -> RivoColors.Error
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RivoColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp, bottom = 28.dp)
    ) {
        // ------------------------------------------------ top bar
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(RivoPrimaryGradient),
                contentAlignment = Alignment.Center
            ) {
                Text("R", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = Color.White)
            }
            Spacer(Modifier.size(10.dp))
            Column {
                Text("Rivo VPN", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryText, letterSpacing = 2.sp)
                Text("Private · Encrypted · Fast", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onOpenNotifications) {
                Box {
                    Icon(Icons.Filled.Notifications, contentDescription = "Notifications", tint = RivoColors.PrimaryText)
                    if (status == ConnectionStatus.FAILED) {
                        Box(Modifier.align(Alignment.TopEnd).size(9.dp).clip(CircleShape).background(RivoColors.Error))
                    }
                }
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Filled.Person, contentDescription = "Profile", tint = RivoColors.PrimaryText)
            }
        }

        // ------------------------------------------------ error banner
        if (status == ConnectionStatus.FAILED && errorMessage != null) {
            Spacer(Modifier.size(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFFFDE8EA))
                    .border(1.dp, RivoColors.Error.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                    .clickable { vm.clearError() }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = RivoColors.Error)
                Spacer(Modifier.size(10.dp))
                Text(errorMessage!!, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = RivoColors.Error)
                Icon(Icons.Filled.Close, contentDescription = "Dismiss", tint = RivoColors.Error, modifier = Modifier.size(18.dp))
            }
        }

        // ------------------------------------------------ status card
        Spacer(Modifier.size(16.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusDot(statusColor)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        when (status) {
                            ConnectionStatus.DISCONNECTED -> "Disconnected"
                            ConnectionStatus.CONNECTING -> "Establishing tunnel…"
                            ConnectionStatus.CONNECTED -> "Protected connection"
                            ConnectionStatus.RECONNECTING -> "Reconnecting…"
                            ConnectionStatus.DISCONNECTING -> "Disconnecting…"
                            ConnectionStatus.FAILED -> "Connection failed"
                            ConnectionStatus.BLOCKED -> "Kill switch — traffic blocked"
                        },
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText
                    )
                    Text(
                        when (status) {
                            ConnectionStatus.CONNECTED -> activeHost ?: selectedConfig?.endpointSummary() ?: "—"
                            ConnectionStatus.CONNECTING -> "Authenticating and negotiating keys"
                            ConnectionStatus.RECONNECTING -> "Network changed — rebuilding the tunnel"
                            ConnectionStatus.DISCONNECTING -> "Closing sessions and flushing state"
                            ConnectionStatus.FAILED -> "Tap the ring to try again"
                            ConnectionStatus.BLOCKED -> "Tunnel down — tap the ring to reconnect, or disconnect to release"
                            else -> "Tap the ring to connect"
                        },
                        style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText,
                        maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
                activeProtocol?.let { ProtocolBadge(it) }
            }
        }

        // ------------------------------------------------ glowing ring
        Spacer(Modifier.size(20.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            GlowingRingButton(status = status, animationsEnabled = settings.animationsEnabled, onClick = { toggleConnection() })
        }

        // ------------------------------------------------ selected config picker row
        Spacer(Modifier.size(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.dp, RivoColors.Border, RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenConfigs)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.VpnLock, contentDescription = null, tint = RivoColors.PrimaryPurple)
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Selected configuration", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                Text(
                    selectedConfig?.name ?: "None — import a .rivo file",
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = "Open configs", tint = RivoColors.SecondaryText)
        }

        // ------------------------------------------------ speed stat tiles
        Spacer(Modifier.size(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(Modifier.weight(1f), "Download", Formatters.speed(if (isConnected) speedDown else 0), Icons.Filled.Download, RivoColors.PrimaryPurple)
            StatTile(Modifier.weight(1f), "Upload", Formatters.speed(if (isConnected) speedUp else 0), Icons.Filled.Upload, RivoColors.SecondaryPurple)
            StatTile(Modifier.weight(1f), "Duration", if (isConnected) Formatters.duration(elapsedSeconds) else "--:--", Icons.Filled.Timer, RivoColors.Warning)
            StatTile(Modifier.weight(1f), "Ping", if (isConnected) Formatters.ping(pingMs ?: -1) else "—", Icons.Filled.Speed, RivoColors.Success)
        }

        // ------------------------------------------------ live graph card
        Spacer(Modifier.size(14.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RivoSectionLabel("Live throughput", modifier = Modifier.weight(1f))
                    Text(
                        "↓ ${Formatters.bytes(bytesDown)}   ↑ ${Formatters.bytes(bytesUp)}",
                        style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText
                    )
                }
                Spacer(Modifier.size(10.dp))
                SpeedGraph(samplesBytesPerSecond = graphSamples)
                if (graphSamples.size < 2) {
                    Text(
                        if (isConnected) "Gathering samples…" else "The graph fills in while the tunnel is active",
                        style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText
                    )
                }
            }
        }

        // ------------------------------------------------ connection details
        Spacer(Modifier.size(14.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                RivoSectionLabel("Connection details")
                Spacer(Modifier.size(6.dp))
                DetailRow(
                    "Public IP",
                    publicIp ?: if (isConnected) "Resolving…" else "—",
                    trailing = {
                        publicIp?.takeIf { it != "—" && it != "Unavailable" }?.let { ip ->
                            IconButton(onClick = {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(ip))
                            }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Copy IP", modifier = Modifier.size(17.dp), tint = RivoColors.SecondaryText)
                            }
                        }
                    }
                )
                RivoDivider()
                DetailRow("Protocol", activeProtocol?.label ?: selectedConfig?.protocol?.label ?: "—")
                RivoDivider()
                DetailRow("Server", activeHost ?: selectedConfig?.endpointSummary() ?: "—")
                RivoDivider()
                DetailRow("Ping / latency", if (isConnected) Formatters.ping(pingMs ?: -1) else "—")
                RivoDivider()
                DetailRow("MTU", settings.mtu.toString())
            }
        }

        // ------------------------------------------------ recent history
        Spacer(Modifier.size(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            RivoSectionLabel("Recent connections", modifier = Modifier.weight(1f))
            Text("View all", style = MaterialTheme.typography.labelLarge, color = RivoColors.PrimaryPurple, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(onClick = onOpenHistory))
        }
        Spacer(Modifier.size(8.dp))
        if (recentHistory.isEmpty()) {
            Text("No sessions recorded yet", style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText, modifier = Modifier.padding(vertical = 10.dp))
        } else {
            recentHistory.forEach { entry -> HistoryRow(entry) }
        }

        Spacer(Modifier.size(20.dp))
        // Shortcut: full connection log
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(onClick = onOpenLogs)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.History, contentDescription = null, tint = RivoColors.PrimaryPurple)
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Connection logs", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
                Text("Live engine and tunnel events", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
            }
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = RivoColors.SecondaryText)
        }
    }
}

@Composable
private fun StatTile(modifier: Modifier, label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White)
            .border(1.dp, RivoColors.Border, RoundedCornerShape(18.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.size(4.dp))
        Text(value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, fontSize = 10.sp)
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntity) {
    val ok = entry.result == "SUCCESS" || entry.result == "STOPPED"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (ok) Color(0xFFE9FBF1) else Color(0xFFFDE8EA)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                if (ok) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = if (ok) RivoColors.Success else RivoColors.Error,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.size(10.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.configName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${entry.protocol} · ${Formatters.duration(entry.durationSeconds)} · ⇅${Formatters.bytes(entry.bytesDown + entry.bytesUp)}", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, maxLines = 1)
        }
        Text(Formatters.dateTime(entry.startedAt).take(12), style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, fontSize = 10.sp)
    }
}

/** Factory so the screen stays testable and the graph stays explicit. */
class HomeViewModelFactory(private val graph: app.rivo.vpn.AppGraph) : androidx.lifecycle.ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = HomeViewModel(graph) as T
}
