package app.rivo.vpn.ui.screens.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import app.rivo.vpn.ui.components.EmptyState
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.components.ProtocolBadge
import app.rivo.vpn.ui.theme.RivoColors
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.map

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CollectionDetailScreen(
    collectionId: String,
    onBack: () -> Unit,
    onOpenExport: (String) -> Unit
) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()

    val collections by graph.collectionRepository.observeAll().collectAsState(initial = emptyList())
    val collection = collections.find { it.id == collectionId }

    val membersState = androidx.compose.runtime.produceState(initialValue = emptyList<app.rivo.vpn.core.model.VpnConfig>(), collectionId) {
        graph.configRepository.observeAll().collect { all ->
            value = all.filter { it.collectionId == collectionId }
        }
    }
    val members by membersState

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = {
                Column {
                    Text(collection?.name ?: "Collection", fontWeight = FontWeight.ExtraBold)
                    Text("${members.size} configuration(s)", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                }
            },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            actions = {
                IconButton(onClick = { onOpenExport("collection:$collectionId") }) {
                    Icon(Icons.Filled.FileDownload, contentDescription = "Export collection", tint = RivoColors.PrimaryPurple)
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )

        if (members.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.FolderSpecial,
                title = "Empty collection",
                subtitle = "Assign configurations to this collection from the Configs tab (multi-select → move).",
                modifier = Modifier.padding(top = 40.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(members, key = { it.id }) { config ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), radius = 18.dp) {
                        androidx.compose.foundation.layout.Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(RivoColors.SoftPurple),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(config.protocol.label.take(2).uppercase(), fontWeight = FontWeight.Black, color = RivoColors.PrimaryPurpleDark)
                            }
                            Spacer(Modifier.size(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(config.name, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(config.endpointSummary(), style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                ProtocolBadge(config.protocol)
                            }
                            IconButton(onClick = {
                                scope.launch { graph.configRepository.moveToCollection(listOf(config.id), null) }
                            }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Remove from collection", tint = RivoColors.SecondaryText)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(30.dp)) }
            }
        }
    }
}
