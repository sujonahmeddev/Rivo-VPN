package app.rivo.vpn.ui.imports

import android.content.Context
import app.rivo.vpn.core.fileformat.RivoContainer
import app.rivo.vpn.core.fileformat.RivoExportRequest
import app.rivo.vpn.core.fileformat.RivoImportResult
import app.rivo.vpn.core.fileformat.mergeImport
import app.rivo.vpn.core.model.VpnConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class ImportFailure {
    ACCESS_DENIED, BAD_PASSWORD, TAMPERED, INVALID_FILE, UNSUPPORTED_VERSION, EXPIRED, EMPTY, READ_ERROR, UNKNOWN
}

sealed interface ImportOutcome {
    data class Success(
        val imported: List<VpnConfig>,
        val duplicatesSkipped: List<VpnConfig>,
        val title: String,
        val expiresAt: Long?,
        val viaRecipient: Boolean,
        val viaPassword: Boolean
    ) : ImportOutcome

    data object PasswordRequired : ImportOutcome
    data class Failure(val kind: ImportFailure, val message: String) : ImportOutcome
}

object ImportProcessor {

    const val ACCESS_DENIED_MESSAGE = "Access Denied — This RIVO file is not authorized for this device."

    suspend fun readBytes(context: Context, pending: PendingImport): ByteArray? = withContext(Dispatchers.IO) {
        pending.bytes ?: pending.uri?.let { uri ->
            try {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (e: Exception) {
                null
            }
        }
    }

    /**
     * The import pipeline, in spec order: read header → validate format → resolve this
     * device's token → recipient authorization → expiry → integrity → decrypt → schema
     * validation → duplicate detection → save.
     */
    fun importBytes(
        bytes: ByteArray,
        deviceToken: String,
        password: String?,
        existing: List<VpnConfig>
    ): ImportOutcome {
        if (bytes.isEmpty()) return ImportOutcome.Failure(ImportFailure.EMPTY, "The selected file is empty")
        return when (val result = RivoContainer.read(bytes, deviceToken, password)) {
            RivoImportResult.PasswordRequired -> ImportOutcome.PasswordRequired
            RivoImportResult.AccessDenied -> ImportOutcome.Failure(ImportFailure.ACCESS_DENIED, ACCESS_DENIED_MESSAGE)
            RivoImportResult.BadPassword -> ImportOutcome.Failure(ImportFailure.BAD_PASSWORD, "Incorrect password — the file was not modified.")
            RivoImportResult.Tampered -> ImportOutcome.Failure(ImportFailure.TAMPERED, "This file failed its integrity check — it may have been modified or damaged. Import rejected.")
            RivoImportResult.InvalidFile -> ImportOutcome.Failure(ImportFailure.INVALID_FILE, "This is not a valid RIVO file (bad magic, structure or payload).")
            RivoImportResult.UnsupportedVersion -> ImportOutcome.Failure(ImportFailure.UNSUPPORTED_VERSION, "This .rivo file uses a newer format version than this build supports.")
            RivoImportResult.FileExpired -> ImportOutcome.Failure(ImportFailure.EXPIRED, "This .rivo file has expired and can no longer be imported.")
            is RivoImportResult.Success -> {
                val payload = result.payload
                if (payload.configurations.isEmpty()) {
                    return ImportOutcome.Failure(ImportFailure.EMPTY, "This RIVO file contains no configurations")
                }
                val merge = mergeImport(existing, payload.configurations, skipDuplicates = true)
                ImportOutcome.Success(
                    imported = merge.toInsert,
                    duplicatesSkipped = merge.duplicates,
                    title = payload.title,
                    expiresAt = payload.expiresAt,
                    viaRecipient = result.viaRecipient,
                    viaPassword = result.viaPassword
                )
            }
        }
    }

    fun buildExport(
        title: String,
        configurations: List<VpnConfig>,
        recipients: List<String>,
        password: String?,
        expiryDays: Int?,
        collectionName: String? = null
    ): ByteArray {
        val expiresAt = expiryDays?.takeIf { it > 0 }?.let { System.currentTimeMillis() + it * 86_400_000L }
        return RivoContainer.write(
            RivoExportRequest(
                title = title,
                configurations = configurations,
                recipients = recipients,
                password = password,
                expiresAt = expiresAt,
                collectionName = collectionName
            )
        )
    }
}
