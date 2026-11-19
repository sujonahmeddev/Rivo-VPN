package app.rivo.vpn.core.security

import android.content.Context
import android.provider.Settings

/**
 * Reads the per-install device seed. Kept tiny and isolated so the rest of the
 * token system stays pure and unit-testable.
 *
 * NOTE: ANDROID_ID is used here only as a stable per-device, per-user,
 * per-app-signing-key identifier. It is explicitly NOT a hardware identity and is
 * documented as such in README.md.
 */
class AndroidDeviceIdentity(private val context: Context) {
    fun seed(): String {
        val id = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        return id?.takeIf { it.isNotBlank() } ?: FALLBACK_SEED
    }

    fun deviceAccessToken(): String = DeviceTokenCodec.tokenFromSeed(seed())

    companion object {
        // Used only when the platform returns no ANDROID_ID (extremely rare). The token
        // remains deterministic for the install lifetime because it is persisted nowhere
        // else; users on such devices are advised in the Device Access screen.
        private const val FALLBACK_SEED = "rivo-device-seed-unavailable"
    }
}
