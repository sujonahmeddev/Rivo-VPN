package app.rivo.vpn.ui.screens.configs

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.AutoAwesome
import android.content.Intent
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.core.util.Formatters
import app.rivo.vpn.data.db.CollectionEntity
import app.rivo.vpn.engine.EngineFactory
import app.rivo.vpn.ui.components.EmptyState
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.components.ProtocolBadge
import app.rivo.vpn.ui.theme.RivoSectionLabel
import app.rivo.vpn.ui.components.NewCollectionDialog
import app.rivo.vpn.ui.theme.RivoColors
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class ConfigsTab { CONFIGS, COLLECTIONS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfigsScreen(
    onBack: (() -> Unit)?,
    onOpenExport: (String) -> Unit,
    onOpenCustom: () -> Unit,
    onImport: () -> Unit
) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val vm: ConfigsViewModel = viewModel(factory = ConfigsViewModelFactory(graph))

    val state by vm.uiState.collectAsState()
    val selectionMode by vm.selectionMode.collectAsState()
    val selectedIds by vm.selectedIds.collectAsState()

    var tab by remember { mutableStateOf(ConfigsTab.CONFIGS) }
    var detailConfig by remember { mutableStateOf<VpnConfig?>(null) }
    var renameTarget by remember { mutableStateOf<VpnConfig?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<VpnConfig?>(null) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var showNewCollection by remember { mutableStateOf(false) }
    var collectionRename by remember { mutableStateOf<CollectionEntity?>(null) }
    var collectionDelete by remember { mutableStateOf<CollectionEntity?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var moveMenu by remember { mutableStateOf(false) }
    var bestDialogOpen by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(RivoColors.Background)) {
        Column(Modifier.fillMaxSize()) {
        // ---------------------------------------------------- top bar
        if (selectionMode) {
            Row(
                modifier = Modifier.fillMaxWidth().background(RivoColors.SoftPurple).padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { vm.toggleSelectionMode() }) { Icon(Icons.Filled.Close, contentDescription = "Cancel selection") }
                Text("${selectedIds.size} selected", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), color = RivoColors.PrimaryPurpleDark)
                TextButton(onClick = { vm.selectAll() }) { Text("All", color = RivoColors.PrimaryPurple) }
                IconButton(onClick = { onOpenExport(vm.exportTargetForSelection()) }) {
                    Icon(Icons.Filled.FileDownload, contentDescription = "Export selected", tint = RivoColors.PrimaryPurpleDark)
                }
                Box {
                    IconButton(onClick = { moveMenu = true }) {
                        Icon(Icons.Filled.DriveFileMove, contentDescription = "Move to collection", tint = RivoColors.PrimaryPurpleDark)
                    }
                    DropdownMenu(expanded = moveMenu, onDismissRequest = { moveMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Remove from collection") },
                            onClick = { moveMenu = false; vm.moveSelectedToCollection(null) }
                        )
                        state.collections.forEach { collection ->
                            DropdownMenuItem(
                                text = { Text(collection.name) },
                                leadingIcon = {
                                    Box(Modifier.size(14.dp).clip(CircleShape).background(Color(android.graphics.Color.parseColor(collection.color))))
                                },
                                onClick = { moveMenu = false; vm.moveSelectedToCollection(collection.id) }
                            )
                        }
                    }
                }
                IconButton(onClick = { confirmBulkDelete = true }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete selected", tint = RivoColors.Error)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                onBack?.let {
                    IconButton(onClick = it) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
                }
                Column(Modifier.weight(1f)) {
                    Text("Configurations", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryText)
                    Text("${state.totalCount} saved · 13 protocols", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                }
                Box {
                    IconButton(onClick = { sortMenu = true }) { Icon(Icons.Filled.Sort, contentDescription = "Sort", tint = RivoColors.PrimaryText) }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        SortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label) },
                                leadingIcon = { if (state.sortMode == mode) Icon(Icons.Filled.Check, contentDescription = null) },
                                onClick = { vm.setSortMode(mode); sortMenu = false }
                            )
                        }
                    }
                }
                IconButton(onClick = { bestDialogOpen = true }) { Icon(Icons.Filled.AutoAwesome, contentDescription = "Auto best config", tint = RivoColors.PrimaryText) }
                IconButton(onClick = { vm.toggleSelectionMode() }) { Icon(Icons.Filled.CheckBox, contentDescription = "Select multiple", tint = RivoColors.PrimaryText) }
            }
        }

        // ---------------------------------------------------- search + tabs
        OutlinedTextField(
            value = state.query,
            onValueChange = vm::setQuery,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            placeholder = { Text("Search name, host, username, protocol…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = RivoColors.SecondaryText) },
            trailingIcon = { if (state.query.isNotEmpty()) IconButton(onClick = { vm.setQuery("") }) { Icon(Icons.Filled.Close, contentDescription = "Clear") } },
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )

        Spacer(Modifier.height(10.dp))
        Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TabPill("Configs", tab == ConfigsTab.CONFIGS) { tab = ConfigsTab.CONFIGS }
            TabPill("Collections (${state.collections.size})", tab == ConfigsTab.COLLECTIONS) { tab = ConfigsTab.COLLECTIONS }
        }

        if (tab == ConfigsTab.CONFIGS) {
            // ---------------------------------------------------- protocol filter chips
            Spacer(Modifier.height(8.dp))
            LazyRow(
                modifier = Modifier.padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { FilterChip(selected = state.favoritesOnly, onClick = { vm.toggleFavoritesOnly() }, label = { Text("★ Favorites") }) }
                item { FilterChip(selected = state.protocol == null && !state.favoritesOnly, onClick = { vm.toggleProtocol(null) }, label = { Text("All") }) }
                items(Protocol.entries.toList()) { protocol ->
                    FilterChip(
                        selected = state.protocol == protocol,
                        onClick = { vm.toggleProtocol(protocol) },
                        label = { Text(protocol.label) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            // ---------------------------------------------------- list
            if (state.configs.isEmpty()) {
                if (state.query.isEmpty() && state.protocol == null && !state.favoritesOnly) {
                    EmptyState(
                        icon = Icons.Filled.FileDownload,
                        title = "No configurations yet",
                        subtitle = "Import a .rivo file, paste a share link, or build your own tunnel configuration.",
                        actionLabel = "Import .rivo",
                        onAction = onImport,
                        modifier = Modifier.padding(top = 30.dp)
                    )
                    TextButton(onClick = onOpenCustom, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Create custom configuration", color = RivoColors.PrimaryPurple, fontWeight = FontWeight.Bold)
                    }
                } else {
                    EmptyState(
                        icon = Icons.Filled.Search,
                        title = "No matches",
                        subtitle = "Nothing matches the current search or filters.",
                        modifier = Modifier.padding(top = 30.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.configs, key = { it.id }) { config ->
                        ConfigListItem(
                            config = config,
                            isActive = config.id == state.activeConfigId,
                            selectionMode = selectionMode,
                            selected = config.id in selectedIds,
                            onToggleFavorite = { vm.toggleFavorite(config.id) },
                            onToggleSelected = { vm.toggleSelected(config.id) },
                            onClick = {
                                if (selectionMode) vm.toggleSelected(config.id) else detailConfig = config
                            },
                            onRename = { renameTarget = config; renameText = config.name },
                            onDuplicate = { vm.duplicate(config.id) },
                            onDelete = { deleteTarget = config },
                            onExport = { onOpenExport(vm.exportTargetForSingle(config.id)) },
                            onDetails = { detailConfig = config }
                        )
                    }
                    item { Spacer(Modifier.height(90.dp)) }
                }
            }
        } else {
            // ---------------------------------------------------- collections tab
            CollectionsTabView(
                collections = state.collections,
                counts = state.collectionCounts,
                onNewCollection = { showNewCollection = true },
                onExport = { onOpenExport("collection:${it.id}") },
                onRename = { collectionRename = it },
                onDelete = { collectionDelete = it }
            )
        }
        }

    // ---------------------------------------------------- floating add button
    if (!selectionMode && tab == ConfigsTab.CONFIGS) {
        Box(Modifier.fillMaxSize().padding(end = 20.dp, bottom = 22.dp), contentAlignment = Alignment.BottomEnd) {
            IconButton(
                onClick = onOpenCustom,
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(RivoColors.PrimaryPurple),
            ) { Icon(Icons.Filled.Add, contentDescription = "New configuration", tint = Color.White) }
        }
    }
    }

    // ---------------------------------------------------- detail sheet + dialogs
    detailConfig?.let { config ->
        ConfigDetailSheet(
            config = config,
            isActive = config.id == state.activeConfigId,
            onDismiss = { detailConfig = null },
            onExport = { detailConfig = null; onOpenExport(vm.exportTargetForSingle(config.id)) },
            onSetActive = { vm.setActive(config.id); detailConfig = null },
            onDuplicate = { vm.duplicate(config.id); detailConfig = null },
            onDelete = { detailConfig = null; deleteTarget = config }
        )
    }

    if (bestDialogOpen) {
        BestConfigDialog(
            configs = state.configs,
            onDismiss = { bestDialogOpen = false },
            onConnect = { config ->
                bestDialogOpen = false
                if (android.net.VpnService.prepare(context) != null) {
                    android.widget.Toast.makeText(context, "Grant the VPN permission from the Home screen once, then try again", android.widget.Toast.LENGTH_LONG).show()
                } else {
                    vm.setActive(config.id)
                    androidx.core.content.ContextCompat.startForegroundService(context,
                        Intent(context, app.rivo.vpn.service.RivoVpnService::class.java)
                            .setAction(app.rivo.vpn.service.RivoVpnService.ACTION_CONNECT)
                            .putExtra(app.rivo.vpn.service.RivoVpnService.EXTRA_CONFIG_ID, config.id)
                    )
                }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename configuration") },
            confirmButton = {
                TextButton(onClick = {
                    if (renameText.trim().isNotEmpty()) vm.rename(target.id, renameText)
                    renameTarget = null
                }) { Text("Rename", color = RivoColors.PrimaryPurple, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete “${target.name}”?") },
            confirmButton = {
                TextButton(onClick = { vm.deleteOne(target.id); deleteTarget = null }) {
                    Text("Delete", color = RivoColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
            text = { Text("This permanently removes the configuration and its stored credentials from this device.") }
        )
    }

    if (confirmBulkDelete) {
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            title = { Text("Delete ${selectedIds.size} configuration(s)?") },
            confirmButton = {
                TextButton(onClick = { vm.deleteSelected(); confirmBulkDelete = false }) {
                    Text("Delete all", color = RivoColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel") } },
            text = { Text("This permanently removes the selected configurations.") }
        )
    }

    if (showNewCollection) {
        NewCollectionDialog(
            onDismiss = { showNewCollection = false },
            onCreate = { name, color -> vm.createCollection(name, color); showNewCollection = false }
        )
    }

    collectionRename?.let { entity ->
        var text by remember(entity.id) { mutableStateOf(entity.name) }
        AlertDialog(
            onDismissRequest = { collectionRename = null },
            title = { Text("Rename collection") },
            confirmButton = {
                TextButton(onClick = { if (text.trim().isNotEmpty()) vm.renameCollection(entity, text); collectionRename = null }) {
                    Text("Rename", color = RivoColors.PrimaryPurple, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { collectionRename = null }) { Text("Cancel") } },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
        )
    }

    collectionDelete?.let { entity ->
        AlertDialog(
            onDismissRequest = { collectionDelete = null },
            title = { Text("Delete collection “${entity.name}”?") },
            confirmButton = {
                TextButton(onClick = { vm.deleteCollection(entity.id); collectionDelete = null }) {
                    Text("Delete", color = RivoColors.Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { collectionDelete = null }) { Text("Cancel") } },
            text = { Text("The collection is removed; its configurations are kept and simply become uncategorized.") }
        )
    }
}

@Composable
private fun TabPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .then(if (selected) Modifier.background(RivoColors.PrimaryPurple) else Modifier.background(RivoColors.SoftPurple))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(label, color = if (selected) Color.White else RivoColors.PrimaryPurpleDark, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun ConfigListItem(
    config: VpnConfig,
    isActive: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleSelected: () -> Unit,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onExport: () -> Unit,
    onDetails: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val expired = config.isExpired()

    GlassCard(modifier = Modifier.fillMaxWidth(), radius = 18.dp, onClick = onClick) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selectionMode) {
                Icon(
                    if (selected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                    contentDescription = "Select",
                    tint = if (selected) RivoColors.PrimaryPurple else RivoColors.Border,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            // Protocol monogram tile
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(RivoColors.SoftPurple),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    config.protocol.label.take(2).uppercase(),
                    fontWeight = FontWeight.Black, color = RivoColors.PrimaryPurpleDark, fontSize = 15.sp
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        config.name, modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                        color = RivoColors.PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                    if (isActive) {
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Color(0xFFE9FBF1)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = RivoColors.Success, fontWeight = FontWeight.ExtraBold, fontSize = 9.sp)
                        }
                    }
                }
                Text(config.endpointSummary(), style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProtocolBadge(config.protocol)
                    if (!config.protocol.engineBundled) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.Warning, contentDescription = "Engine not bundled", tint = RivoColors.Warning, modifier = Modifier.size(13.dp))
                    }
                    config.expiresAt?.let { expiry ->
                        Spacer(Modifier.width(6.dp))
                        Text(
                            Formatters.relativeExpiry(expiry),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (expired) RivoColors.Error else RivoColors.Warning,
                            fontSize = 10.sp
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.size(38.dp)) {
                    Icon(
                        if (config.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Toggle favorite",
                        tint = if (config.favorite) RivoColors.Error else RivoColors.SecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(38.dp)) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "More", tint = RivoColors.SecondaryText)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("Details") }, leadingIcon = { Icon(Icons.Filled.FolderSpecial, null) }, onClick = { menu = false; onDetails() })
                        DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Filled.Edit, null) }, onClick = { menu = false; onRename() })
                        DropdownMenuItem(text = { Text("Duplicate") }, leadingIcon = { Icon(Icons.Filled.Add, null) }, onClick = { menu = false; onDuplicate() })
                        DropdownMenuItem(text = { Text("Export") }, leadingIcon = { Icon(Icons.Filled.Share, null) }, onClick = { menu = false; onExport() })
                        DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Filled.Delete, null, tint = RivoColors.Error) }, onClick = { menu = false; onDelete() })
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigDetailSheet(
    config: VpnConfig,
    isActive: Boolean,
    onDismiss: () -> Unit,
    onExport: () -> Unit,
    onSetActive: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testOk by remember { mutableStateOf<Boolean?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 40.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(config.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryText)
                    Text(config.endpointSummary(), style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                }
                ProtocolBadge(config.protocol)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (config.protocol.engineBundled) Icons.Filled.Check else Icons.Filled.Warning,
                    contentDescription = null,
                    tint = if (config.protocol.engineBundled) RivoColors.Success else RivoColors.Warning,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (config.protocol.engineBundled) "Built-in tunnel engine available"
                    else "${config.protocol.label} engine not bundled — export/import works, tunnel requires docs/ENGINES.md",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (config.protocol.engineBundled) RivoColors.Success else RivoColors.Warning
                )
            }
            Spacer(Modifier.height(14.dp))
            DetailLine("Username", config.username.ifBlank { "—" })
            DetailLine("Password", if (config.password.isBlank()) "—" else "••••••••")
            DetailLine("Created", Formatters.dateTime(config.createdAt))
            config.expiresAt?.let { DetailLine("Expires", Formatters.dateTime(it)) }
            config.comment.takeIf { it.isNotBlank() }?.let { DetailLine("Comment", it) }
            // Show non-secret protocol parameters (secrets stay masked)
            val secretPattern = Regex("(?i)(pass|key|secret|uuid|token|psk)")
            config.extras.filterKeys { !secretPattern.containsMatchIn(it) }.forEach { (k, v) ->
                DetailLine(k, v)
            }
            config.extras.filterKeys { secretPattern.containsMatchIn(it) }.forEach { (k, _) ->
                DetailLine(k, "••••••••")
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                androidx.compose.material3.Button(
                    onClick = onSetActive,
                    modifier = Modifier.weight(1f),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = RivoColors.PrimaryPurple)
                ) { Text(if (isActive) "Selected ✓" else "Set active") }
                androidx.compose.material3.OutlinedButton(onClick = onExport) { Text("Export") }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                androidx.compose.material3.OutlinedButton(
                    onClick = {
                        if (testing) return@OutlinedButton
                        testing = true; testResult = null; testOk = null
                        scope.launch {
                            val engine = EngineFactory.create(config.protocol) { true }
                            val validation = engine.validateConfiguration(config)
                            if (!validation.valid) {
                                testOk = false; testResult = validation.errors.joinToString("; "); testing = false; return@launch
                            }
                            val result = withTimeoutOrNull(12_000) { engine.connect(config) }
                            if (result?.success == true) {
                                testOk = true; testResult = "Reachable — handshake ${result.latencyMs} ms"
                                engine.disconnect()
                            } else {
                                testOk = false; testResult = result?.error ?: "No response (timeout)"
                            }
                            engine.cleanup()
                            testing = false
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    if (testing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Testing…")
                    } else {
                        Icon(Icons.Filled.Science, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Test connection")
                    }
                }
                androidx.compose.material3.OutlinedButton(onClick = onDuplicate) { Text("Duplicate") }
            }
            testResult?.let { result ->
                Spacer(Modifier.height(10.dp))
                Text(
                    result,
                    color = if (testOk == true) RivoColors.Success else RivoColors.Error,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            Spacer(Modifier.height(10.dp))
            TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = RivoColors.Error, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete", color = RivoColors.Error)
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.width(110.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun CollectionsTabView(
    collections: List<CollectionEntity>,
    counts: Map<String, Int>,
    onNewCollection: () -> Unit,
    onExport: (CollectionEntity) -> Unit,
    onRename: (CollectionEntity) -> Unit,
    onDelete: (CollectionEntity) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp).padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RivoSectionLabel("Collections", modifier = Modifier.weight(1f))
            androidx.compose.material3.AssistChip(
                onClick = onNewCollection,
                label = { Text("+ New collection") },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }
        if (collections.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.FolderSpecial,
                title = "No collections yet",
                subtitle = "Group configurations into collections — for example per country, per provider or per purpose.",
                modifier = Modifier.padding(top = 20.dp)
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
                items(collections, key = { it.id }) { collection ->
                    GlassCard(modifier = Modifier.fillMaxWidth(), radius = 18.dp) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(android.graphics.Color.parseColor(collection.color)).copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(Modifier.size(16.dp).clip(CircleShape).background(Color(android.graphics.Color.parseColor(collection.color))))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(collection.name, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${counts[collection.id] ?: 0} configuration(s)", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                            }
                            IconButton(onClick = { onExport(collection) }) { Icon(Icons.Filled.FileDownload, contentDescription = "Export collection", tint = RivoColors.PrimaryPurple) }
                            IconButton(onClick = { onRename(collection) }) { Icon(Icons.Filled.Edit, contentDescription = "Rename collection", tint = RivoColors.SecondaryText) }
                            IconButton(onClick = { onDelete(collection) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete collection", tint = RivoColors.Error) }
                        }
                    }
                }
            }
        }
    }
}

class ConfigsViewModelFactory(private val graph: app.rivo.vpn.AppGraph) : androidx.lifecycle.ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = ConfigsViewModel(graph) as T
}

/**
 * Auto Best Config dialog (Phase 8). Runs the real pipeline — local tester
 * stages filter invalid/unsupported configs, then real TCP latency probes
 * rank the survivors — and explains WHY the winner was chosen. "Connect best"
 * keeps manual selection intact: it only pre-selects and connects the winner.
 */
@Composable
private fun BestConfigDialog(
    configs: List<VpnConfig>,
    onDismiss: () -> Unit,
    onConnect: (VpnConfig) -> Unit
) {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<app.rivo.vpn.net.tools.ScoredConfig>?>(null) }
    var fromCache by remember { mutableStateOf(false) }

    fun runEvaluation() {
        running = true
        scope.launch {
            val cached = app.rivo.vpn.net.tools.BestConfigFinder.cachedResults()
            if (cached != null) {
                results = cached
                fromCache = true
            } else {
                results = app.rivo.vpn.net.tools.BestConfigFinder.evaluate(configs, probeNetwork = true)
                fromCache = false
            }
            running = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auto Best Config") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Invalid and unsupported configurations are filtered out first; survivors are ranked by real measured TCP latency (3 probes, median). Nothing is chosen by name or port alone.",
                    style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText
                )
                Spacer(Modifier.height(10.dp))
                when {
                    running -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = RivoColors.PrimaryPurple)
                        Spacer(Modifier.size(10.dp))
                        Text("Validating and probing ${configs.size} configuration(s)…", style = MaterialTheme.typography.bodySmall)
                    }
                    results == null -> Text("Tap Run to evaluate.", style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText)
                    else -> {
                        val list = results!!
                        if (fromCache) {
                            val ageSec = (app.rivo.vpn.net.tools.BestConfigFinder.cacheAgeMs() ?: 0) / 1000
                            Text("Showing cached measurements from ${ageSec}s ago (10-minute cache).", style = MaterialTheme.typography.labelSmall, color = RivoColors.Warning)
                            Spacer(Modifier.height(6.dp))
                        }
                        val best = app.rivo.vpn.net.tools.BestConfigFinder.best(list)
                        if (best == null) {
                            Text(
                                "No configuration passed. Every candidate was invalid, unsupported, expired, or unreachable — fix or import a working configuration, then run again.",
                                style = MaterialTheme.typography.bodySmall, color = RivoColors.Error
                            )
                        }
                        list.forEach { scored ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                                Icon(
                                    if (scored.eligible) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                    contentDescription = null,
                                    tint = if (scored.eligible) RivoColors.Success else RivoColors.Error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        scored.config.name + if (best?.config?.id == scored.config.id) "  ★ best" else "",
                                        style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText
                                    )
                                    Text(scored.reason, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val best = results?.let { app.rivo.vpn.net.tools.BestConfigFinder.best(it) }
            Row {
                TextButton(onClick = { app.rivo.vpn.net.tools.BestConfigFinder.invalidateCache(); runEvaluation() }, enabled = !running) {
                    Text(if (results == null) "Run" else "Re-run")
                }
                if (best != null) {
                    TextButton(onClick = { onConnect(best.config) }) { Text("Connect best") }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )

    LaunchedEffect(Unit) { if (results == null && !running) runEvaluation() }
}
