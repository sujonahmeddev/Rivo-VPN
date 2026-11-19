package app.rivo.vpn.engine.dnstt

import android.content.Context
import android.os.Build
import app.rivo.vpn.data.repository.AppLog
import java.io.File
import java.net.ServerSocket

/**
 * Locates the source-built dnstt tunnel client that ships inside the APK.
 *
 * Provenance (see docs/ENGINES.md and docs/licenses/dnstt-COPYING):
 *   - upstream: David Fifield's dnstt (public domain / CC0, www.bamsoftware.com/software/dnstt/)
 *   - build:    CI compiles github.com/samanajd2/dnstt @ b2e9bbc2d95a91a265dc43191c673085243040ce
 *               from a checksum-verified source tarball (sha256 bfaf9199…3754) with Go
 *               (CGO_ENABLED=0, GOOS=android) for arm64-v8a, armeabi-v7a and x86_64.
 *   - packaged: as libdnsttclient.so in jniLibs — Android unpacks native libs to a directory
 *               that is executable on the SELinux domains used by app processes, which is the
 *               only reliable place an app can execute a binary from.
 *
 * No prebuilt/third-party binaries are downloaded — every byte is compiled from the pinned
 * source at build time.
 */
object DnsttRuntime {

    private const val BINARY_NAME = "libdnsttclient.so"

    @Volatile private var nativeDir: String? = null
    @Volatile private var abi: String = "unknown"

    /** Called once from RivoApplication.onCreate with the application context. */
    fun attach(context: Context) {
        nativeDir = context.applicationInfo.nativeLibraryDir
        abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"
    }

    fun supportedAbis(): List<String> = listOf("arm64-v8a", "armeabi-v7a", "x86_64")

    /** Absolute path of the bundled client, or null when this ABI has no payload. */
    fun binaryPath(): String? {
        val dir = nativeDir ?: return null
        return File(dir, BINARY_NAME).takeIf { it.exists() && it.canExecute() }?.absolutePath
    }

    fun isAvailable(): Boolean = binaryPath() != null

    fun missingReason(): String =
        "The dnstt tunnel client is not bundled for this device (primary ABI: $abi; bundled: ${supportedAbis().joinToString()}). " +
            "Rebuild the app from CI so the source-built client is packaged for this ABI."

    /** Find a free high port for the local TCP listener (closed before dnstt rebinds it). */
    fun findFreePort(): Int = ServerSocket(0).use { it.localPort }

    fun logBinaryState() {
        val path = binaryPath()
        if (path != null) AppLog.info("DnsttRuntime", "dnstt client available at $path")
        else AppLog.warn("DnsttRuntime", missingReason())
    }
}
