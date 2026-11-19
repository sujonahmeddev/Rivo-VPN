package app.rivo.vpn.data.repository

import app.rivo.vpn.core.fileformat.mergeImport
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.data.db.SubscriptionDao
import app.rivo.vpn.data.db.SubscriptionEntity
import app.rivo.vpn.data.db.SubscriptionEntity
import app.rivo.vpn.net.subscription.SubscriptionClient
import app.rivo.vpn.net.subscription.SubscriptionFetchResult
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class RefreshOutcome(
    val subscriptionId: String,
    val name: String,
    val added: Int,
    val duplicates: Int,
    val error: String? = null
)

/**
 * Subscription management: persists subscription URLs, refreshes them on demand or on a
 * schedule (auto-update, interval in hours), parses share links (plain text or
 * base64-wrapped) and merges the results into the configuration store.
 *
 * Refresh semantics are honest and documented: refresh is ADDITIVE. Servers already in
 * the store are detected by fingerprint and skipped; servers that vanished from the
 * subscription are never deleted (the store may hold user edits and favorites).
 */
class SubscriptionRepository(
    private val dao: SubscriptionDao,
    private val configs: ConfigRepository
) {
    fun observeAll(): Flow<List<SubscriptionEntity>> = dao.observeAll()

    suspend fun add(name: String, url: String, autoUpdate: Boolean, updateIntervalHours: Int): SubscriptionEntity {
        val trimmedUrl = url.trim()
        require(trimmedUrl.startsWith("https://") || trimmedUrl.startsWith("http://")) {
            "Subscription URL must start with https:// or http://"
        }
        val entity = SubscriptionEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { hostOf(trimmedUrl) },
            url = trimmedUrl,
            autoUpdate = autoUpdate,
            updateIntervalHours = updateIntervalHours.coerceIn(1, 24 * 365),
            lastUpdatedAt = null,
            configCount = 0,
            addedAt = System.currentTimeMillis()
        )
        dao.upsert(entity)
        return entity
    }

    suspend fun remove(id: String) = dao.deleteById(id)

    suspend fun setAutoUpdate(entity: SubscriptionEntity, autoUpdate: Boolean) =
        dao.upsert(entity.copy(autoUpdate = autoUpdate))

    suspend fun refresh(id: String): RefreshOutcome? {
        val subscription = dao.getAll().firstOrNull { it.id == id } ?: return null
        return refreshOne(subscription)
    }

    suspend fun refreshAll(autoOnly: Boolean = true): List<RefreshOutcome> {
        val all = dao.getAll()
        val due = if (autoOnly) all.filter { it.autoUpdate && isDue(it) } else all
        return due.map { refreshOne(it) }
    }

    private fun isDue(entity: SubscriptionEntity, now: Long = System.currentTimeMillis()): Boolean {
        val last = entity.lastUpdatedAt ?: return true
        return now - last >= entity.updateIntervalHours * 3_600_000L
    }

    private suspend fun refreshOne(subscription: SubscriptionEntity): RefreshOutcome {
        AppLog.info("Subscription", "Refreshing \"${subscription.name}\"")
        return when (val result = SubscriptionClient.fetch(subscription.url)) {
            is SubscriptionFetchResult.Failure -> {
                AppLog.warn("Subscription", "Refresh failed for \"${subscription.name}\": ${result.message}")
                RefreshOutcome(subscription.id, subscription.name, 0, 0, result.message)
            }
            is SubscriptionFetchResult.Success -> {
                val tagged = result.configs.map { cfg ->
                    cfg.copy(extras = cfg.extras + ("subscription" to subscription.name))
                }
                val existing = configs.getAll()
                val merge = mergeImport(existing, tagged, skipDuplicates = true)
                if (merge.toInsert.isNotEmpty()) configs.saveAll(merge.toInsert)
                dao.upsert(
                    subscription.copy(
                        lastUpdatedAt = System.currentTimeMillis(),
                        configCount = (subscription.configCount + merge.toInsert.size)
                    )
                )
                AppLog.info("Subscription", "Refreshed \"${subscription.name}\": +${merge.toInsert.size} new, ${merge.duplicates.size} duplicate(s) skipped")
                RefreshOutcome(subscription.id, subscription.name, merge.toInsert.size, merge.duplicates.size, null)
            }
        }
    }

    private fun hostOf(url: String): String = runCatching { java.net.URL(url).host }.getOrDefault("Subscription")
}
