package app.rivo.vpn.service

/**
 * The ONE central application-routing implementation.
 *
 * Both the Per-App VPN screen and Smart Split Tunneling are views onto this
 * single model, persisted in the existing preferences (`perAppEnabled`,
 * `perAppMode`, `perAppPackages`). There is deliberately no second routing
 * system: every screen reads/writes these values and the VPN service resolves
 * them through [resolve] when it builds the TUN interface.
 *
 * Modes (spec phases 3 + 9):
 *  - [ALL_APPS]      — every app uses the tunnel (split tunneling off, or an
 *                      include-list that ended up empty: tunnelling nothing
 *                      would be a silent no-VPN, so we fall back loudly).
 *  - [SELECTED_ONLY] — only the selected apps use the tunnel
 *                      (VpnService.Builder.addAllowedApplication).
 *  - [EXCLUDED]      — selected apps bypass the tunnel
 *                      (VpnService.Builder.addDisallowedApplication).
 */
enum class RoutingMode { ALL_APPS, SELECTED_ONLY, EXCLUDED }

data class RoutingDecision(
    val mode: RoutingMode,
    /** Packages for addAllowedApplication (SELECTED_ONLY only). */
    val allowed: Set<String> = emptySet(),
    /** Packages for addDisallowedApplication (EXCLUDED, and own app in ALL_APPS). */
    val disallowed: Set<String> = emptySet(),
    /** Effective-mode note for UI/logging; explains fallbacks honestly. */
    val note: String
)

object PerAppRouting {

    /**
     * Resolves persisted preferences into a concrete TUN-builder decision.
     * Mirrors the behaviour the service shipped with — extracted so both UIs
     * and the service share exactly one implementation, unit-testable on JVM.
     *
     * Android note: the VPN app itself is never put on an allowed-list
     * (Android always excludes the VPN's own UID from its own tunnel), and in
     * ALL_APPS/EXCLUDED modes it is explicitly disallowed so the engines' own
     * sockets can never loop into the TUN.
     */
    fun resolve(
        enabled: Boolean,
        mode: String,
        selected: Set<String>,
        ownPackage: String
    ): RoutingDecision {
        val effective = selected - ownPackage
        val includeMode = mode == "include"
        return when {
            enabled && includeMode && effective.isNotEmpty() -> RoutingDecision(
                mode = RoutingMode.SELECTED_ONLY,
                allowed = effective,
                note = "Only ${effective.size} selected app(s) use the tunnel"
            )
            enabled && !includeMode && effective.isNotEmpty() -> RoutingDecision(
                mode = RoutingMode.EXCLUDED,
                disallowed = setOf(ownPackage) + effective,
                note = "${effective.size} selected app(s) bypass the tunnel"
            )
            enabled && includeMode -> RoutingDecision(
                mode = RoutingMode.ALL_APPS,
                disallowed = setOf(ownPackage),
                note = "Selected-apps mode with an empty selection — tunnelling all apps instead of none"
            )
            else -> RoutingDecision(
                mode = RoutingMode.ALL_APPS,
                disallowed = setOf(ownPackage),
                note = "All apps use the tunnel"
            )
        }
    }

    /** Human label for the persisted (enabled, mode) pair, for settings summaries. */
    fun modeLabel(enabled: Boolean, mode: String, selectedCount: Int): String = when {
        !enabled -> "All apps"
        mode == "include" -> "Selected apps only ($selectedCount)"
        else -> "Excluded apps ($selectedCount)"
    }
}
