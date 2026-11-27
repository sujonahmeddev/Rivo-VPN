package app.rivo.vpn.ui.screens.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import app.rivo.vpn.core.util.Formatters
import app.rivo.vpn.data.db.HistoryEntity
import app.rivo.vpn.ui.components.EmptyState
import app.rivo.vpn.ui.components.ProtocolBadge
import app.rivo.vpn.ui.theme.RivoColors
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()

    val history by graph.historyRepository.observeRecent(200).collectAsState(initial = emptyList<HistoryEntity>())
    var showClearConfirm by remember { mutableStateOf(false) }

    val totalBytes = history.sumOf { it.bytesDown + it.bytesUp }
    val totalSeconds = history.sumOf { it.durationSeconds }

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Column { Text("History", fontWeight = FontWeight.ExtraBold); Text("${history.size} sessions", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText) } },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            actions = {
                IconButton(onClick = { showClearConfirm = true }) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear history", tint = RivoColors.Error)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )

        if (history.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.History,
                title = "No sessions yet",
                subtitle = "Every finished tunnel session — duration, bytes transferred, result — is recorded here locally.",
                modifier = Modifier.padding(top = 60.dp)
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 10.dp)
            ) {
                SummaryPill("Sessions", history.size.toString(), Modifier.weight(1f))
                Spacer(Modifier.size(10.dp))
                SummaryPill("Total time", Formatters.duration(totalSeconds), Modifier.weight(1f))
                Spacer(Modifier.size(10.dp))
                SummaryPill("Data", Formatters.bytes(totalBytes), Modifier.weight(1f))
            }
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                items(history, key = { it.id }) { entry ->
                    HistoryRow(entry)
                    HorizontalDivider(color = RivoColors.Border.copy(alpha = 0.6f), thickness = 0.5.dp)
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear connection history?") },
            confirmButton = {
                TextButton(onClick = { scope.launch { graph.historyRepository.clear() }; showClearConfirm = false }) {
                    Text("Clear", color = RivoColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } },
            text = { Text("All recorded sessions will be deleted from this device.") }
        )
    }
}

@Composable
private fun SummaryPill(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(RivoColors.SoftPurple)
            .padding(vertical = 12.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryPurpleDark)
        Text(label, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntity) {
    val ok = entry.result == "SUCCESS"
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (ok) Color(0xFFE9FBF1) else Color(0xFFFDECEE)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = if (ok) RivoColors.Success else RivoColors.Error, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.configName, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "${Formatters.dateTime(entry.startedAt)}  ·  ${Formatters.duration(entry.durationSeconds)}",
                style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText
            )
            Text(
                "⇅ ${Formatters.bytes(entry.bytesDown + entry.bytesUp)}  ·  ↓${Formatters.bytes(entry.bytesDown)} ↑${Formatters.bytes(entry.bytesUp)}",
                style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText
            )
        }
        ProtocolBadge(
                app.rivo.vpn.core.model.Protocol.entries.firstOrNull { it.label == entry.protocol }
                    ?: app.rivo.vpn.core.model.Protocol.fromName(entry.protocol)
                    ?: app.rivo.vpn.core.model.Protocol.DNSTT
            )
    }
}
