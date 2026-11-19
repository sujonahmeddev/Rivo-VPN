package app.rivo.vpn.ui.screens.logs

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.core.util.Formatters
import app.rivo.vpn.core.util.Redactor
import app.rivo.vpn.data.db.LogEntity
import app.rivo.vpn.ui.components.EmptyState
import app.rivo.vpn.ui.theme.RivoColors
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()

    val logs by graph.logsRepository.observeRecent(500).collectAsState(initial = emptyList<LogEntity>())
    var levelFilter by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }

    val filtered = logs.filter { entry ->
        (levelFilter == null || entry.level == levelFilter) &&
            (query.isBlank() || entry.message.contains(query, ignoreCase = true) || entry.tag.contains(query, ignoreCase = true))
    }

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Column { Text("Logs", fontWeight = FontWeight.ExtraBold); Text("${filtered.size} entr${if (filtered.size == 1) "y" else "ies"}", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText) } },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            actions = {
                IconButton(onClick = {
                    val text = filtered.joinToString("\n") { "${Formatters.dateTime(it.timestamp)} [${it.level}] ${it.tag}: ${Redactor.redact(it.message)}" }
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("RIVO logs", text))
                }) { Icon(Icons.Filled.FileDownload, contentDescription = "Copy logs", tint = RivoColors.PrimaryPurple) }
                IconButton(onClick = { showClearConfirm = true }) {
                    Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear logs", tint = RivoColors.Error)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )

        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(null, "DEBUG", "INFO", "WARN", "ERROR").forEach { level ->
                val selected = levelFilter == level
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .then(if (selected) Modifier.background(RivoColors.PrimaryPurple) else Modifier.background(RivoColors.SoftPurple))
                        .clickable { levelFilter = level }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(level ?: "ALL", color = if (selected) Color.White else RivoColors.PrimaryPurpleDark, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            placeholder = { Text("Filter logs…") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )

        if (filtered.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Minimize,
                title = if (logs.isEmpty()) "No logs yet" else "Nothing matches",
                subtitle = if (logs.isEmpty()) "Connect a tunnel and engine activity will appear here. Credentials and tokens are always redacted." else "Adjust the level filter or search text.",
                modifier = Modifier.padding(top = 40.dp)
            )
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp).padding(bottom = 20.dp)) {
                items(filtered, key = { it.id }) { entry ->
                    val color = when (entry.level) {
                        "ERROR" -> RivoColors.Error
                        "WARN" -> RivoColors.Warning
                        else -> RivoColors.SecondaryText
                    }
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(
                            Formatters.dateTime(entry.timestamp),
                            style = MaterialTheme.typography.labelSmall,
                            color = RivoColors.SecondaryText,
                            modifier = Modifier.size(width = 56.dp, height = 16.dp),
                                                    )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "[${entry.level}] ${entry.tag}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = color,
                                                            )
                            Text(
                                Redactor.redact(entry.message),
                                style = MaterialTheme.typography.bodySmall,
                                color = RivoColors.PrimaryText,
                                fontSize = 12.sp
                            )
                        }
                    }
                    HorizontalDivider(color = RivoColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all logs?") },
            confirmButton = {
                TextButton(onClick = { scope.launch { graph.logsRepository.clear() }; showClearConfirm = false }) {
                    Text("Clear", color = RivoColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") } },
            text = { Text("Stored logs will be deleted from this device. Live engine logs are kept in memory only.") }
        )
    }
}
