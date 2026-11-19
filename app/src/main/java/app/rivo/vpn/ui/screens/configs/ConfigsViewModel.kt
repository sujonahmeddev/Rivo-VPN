package app.rivo.vpn.ui.screens.configs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.rivo.vpn.AppGraph
import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.data.db.CollectionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class SortMode(val label: String) {
    UPDATED("Recently updated"),
    NAME("Name (A–Z)"),
    PROTOCOL("Protocol"),
    FAVORITES("Favorites first")
}

data class ConfigsUiState(
    val configs: List<VpnConfig> = emptyList(),
    val totalCount: Int = 0,
    val collections: List<CollectionEntity> = emptyList(),
    val activeConfigId: String? = null,
    val query: String = "",
    val protocol: Protocol? = null,
    val favoritesOnly: Boolean = false,
    val sortMode: SortMode = SortMode.UPDATED,
    val collectionCounts: Map<String, Int> = emptyMap()
)

class ConfigsViewModel(private val graph: AppGraph) : ViewModel() {

    val query = MutableStateFlow("")
    val selectedProtocol = MutableStateFlow<Protocol?>(null)
    val favoritesOnly = MutableStateFlow(false)
    val sortMode = MutableStateFlow(SortMode.UPDATED)
    val selectionMode = MutableStateFlow(false)
    val selectedIds = MutableStateFlow<Set<String>>(emptySet())

    private val activeConfigId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ConfigsUiState> = combine(
        graph.configRepository.observeAll(),
        graph.collectionRepository.observeAll(),
        query,
        selectedProtocol,
        combine(favoritesOnly, sortMode, activeConfigId) { fav, sort, active -> Triple(fav, sort, active) }
    ) { allConfigs, collections, q, protocol, (favOnly, sort, active) ->
        val needle = q.trim().lowercase()
        var filtered = allConfigs.filter { c ->
            (protocol == null || c.protocol == protocol) &&
                (!favOnly || c.favorite) &&
                (needle.isEmpty() ||
                    c.name.lowercase().contains(needle) ||
                    c.host.lowercase().contains(needle) ||
                    c.username.lowercase().contains(needle) ||
                    c.protocol.label.lowercase().contains(needle) ||
                    c.comment.lowercase().contains(needle))
        }
        filtered = when (sort) {
            SortMode.UPDATED -> filtered.sortedByDescending { it.updatedAt }
            SortMode.NAME -> filtered.sortedBy { it.name.lowercase() }
            SortMode.PROTOCOL -> filtered.sortedBy { it.protocol.label }
            SortMode.FAVORITES -> filtered.sortedWith(compareByDescending<VpnConfig> { it.favorite }.thenByDescending { it.updatedAt })
        }
        val counts = allConfigs.groupBy { it.collectionId }.mapValues { (_, v) -> v.size }
        ConfigsUiState(
            configs = filtered,
            totalCount = allConfigs.size,
            collections = collections,
            activeConfigId = active,
            query = q,
            protocol = protocol,
            favoritesOnly = favOnly,
            sortMode = sort,
            collectionCounts = counts
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConfigsUiState())

    init {
        viewModelScope.launch {
            graph.preferences.settings.collect { activeConfigId.value = it.activeConfigId }
        }
    }

    fun setQuery(value: String) { query.value = value }
    fun toggleProtocol(protocol: Protocol?) { selectedProtocol.value = if (selectedProtocol.value == protocol) null else protocol }
    fun toggleFavoritesOnly() { favoritesOnly.value = !favoritesOnly.value }
    fun setSortMode(mode: SortMode) { sortMode.value = mode }

    fun toggleSelectionMode() {
        selectionMode.value = !selectionMode.value
        if (!selectionMode.value) selectedIds.value = emptySet()
    }

    fun toggleSelected(id: String) {
        selectedIds.value = selectedIds.value.let { if (id in it) it - id else it + id }
        if (selectedIds.value.isEmpty()) selectionMode.value = false
    }

    fun selectAll() { selectedIds.value = uiState.value.configs.map { it.id }.toSet() }

    fun toggleFavorite(id: String) = viewModelScope.launch { graph.configRepository.toggleFavorite(id) }

    fun deleteSelected() = viewModelScope.launch {
        val ids = selectedIds.value.toList()
        graph.configRepository.delete(ids)
        selectedIds.value = emptySet()
        selectionMode.value = false
    }

    fun deleteOne(id: String) = viewModelScope.launch { graph.configRepository.delete(listOf(id)) }

    fun duplicate(id: String) = viewModelScope.launch {
        graph.configRepository.getById(id)?.let { original ->
            graph.configRepository.save(
                original.copy(id = java.util.UUID.randomUUID().toString(), name = original.name + " (copy)", createdAt = System.currentTimeMillis())
            )
        }
    }

    fun rename(id: String, newName: String) = viewModelScope.launch {
        graph.configRepository.getById(id)?.let { existing ->
            graph.configRepository.save(existing.copy(name = newName.trim()))
        }
    }

    fun setActive(id: String) = viewModelScope.launch { graph.preferences.setActiveConfigId(id) }

    fun moveSelectedToCollection(collectionId: String?) = viewModelScope.launch {
        val ids = selectedIds.value.toList()
        if (ids.isNotEmpty()) graph.collectionRepository.let {
            graph.configRepository.moveToCollection(ids, collectionId)
        }
        selectedIds.value = emptySet()
        selectionMode.value = false
    }

    fun createCollection(name: String, color: String) = viewModelScope.launch {
        graph.collectionRepository.create(name, color)
    }

    fun renameCollection(entity: CollectionEntity, name: String) = viewModelScope.launch {
        graph.collectionRepository.rename(entity, name)
    }

    fun deleteCollection(id: String) = viewModelScope.launch {
        graph.collectionRepository.delete(id)
    }

    fun exportTargetForSelection(): String = "ids:" + selectedIds.value.joinToString(",")
    fun exportTargetForSingle(id: String): String = "ids:$id"
    fun exportTargetForCollection(id: String): String = "collection:$id"
}
