package app.rivo.vpn.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConfigurationDao {
    @Query("SELECT * FROM configurations ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ConfigurationEntity>>

    @Query("SELECT * FROM configurations WHERE id = :id")
    suspend fun getById(id: String): ConfigurationEntity?

    @Query("SELECT * FROM configurations WHERE collectionId = :collectionId ORDER BY updatedAt DESC")
    suspend fun getByCollection(collectionId: String): List<ConfigurationEntity>

    @Query("SELECT * FROM configurations")
    suspend fun getAll(): List<ConfigurationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ConfigurationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ConfigurationEntity>)

    @Update
    suspend fun update(entity: ConfigurationEntity)

    @Query("DELETE FROM configurations WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)

    @Query("DELETE FROM configurations WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE configurations SET favorite = NOT favorite WHERE id = :id")
    suspend fun toggleFavorite(id: String)

    @Query("UPDATE configurations SET collectionId = :collectionId WHERE id IN (:ids)")
    suspend fun moveToCollection(ids: List<String>, collectionId: String?)

    @Query("UPDATE configurations SET lastConnectedAt = :at, connectCount = connectCount + 1 WHERE id = :id")
    suspend fun markConnected(id: String, at: Long)

    @Query("SELECT COUNT(*) FROM configurations")
    suspend fun count(): Int
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CollectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CollectionEntity)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE configurations SET collectionId = NULL WHERE collectionId = :collectionId")
    suspend fun detachConfigurations(collectionId: String)

    @Query("SELECT COUNT(*) FROM configurations WHERE collectionId = :collectionId")
    fun observeCount(collectionId: String): Flow<Int>
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM connection_history ORDER BY startedAt DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<HistoryEntity>>

    @Insert
    suspend fun insert(entry: HistoryEntity)

    @Query("DELETE FROM connection_history")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM connection_history")
    fun observeCount(): Flow<Int>
}

@Dao
interface LogDao {
    @Query("SELECT * FROM connection_logs ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<LogEntity>>

    @Insert
    suspend fun insert(entry: LogEntity)

    @Query("DELETE FROM connection_logs")
    suspend fun clear()

    @Query("SELECT * FROM connection_logs ORDER BY timestamp ASC")
    suspend fun getAll(): List<LogEntity>
}

@Dao
interface SubscriptionDao {
    @Query("SELECT * FROM subscriptions ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions")
    suspend fun getAll(): List<SubscriptionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteById(id: String)
}
