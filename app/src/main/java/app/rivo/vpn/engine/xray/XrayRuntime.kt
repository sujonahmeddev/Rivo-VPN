package app.rivo.vpn.engine.xray

import android.content.Context
import app.rivo.vpn.core.security.AndroidDeviceIdentity
import app.rivo.vpn.data.repository.AppLog
import java.io.File
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Process-wide wrapper around the gomobile-bound Xray-core (libv2ray.aar, pinned to the
 * official 2dust/AndroidLibXrayLite v26.11.9 release and verified by SHA-256 in CI).
 *
 * The native library is loaded lazily and guarded: if the .so cannot be loaded (wrong ABI,
 * corrupted download), every call throws IllegalStateException with an explicit message —
 * connect() then fails honestly instead of crashing the VPN service.
 */
object XrayRuntime {

    private val initialized = AtomicBoolean(false)

    @Volatile private var applicationContext: Context? = null

    /** Called once from RivoApplication.onCreate with the application context. */
    fun attach(context: Context) {
        applicationContext = context.applicationContext
    }

    @Synchronized
    fun ensureInitialized() {
        if (initialized.get()) return
        val context = applicationContext
            ?: throw IllegalStateException("XrayRuntime.attach(applicationContext) was not called")
        try {
            go.Seq.setContext(context)
            // xray writes no .dat files in this build (no geoip/geosite rules are generated),
            // but the asset path must exist if a RAW config references one.
            val assetDir = File(context.filesDir, "xray-assets").apply { mkdirs() }
            val deviceKey = runCatching { AndroidDeviceIdentity(context).seed() }.getOrDefault("rivo-xray-seed")
            libv2ray.Libv2ray.initCoreEnv(assetDir.absolutePath, deviceKey)
            initialized.set(true)
            AppLog.info("XrayRuntime", libv2ray.Libv2ray.checkVersionX())
        } catch (t: Throwable) {
            // Native library missing/broken — keep everything honest from here on.
            throw IllegalStateException(
                "The bundled Xray-core native library could not be initialized (${t.javaClass.simpleName}: ${t.message}). " +
                    "The engine is not usable in this installation.", t
            )
        }
    }

    fun version(): String = try {
        ensureInitialized()
        libv2ray.Libv2ray.checkVersionX()
    } catch (t: Throwable) {
        "unavailable (${t.message})"
    }

    /** Find a free high port for the local SOCKS inbound (closed before xray rebinds it). */
    fun findFreePort(): Int = ServerSocket(0).use { it.localPort }
}
