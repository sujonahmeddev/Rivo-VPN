package app.rivo.vpn.core.fileformat

import app.rivo.vpn.core.model.VpnConfig
import kotlinx.serialization.Serializable

/** Plaintext metadata stored unencrypted in the file header; bound to the payload via GCM AAD. */
@Serializable
data class RivoMetadata(
    val title: String = "RIVO backup",
    val createdAt: Long,
    val expiresAt: Long? = null,
    val configCount: Int = 0,
    val collectionName: String? = null,
    val appVersion: String = "1.0.0"
)

/** The encrypted payload — everything sensitive lives here, never in the header. */
@Serializable
data class RivoPayload(
    val schema: String = SCHEMA,
    val createdAt: Long,
    val expiresAt: Long? = null,
    val title: String = "RIVO backup",
    val configurations: List<VpnConfig> = emptyList()
) {
    companion object { const val SCHEMA = "rivo/1" }
}

@Serializable
data class RivoExportRequest(
    val title: String = "RIVO backup",
    val configurations: List<VpnConfig>,
    /** Normalized device access tokens of authorized recipients ("RIVO1-XXXX-…"). Empty = no recipient restriction. */
    val recipients: List<String> = emptyList(),
    /** Optional user password. Combined with recipients when both are set. */
    val password: String? = null,
    val expiresAt: Long? = null,
    val collectionName: String? = null
)
