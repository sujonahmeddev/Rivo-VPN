package app.rivo.vpn

import android.content.Context
import androidx.room.Room
import app.rivo.vpn.core.security.AndroidDeviceIdentity
import app.rivo.vpn.core.security.CredentialCipher
import app.rivo.vpn.data.db.RivoDatabase
import app.rivo.vpn.data.prefs.PreferencesManager
import app.rivo.vpn.data.repository.AppLog
import app.rivo.vpn.data.repository.CollectionRepository
import app.rivo.vpn.data.repository.ConfigRepository
import app.rivo.vpn.data.repository.HistoryRepository
import app.rivo.vpn.data.repository.SubscriptionRepository
import app.rivo.vpn.data.repository.LogsRepository

/**
 * Manual service locator. RIVO is intentionally dependency-injection lightweight:
 * a single graph constructed once in [RivoApplication] — easier to audit, zero codegen
 * magic, nothing hidden. All repositories are process-wide singletons.
 */
class AppGraph(context: Context) {
    val appContext: Context = context.applicationContext

    val database: RivoDatabase = Room.databaseBuilder(appContext, RivoDatabase::class.java, "rivo.db")
        .addMigrations(RivoDatabase.MIGRATION_1_2)
        .fallbackToDestructiveMigration() // last resort only for installs older than v1
        .build()

    private val deviceIdentity = AndroidDeviceIdentity(appContext)
    val deviceToken: String get() = deviceIdentity.deviceAccessToken()
    val deviceSeed: String get() = deviceIdentity.seed()

    private val credentialCipher: CredentialCipher = CredentialCipher.fromSeed(deviceIdentity.seed())

    val configRepository = ConfigRepository(database.configurationDao(), credentialCipher)
    val collectionRepository = CollectionRepository(database.collectionDao())
    val historyRepository = HistoryRepository(database.historyDao())
    val logsRepository = LogsRepository(database.logDao())
    val subscriptionRepository = SubscriptionRepository(database.subscriptionDao(), configRepository)
    val preferences = PreferencesManager(appContext)

    init {
        AppLog.attach(database.logDao())
    }
}
