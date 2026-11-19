package app.rivo.vpn.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConfigurationEntity::class,
        CollectionEntity::class,
        HistoryEntity::class,
        LogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RivoDatabase : RoomDatabase() {
    abstract fun configurationDao(): ConfigurationDao
    abstract fun collectionDao(): CollectionDao
    abstract fun historyDao(): HistoryDao
    abstract fun logDao(): LogDao
}
