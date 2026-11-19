package app.rivo.vpn.data.repository

import app.rivo.vpn.core.model.SessionResult
import app.rivo.vpn.data.db.CollectionDao
import app.rivo.vpn.data.db.CollectionEntity
import app.rivo.vpn.data.db.HistoryDao
import app.rivo.vpn.data.db.HistoryEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class AppCollection(
    val id: String,
    val name: String,
    val color: String,
    val createdAt: Long
)

class CollectionRepository(private val dao: CollectionDao) {
    fun observeAll(): Flow<List<CollectionEntity>> = dao.observeAll()
    suspend fun create(name: String, color: String): String {
        val id = UUID.randomUUID().toString()
        dao.upsert(CollectionEntity(id = id, name = name.trim(), color = color, createdAt = System.currentTimeMillis()))
        return id
    }
    suspend fun rename(entity: CollectionEntity, newName: String) = dao.upsert(entity.copy(name = newName.trim()))
    suspend fun delete(id: String) {
        dao.detachConfigurations(id)
        dao.deleteById(id)
    }
}

class HistoryRepository(private val dao: HistoryDao) {
    fun observeRecent(limit: Int = 25): Flow<List<HistoryEntity>> = dao.observeRecent(limit)
    suspend fun record(
        configId: String, configName: String, protocol: String, host: String,
        startedAt: Long, durationSeconds: Long, bytesUp: Long, bytesDown: Long,
        result: SessionResult
    ) = dao.insert(
        HistoryEntity(
            configId = configId, configName = configName, protocol = protocol, host = host,
            startedAt = startedAt, durationSeconds = durationSeconds, bytesUp = bytesUp,
            bytesDown = bytesDown, result = result.name
        )
    )
    suspend fun clear() = dao.clear()
}

class LogsRepository(private val dao: app.rivo.vpn.data.db.LogDao) {
    fun observeRecent(limit: Int = 200): Flow<List<app.rivo.vpn.data.db.LogEntity>> = dao.observeRecent(limit)
    suspend fun clear() = dao.clear()
    suspend fun exportText(): String {
        val all = dao.getAll()
        return buildString {
            appendLine("# RIVO VPN — connection log export")
            appendLine("# generated: ${java.util.Date()}")
            all.forEach { entry ->
                appendLine("${java.util.Date(entry.timestamp)} [${entry.level}] ${entry.tag}: ${entry.message}")
            }
        }
    }
}
