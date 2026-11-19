package app.rivo.vpn.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

/**
 * The canonical configuration record stored inside .rivo files and in the local database.
 * Passwords / private keys only ever exist in this plaintext form inside the encrypted
 * .rivo payload or in memory — they are encrypted at rest locally (see CredentialCipher).
 */
@Serializable
data class VpnConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val protocol: Protocol,
    val host: String,
    val port: Int,
    val username: String = "",
    val password: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long? = null,
    val favorite: Boolean = false,
    val comment: String = "",
    val collectionId: String? = null,
    /** Protocol-specific parameters (SNI, WS path/host, Reality public key, WireGuard keys, DNS, …) */
    val extras: Map<String, String> = emptyMap()
) {
    fun isExpired(now: Long = System.currentTimeMillis()): Boolean =
        expiresAt != null && now > expiresAt

    /** Endpoint shown in lists. Never includes credentials. */
    fun endpointSummary(): String = buildString {
        append(host)
        append(':')
        append(port)
        if (username.isNotBlank()) append("  ·  ").append(username)
    }
}
