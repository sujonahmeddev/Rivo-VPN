package app.rivo.vpn.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "rivo_settings")

data class RivoSettings(
    val autoConnect: Boolean = false,
    val autoReconnect: Boolean = true,
    val dns: String = "1.1.1.1",
    val mtu: Int = 1500,
    val connectTimeoutSeconds: Int = 10,
    val language: String = "en",
    val animationsEnabled: Boolean = true,
    val hapticFeedback: Boolean = true,
    val notifyConnection: Boolean = true,
    val notifyTraffic: Boolean = false,
    val notifyError: Boolean = true,
    val exportPasswordProtection: Boolean = false,
    val exportExpiryDays: Int = 0,     // 0 = no default expiry
    val activeConfigId: String? = null,
    val perAppEnabled: Boolean = false,
    val perAppMode: String = "exclude",   // "exclude" = selected apps bypass the tunnel; "include" = only selected apps use it
    val perAppPackages: Set<String> = emptySet(),
    val themeDynamicColor: Boolean = false,
    // Kill switch: when a live session dies unexpectedly, hold a blocking TUN
    // (traffic blackholed) instead of letting traffic leave unprotected.
    // This is an app-level blockade, NOT Android Always-on VPN lockdown mode.
    val killSwitchEnabled: Boolean = false,
    // Auto-connect rules (evaluated by AutoConnectRules when networks appear)
    val autoConnectWifi: Boolean = false,
    val autoConnectMobile: Boolean = false,
    val autoConnectSsids: Set<String> = emptySet()  // empty = any Wi-Fi (when wifi rule is on)
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val AUTO_CONNECT = booleanPreferencesKey("auto_connect")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val DNS = stringPreferencesKey("dns")
        val MTU = intPreferencesKey("mtu")
        val TIMEOUT = intPreferencesKey("connect_timeout_seconds")
        val LANGUAGE = stringPreferencesKey("language")
        val ANIMATIONS = booleanPreferencesKey("animations_enabled")
        val HAPTICS = booleanPreferencesKey("haptic_feedback")
        val NOTIFY_CONNECTION = booleanPreferencesKey("notify_connection")
        val NOTIFY_TRAFFIC = booleanPreferencesKey("notify_traffic")
        val NOTIFY_ERROR = booleanPreferencesKey("notify_error")
        val EXPORT_PASSWORD = booleanPreferencesKey("export_password_protection")
        val EXPORT_EXPIRY_DAYS = intPreferencesKey("export_expiry_days")
        val ACTIVE_CONFIG = stringPreferencesKey("active_config_id")
        val PER_APP_ENABLED = booleanPreferencesKey("per_app_enabled")
        val PER_APP_MODE = stringPreferencesKey("per_app_mode")
        val PER_APP_PACKAGES = stringSetPreferencesKey("per_app_packages")
        val KILL_SWITCH = booleanPreferencesKey("kill_switch_enabled")
        val AC_WIFI = booleanPreferencesKey("auto_connect_wifi")
        val AC_MOBILE = booleanPreferencesKey("auto_connect_mobile")
        val AC_SSIDS = stringSetPreferencesKey("auto_connect_ssids")
    }

    val settings: Flow<RivoSettings> = context.dataStore.data.map { p ->
        RivoSettings(
            autoConnect = p[Keys.AUTO_CONNECT] ?: false,
            autoReconnect = p[Keys.AUTO_RECONNECT] ?: true,
            dns = p[Keys.DNS] ?: "1.1.1.1",
            mtu = p[Keys.MTU] ?: 1500,
            connectTimeoutSeconds = p[Keys.TIMEOUT] ?: 10,
            language = p[Keys.LANGUAGE] ?: "en",
            animationsEnabled = p[Keys.ANIMATIONS] ?: true,
            hapticFeedback = p[Keys.HAPTICS] ?: true,
            notifyConnection = p[Keys.NOTIFY_CONNECTION] ?: true,
            notifyTraffic = p[Keys.NOTIFY_TRAFFIC] ?: false,
            notifyError = p[Keys.NOTIFY_ERROR] ?: true,
            exportPasswordProtection = p[Keys.EXPORT_PASSWORD] ?: false,
            exportExpiryDays = p[Keys.EXPORT_EXPIRY_DAYS] ?: 0,
            activeConfigId = p[Keys.ACTIVE_CONFIG]?.takeIf { it.isNotBlank() },
            perAppEnabled = p[Keys.PER_APP_ENABLED] ?: false,
            perAppMode = p[Keys.PER_APP_MODE] ?: "exclude",
            perAppPackages = p[Keys.PER_APP_PACKAGES] ?: emptySet(),
            killSwitchEnabled = p[Keys.KILL_SWITCH] ?: false,
            autoConnectWifi = p[Keys.AC_WIFI] ?: false,
            autoConnectMobile = p[Keys.AC_MOBILE] ?: false,
            autoConnectSsids = p[Keys.AC_SSIDS] ?: emptySet()
        )
    }

    suspend fun setAutoConnect(value: Boolean) = update { it[Keys.AUTO_CONNECT] = value }
    suspend fun setAutoReconnect(value: Boolean) = update { it[Keys.AUTO_RECONNECT] = value }
    suspend fun setDns(value: String) = update { it[Keys.DNS] = value.trim() }
    suspend fun setMtu(value: Int) = update { it[Keys.MTU] = value.coerceIn(576, 9000) }
    suspend fun setConnectTimeoutSeconds(value: Int) = update { it[Keys.TIMEOUT] = value.coerceIn(3, 120) }
    suspend fun setLanguage(value: String) = update { it[Keys.LANGUAGE] = value }
    suspend fun setAnimationsEnabled(value: Boolean) = update { it[Keys.ANIMATIONS] = value }
    suspend fun setHapticFeedback(value: Boolean) = update { it[Keys.HAPTICS] = value }
    suspend fun setNotifyConnection(value: Boolean) = update { it[Keys.NOTIFY_CONNECTION] = value }
    suspend fun setNotifyTraffic(value: Boolean) = update { it[Keys.NOTIFY_TRAFFIC] = value }
    suspend fun setNotifyError(value: Boolean) = update { it[Keys.NOTIFY_ERROR] = value }
    suspend fun setExportPasswordProtection(value: Boolean) = update { it[Keys.EXPORT_PASSWORD] = value }
    suspend fun setExportExpiryDays(value: Int) = update { it[Keys.EXPORT_EXPIRY_DAYS] = value.coerceAtLeast(0) }
    suspend fun setActiveConfigId(value: String?) = update { it[Keys.ACTIVE_CONFIG] = value ?: "" }
    suspend fun setPerAppEnabled(value: Boolean) = update { it[Keys.PER_APP_ENABLED] = value }
    suspend fun setPerAppMode(value: String) = update { it[Keys.PER_APP_MODE] = if (value == "include") "include" else "exclude" }
    suspend fun setPerAppPackages(value: Set<String>) = update { it[Keys.PER_APP_PACKAGES] = value }
    suspend fun togglePerAppPackage(packageName: String, selected: Boolean) = update {
        val current = it[Keys.PER_APP_PACKAGES] ?: emptySet()
        it[Keys.PER_APP_PACKAGES] = if (selected) current + packageName else current - packageName
    }
    suspend fun setKillSwitchEnabled(value: Boolean) = update { it[Keys.KILL_SWITCH] = value }
    suspend fun setAutoConnectWifi(value: Boolean) = update { it[Keys.AC_WIFI] = value }
    suspend fun setAutoConnectMobile(value: Boolean) = update { it[Keys.AC_MOBILE] = value }
    suspend fun setAutoConnectSsids(value: Set<String>) = update { it[Keys.AC_SSIDS] = value.map { s -> s.trim() }.filter { s -> s.isNotEmpty() }.toSet() }

    private suspend fun update(block: suspend (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }
}
