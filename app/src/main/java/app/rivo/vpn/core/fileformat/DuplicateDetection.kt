package app.rivo.vpn.core.fileformat

import app.rivo.vpn.core.model.VpnConfig

/** Pure duplicate-detection logic, shared by import and UI. Unit-tested. */
object DuplicateFinder {

    /** Two configurations are "the same" for import purposes when every field that identifies a server matches. */
    fun fingerprint(config: VpnConfig): String = buildString {
        append(config.protocol.name).append('|')
        append(config.host.trim().lowercase()).append('|')
        append(config.port).append('|')
        append(config.username.trim().lowercase()).append('|')
        append(config.extras["serverName"]?.trim()?.lowercase() ?: "").append('|')
        append(config.extras["wsPath"]?.trim() ?: "")
    }

    fun findDuplicates(existing: List<VpnConfig>, incoming: List<VpnConfig>): List<Pair<VpnConfig, VpnConfig>> {
        val index = existing.groupBy { fingerprint(it) }.mapValues { it.value.first() }
        return incoming.mapNotNull { candidate -> index[fingerprint(candidate)]?.let { candidate to it } }
    }
}

/** Outcome of merging imported configs into storage. */
data class ImportMergeOutcome(
    val toInsert: List<VpnConfig>,
    val duplicates: List<VpnConfig>
)

fun mergeImport(existing: List<VpnConfig>, incoming: List<VpnConfig>, skipDuplicates: Boolean = true): ImportMergeOutcome {
    // A single file may contain the same config twice; de-duplicate within the batch as well.
    val seen = LinkedHashMap<String, VpnConfig>()
    incoming.forEach { seen.putIfAbsent(DuplicateFinder.fingerprint(it), it) }
    val batch = seen.values.toList()
    if (!skipDuplicates) return ImportMergeOutcome(batch, emptyList())
    val existingFingerprints = existing.map { DuplicateFinder.fingerprint(it) }.toSet()
    val duplicates = batch.filter { DuplicateFinder.fingerprint(it) in existingFingerprints }
    val fresh = batch.filterNot { DuplicateFinder.fingerprint(it) in existingFingerprints }
    return ImportMergeOutcome(fresh, duplicates)
}
