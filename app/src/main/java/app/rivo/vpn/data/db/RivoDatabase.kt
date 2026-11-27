package app.rivo.vpn.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        ConfigurationEntity::class,
        CollectionEntity::class,
        HistoryEntity::class,
        LogEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class RivoDatabase : RoomDatabase() {
    abstract fun configurationDao(): ConfigurationDao
    abstract fun collectionDao(): CollectionDao
    abstract fun historyDao(): HistoryDao
    abstract fun logDao(): LogDao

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

        /**
         * v2 → v3: the subscription feature was removed together with every
         * non-DNSTT protocol (subscriptions delivered share-link configs for
         * protocols this app no longer ships). Drops only the subscriptions
         * table; configurations, collections, history and logs are untouched.
         * Legacy configuration rows naming removed protocols stay in the
         * configurations table but are filtered out on load
         * (see ConfigRepository.toDomain) — never silently relabelled.
         */
        val MIGRATION_2_3: androidx.room.migration.Migration = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `subscriptions`")
            }
        }
    }
}
