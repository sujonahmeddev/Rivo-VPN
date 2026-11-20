package app.rivo.vpn.ui.screens.about

import android.content.Context

/**
 * Single source of truth for About-page identity data.
 *
 * Version values are ALWAYS read from the installed package metadata — never
 * hardcoded — so the About page and Settings can only ever show the version
 * that is actually running. Telegram destinations live here (and only here)
 * so tests can pin the mapping; the UI shows labels and icons, never raw URLs.
 */
object AboutInfo {
    const val APP_NAME = "Rivo VPN"
    const val DEVELOPER = "sujonahmeddev"
    const val REPOSITORY_URL = "https://github.com/sujonahmeddev/Rivo-VPN"
    const val ISSUES_URL = "https://github.com/sujonahmeddev/Rivo-VPN/issues"

    /** Telegram channel destination (opened by the "Telegram Channel" button). */
    const val TELEGRAM_CHANNEL_URL = "https://t.me/ItsRivo"

    /** Personal Telegram destination (opened by the "Contact Developer" button). */
    const val TELEGRAM_CONTACT_URL = "https://t.me/RivoDev"

    /**
     * No official hosted privacy policy exists yet. The About page must say so
     * and show the local privacy summary instead of inventing a URL.
     */
    val PRIVACY_POLICY_URL: String? = null

    /** Same for terms: no approved hosted document exists yet. */
    val TERMS_URL: String? = null

    /** Actual third-party components shipped in this build, with their licenses. */
    val LICENSES: List<Pair<String, String>> = listOf(
        "Kotlin & Jetpack Compose (AndroidX)" to "Apache License 2.0",
        "Xray-core via AndroidLibXrayLite (libv2ray.aar, pinned + SHA-256 verified)" to "MPL-2.0 (core) / MIT (packaging)",
        "dnstt (source-built client, pinned commit)" to "CC0-1.0 / public domain",
        "JSch 0.1.55 (SSH engine)" to "BSD-style license",
        "ZXing core 3.5.3 (QR encode/decode)" to "Apache License 2.0",
        "kotlinx.coroutines / kotlinx.serialization" to "Apache License 2.0",
        "Room / DataStore / WorkManager (AndroidX)" to "Apache License 2.0"
    )

    /** Protocols with a real bundled engine in this build. */
    val BUNDLED_PROTOCOLS: List<String> = listOf(
        "VMess", "VLESS", "Trojan", "Shadowsocks", "Shadowsocks 2022",
        "WireGuard (via Xray-core)", "Xray JSON (RAW)", "SSH", "SSH + SSL/TLS",
        "SSH + WebSocket", "DNSTT + SSH", "HTTP Proxy", "SOCKS4 / SOCKS5"
    )

    /** Managed and validated, but no engine is bundled — connecting fails honestly. */
    val VALIDATION_ONLY_PROTOCOLS: List<String> = listOf(
        "ShadowsocksR", "Hysteria2", "OpenVPN", "SlowDNS", "SSL/TLS (raw)"
    )
}

/** Installed versionName from PackageManager ("unknown" if unreadable — never faked). */
fun appVersionName(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
} catch (e: Exception) {
    "unknown"
}

/** Installed versionCode from PackageManager (-1 if unreadable). */
fun appVersionCode(context: Context): Long = try {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    @Suppress("DEPRECATION")
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) info.longVersionCode else info.versionCode.toLong()
} catch (e: Exception) {
    -1L
}
