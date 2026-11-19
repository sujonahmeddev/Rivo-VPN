package app.rivo.vpn.ui.screens.subscriptions

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RssFeed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.core.util.Formatters
import app.rivo.vpn.data.db.SubscriptionEntity
import app.rivo.vpn.ui.components.EmptyState
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.theme.RivoSectionLabel
import kotlinx.coroutines.launch

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()

    val subscriptions by graph.subscriptionRepository.observeAll().collectAsState(initial = emptyList())
    var addVisible by remember { mutableStateOf(false) }
    var refreshingId by remember { mutableStateOf<String?>(null) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<SubscriptionEntity?>(null) }

    fun refresh(id: String) {
        refreshingId = id
        scope.launch {
            val outcome = graph.subscriptionRepository.refresh(id)
            resultMessage = when {
                outcome == null -> "Subscription not found"
                outcome.error != null -> "Refresh failed: ${outcome.error}"
                else -> "Refreshed “${outcome.name}”: +${outcome.added} new, ${outcome.duplicates} duplicate(s) skipped"
            }
            refreshingId = null
        }
    }

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Text("Subscriptions", fontWeight = FontWeight.ExtraBold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            actions = {
                IconButton(onClick = { addVisible = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Add subscription", tint = RivoColors.PrimaryPurple)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp)
                .padding(bottom = 34.dp)
        ) {
            Text(
                "URL subscriptions auto-update your share links. Refresh is additive — servers that disappeared from the feed are kept; identical servers are never duplicated.",
                style = MaterialTheme.typography.bodySmall,
                color = RivoColors.SecondaryText
            )
            Spacer(Modifier.height(10.dp))

            if (resultMessage != null) {
                GlassCard(Modifier.fillMaxWidth(), radius = 12.dp) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(resultMessage!!, style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText, modifier = Modifier.weight(1f))
                        TextButton(onClick = { resultMessage = null }) { Text("OK") }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }

            if (subscriptions.isEmpty()) {
                EmptyState(
                    icon = Icons.Filled.RssFeed,
                    title = "No subscriptions yet",
                    subtitle = "Add a subscription URL — e.g. a v2rayNG-compatible share link feed. Imports run over HTTPS with plain-text or base64 payloads."
                )
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(subscriptions, key = { it.id }) { sub ->
                        GlassCard(Modifier.fillMaxWidth(), radius = 18.dp) {
                            Column(Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(sub.name, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                                        Text(sub.url, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    }
                                    if (refreshingId == sub.id) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = RivoColors.PrimaryPurple)
                                    } else {
                                        IconButton(onClick = { refresh(sub.id) }) {
                                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh now", tint = RivoColors.PrimaryPurple)
                                        }
                                    }
                                    IconButton(onClick = { deleteTarget = sub }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Remove subscription", tint = RivoColors.Error)
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    val last = sub.lastUpdatedAt?.let { Formatters.dateTime(it) } ?: "never"
                                    Text("${sub.configCount} config(s) · updated: $last", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.weight(1f))
                                    Text("Auto-update", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                                    Spacer(Modifier.size(6.dp))
                                    Switch(checked = sub.autoUpdate, onCheckedChange = { scope.launch { graph.subscriptionRepository.setAutoUpdate(sub, it) } })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (addVisible) {
        AddSubscriptionDialog(
            onDismiss = { addVisible = false },
            onAdd = { name, url, autoUpdate, intervalHours ->
                addVisible = false
                scope.launch {
                    try {
                        val entity = graph.subscriptionRepository.add(name, url, autoUpdate, intervalHours)
                        resultMessage = "Subscription “${entity.name}” added — tap refresh to fetch it"
                    } catch (e: IllegalArgumentException) {
                        resultMessage = e.message ?: "Invalid subscription"
                    }
                }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            confirmButton = {
                Button(onClick = {
                    scope.launch { graph.subscriptionRepository.remove(target.id) }
                    deleteTarget = null
                }, colors = ButtonDefaults.buttonColors(containerColor = RivoColors.Error)) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
            title = { Text("Remove subscription?") },
            text = { Text("“${target.name}” will no longer auto-update. Configurations already imported are kept.") }
        )
    }
}

@Composable
private fun AddSubscriptionDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, url: String, autoUpdate: Boolean, intervalHours: Int) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var autoUpdate by remember { mutableStateOf(true) }
    var intervalHours by remember { mutableStateOf(24) }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { onAdd(name, url, autoUpdate, intervalHours) },
                enabled = url.trim().startsWith("http"),
                colors = ButtonDefaults.buttonColors(containerColor = RivoColors.PrimaryPurple)
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        title = { Text("Add subscription") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Subscription URL") },
                    placeholder = { Text("https://example.com/feed?token=…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RivoColors.PrimaryPurple)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name (optional)") },
                    placeholder = { Text("My provider") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = RivoColors.PrimaryPurple)
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = autoUpdate, onCheckedChange = { autoUpdate = it })
                    Spacer(Modifier.size(8.dp))
                    Text("Auto-update", style = MaterialTheme.typography.bodyMedium)
                }
                if (autoUpdate) {
                    Spacer(Modifier.height(8.dp))
                    Text("Check every:", style = MaterialTheme.typography.labelMedium, color = RivoColors.SecondaryText)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(6 to "6h", 12 to "12h", 24 to "24h", 72 to "3d", 168 to "7d").forEach { (hours, label) ->
                            FilterChip(selected = intervalHours == hours, onClick = { intervalHours = hours }, label = { Text(label) })
                        }
                    }
                }
            }
        }
    )
}
