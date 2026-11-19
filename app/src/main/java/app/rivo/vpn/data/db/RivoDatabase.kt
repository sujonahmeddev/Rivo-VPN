package app.rivo.vpn.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConfigurationEntity::class,
        CollectionEntity::class,
        HistoryEntity::class,
        LogEntity::class,
        SubscriptionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class RivoDatabase : RoomDatabase() {
    abstract fun configurationDao(): ConfigurationDao
    abstract fun collectionDao(): CollectionDao
    abstract fun historyDao(): HistoryDao
    abstract fun logDao(): LogDao
    abstract fun subscriptionDao(): SubscriptionDao

    companion object {
        /** v1 → v2: additive only — creates the subscriptions table, keeps all user data. */
        val MIGRATION_1_2: androidx.room.migration.Migration = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `subscriptions` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`url` TEXT NOT NULL, " +
                        "`autoUpdate` INTEGER NOT NULL, " +
                        "`updateIntervalHours` INTEGER NOT NULL, " +
                        "`lastUpdatedAt` INTEGER, " +
                        "`configCount` INTEGER NOT NULL, " +
                        "`addedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
            }
        }
    }
}
