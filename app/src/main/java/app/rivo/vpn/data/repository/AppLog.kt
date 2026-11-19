package app.rivo.vpn.data.repository

import app.rivo.vpn.core.security.CredentialCipher
import app.rivo.vpn.core.util.Redactor
import app.rivo.vpn.data.db.LogDao
import app.rivo.vpn.data.db.LogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow

/** Levels mirror android.util.Log ordering. */
enum class LogLevel { INFO, WARN, ERROR }

/**
 * App-wide structured logging. Everything passes through [Redactor] before it is
 * persisted or echoed — credentials never land in the log store.
 */
object AppLog {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var dao: LogDao? = null

    fun attach(logDao: LogDao) { dao = logDao }

    fun info(tag: String, message: String) = write(LogLevel.INFO, tag, message)
    fun warn(tag: String, message: String) = write(LogLevel.WARN, tag, message)
    fun error(tag: String, message: String) = write(LogLevel.ERROR, tag, message)

    private fun write(level: LogLevel, tag: String, rawMessage: String) {
        val message = Redactor.safe(rawMessage)
        // Mirror to logcat as well (redacted).
        android.util.Log.println(
            when (level) { LogLevel.INFO -> android.util.Log.INFO; LogLevel.WARN -> android.util.Log.WARN; LogLevel.ERROR -> android.util.Log.ERROR },
            tag, message
        )
        dao?.let { logDao ->
            scope.launch {
                try {
                    logDao.insert(LogEntity(timestamp = System.currentTimeMillis(), level = level.name, tag = tag, message = message))
                } catch (_: Exception) { /* logging must never crash the app */ }
            }
        }
    }

    fun observeRecent(limit: Int = 200): Flow<List<LogEntity>>? = dao?.observeRecent(limit)
}
