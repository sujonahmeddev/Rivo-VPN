package app.rivo.vpn.core.fileformat

/** Result of reading a .rivo container. */
sealed interface RivoImportResult {
    data class Success(
        val payload: RivoPayload,
        val metadata: RivoMetadata,
        val viaRecipient: Boolean,
        val viaPassword: Boolean
    ) : RivoImportResult

    /** File requires a password and none (or an empty one) was supplied. */
    data object PasswordRequired : RivoImportResult

    /** Recipient-restricted file; this device's access token is not in the authorization list. */
    data object AccessDenied : RivoImportResult

    data object BadPassword : RivoImportResult

    /** Authentication tag mismatch anywhere — file was modified or is corrupt. */
    data object Tampered : RivoImportResult

    /** Magic/structure/JSON did not parse. Not a RIVO-1 file (or badly truncated). */
    data object InvalidFile : RivoImportResult

    /** Container or payload schema is a newer/older format this build cannot read. */
    data object UnsupportedVersion : RivoImportResult

    data object FileExpired : RivoImportResult
}

/** Lightweight structural inspection used before asking for passwords. */
sealed interface RivoInspection {
    data class Ok(val metadata: RivoMetadata) : RivoInspection
    data object Invalid : RivoInspection
}
