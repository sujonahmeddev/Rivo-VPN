package app.rivo.vpn.data.repository

import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.core.security.CredentialCipher
import app.rivo.vpn.data.db.ConfigurationDao
import app.rivo.vpn.data.db.ConfigurationEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/**
 * Maps between [VpnConfig] (plaintext in memory) and [ConfigurationEntity]
 * (secrets encrypted at rest). All encryption happens here; the rest of the app
 * never touches ciphertext.
 */
class ConfigRepository(
    private val dao: ConfigurationDao,
    private val cipher: CredentialCipher
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeAll(): Flow<List<VpnConfig>> =
        dao.observeAll().map { list -> list.mapNotNull { runCatching { toDomain(it) }.getOrNull() } }

    fun observeFiltered(query: String, protocol: Protocol?, collectionId: String? = null): Flow<List<VpnConfig>> =
        observeAll().map { list ->
            val q = query.trim().lowercase()
            list.filter { c ->
                (protocol == null || c.protocol == protocol) &&
                    (collectionId == null || c.collectionId == collectionId) &&
                    (q.isEmpty() || c.name.lowercase().contains(q) || c.host.lowercase().contains(q) ||
                        c.username.lowercase().contains(q) || c.protocol.label.lowercase().contains(q))
            }
        }

    suspend fun getById(id: String): VpnConfig? = dao.getById(id)?.let { runCatching { toDomain(it) }.getOrNull() }

    suspend fun getAll(): List<VpnConfig> = dao.getAll().mapNotNull { runCatching { toDomain(it) }.getOrNull() }

    suspend fun getByCollection(collectionId: String): List<VpnConfig> =
        dao.getByCollection(collectionId).mapNotNull { runCatching { toDomain(it) }.getOrNull() }

    suspend fun save(config: VpnConfig) {
        val existing = dao.getById(config.id)
        dao.upsert(toEntity(config, existing))
    }

    suspend fun saveAll(configs: List<VpnConfig>) {
        val ids = configs.map { it.id }
        val existingById = ids.mapNotNull { dao.getById(it) }.associateBy { it.id }
        dao.upsertAll(configs.map { toEntity(it, existingById[it.id]) })
    }

    suspend fun delete(ids: List<String>) = dao.deleteByIds(ids)

    suspend fun toggleFavorite(id: String) = dao.toggleFavorite(id)

    suspend fun moveToCollection(ids: List<String>, collectionId: String?) = dao.moveToCollection(ids, collectionId)

    suspend fun markConnected(id: String) = dao.markConnected(id, System.currentTimeMillis())

    suspend fun count(): Int = dao.count()

    private fun toEntity(config: VpnConfig, existing: ConfigurationEntity?): ConfigurationEntity =
        ConfigurationEntity(
            id = config.id,
            name = config.name,
            protocol = config.protocol.name,
            host = config.host,
            port = config.port,
            username = config.username,
            secretCipher = cipher.encrypt(config.password),
            extrasCipher = cipher.encrypt(json.encodeToString(MapSerializerHolder.mapSerializer, config.extras)),
            createdAt = config.createdAt,
            updatedAt = System.currentTimeMillis(),
            expiresAt = config.expiresAt,
            favorite = config.favorite,
            comment = config.comment,
            collectionId = config.collectionId,
            lastConnectedAt = existing?.lastConnectedAt,
            connectCount = existing?.connectCount ?: 0
        )

    private fun toDomain(entity: ConfigurationEntity): VpnConfig = VpnConfig(
        id = entity.id,
        name = entity.name,
        protocol = Protocol.fromName(entity.protocol) ?: Protocol.SSH,
        host = entity.host,
        port = entity.port,
        username = entity.username,
        password = cipher.decrypt(entity.secretCipher),
        createdAt = entity.createdAt,
        updatedAt = entity.updatedAt,
        expiresAt = entity.expiresAt,
        favorite = entity.favorite,
        comment = entity.comment,
        collectionId = entity.collectionId,
        extras = if (entity.extrasCipher.isBlank()) emptyMap()
        else json.decodeFromString(MapSerializerHolder.mapSerializer, cipher.decrypt(entity.extrasCipher))
    )
}

/** Shared serializer holder to avoid reified-extension ambiguity. */
private object MapSerializerHolder {
    val mapSerializer: kotlinx.serialization.KSerializer<Map<String, String>> =
        kotlinx.serialization.builtins.MapSerializer(
            kotlinx.serialization.builtins.StringSerializer,
            kotlinx.serialization.builtins.StringSerializer
        )
}
