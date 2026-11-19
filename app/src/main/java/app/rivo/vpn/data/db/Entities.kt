package app.rivo.vpn.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "configurations", indices = [Index("protocol"), Index("collectionId"), Index("favorite")])
data class ConfigurationEntity(
    @PrimaryKey val id: String,
    val name: String,
    val protocol: String,
    val host: String,
    val port: Int,
    val username: String,
    /** Encrypts the config password with CredentialCipher (AES-256-GCM). Never raw. */
    val secretCipher: String,
    /** Encrypts the full protocol extras JSON (may hold private keys). Never raw. */
    val extrasCipher: String,
    val createdAt: Long,
    val updatedAt: Long,
    val expiresAt: Long?,
    val favorite: Boolean,
    val comment: String,
    val collectionId: String?,
    val lastConnectedAt: Long?,
    val connectCount: Int
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val color: String,
    val createdAt: Long
)

@Entity(tableName = "connection_history", indices = [Index("startedAt")])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val configId: String,
    val configName: String,
    val protocol: String,
    val host: String,
    val startedAt: Long,
    val durationSeconds: Long,
    val bytesUp: Long,
    val bytesDown: Long,
    val result: String
)

@Entity(tableName = "connection_logs", indices = [Index("timestamp"), Index("level")])
data class LogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val level: String,
    val tag: String,
    val message: String
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val url: String,
    val autoUpdate: Boolean,
    val updateIntervalHours: Int,
    val lastUpdatedAt: Long?,
    val configCount: Int,
    val addedAt: Long
)
