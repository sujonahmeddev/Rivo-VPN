package app.rivo.vpn.ui.imports

import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow

data class PendingImport(
    val displayName: String,
    val uri: Uri? = null,
    val bytes: ByteArray? = null
)

/**
 * App-wide import work queue. Entry points (file manager VIEW intent, SAF picker,
 * share sheet, QR scanner, clipboard) enqueue imports; every import runs through the
 * same validation pipeline in ImportSheetHost, one at a time.
 */
object PendingImportBus {
    private val queue = ArrayDeque<PendingImport>()
    val current = MutableStateFlow<PendingImport?>(null)

    fun post(displayName: String, uri: Uri?) = enqueue(PendingImport(displayName, uri = uri))
    fun post(displayName: String, bytes: ByteArray) = enqueue(PendingImport(displayName, bytes = bytes))

    fun postAll(items: List<PendingImport>) {
        items.forEach(::enqueue)
    }

    private fun enqueue(item: PendingImport) {
        queue.addLast(item)
        pump()
    }

    private fun pump() {
        if (current.value == null) {
            current.value = queue.removeFirstOrNull()
        }
    }

    /** Called by the sheet when one import finishes or is cancelled: continue with the next queued file. */
    fun next() {
        current.value = null
        pump()
    }

    fun clear() {
        queue.clear()
        current.value = null
    }
}
