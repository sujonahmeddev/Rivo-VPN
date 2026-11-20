package app.rivo.vpn.ui.navigation

object Routes {
    const val HOME = "home"
    const val CONFIGS = "configs"
    const val TOOLS = "tools"
    const val SETTINGS = "settings"
    const val CUSTOM = "custom"
    const val DEVICE_ACCESS = "device-access"
    const val LOGS = "logs"
    const val HISTORY = "history"
    const val COLLECTIONS = "collections"
    const val ABOUT = "about"
    const val QR = "qr"
    const val DNSTT_SSH = "dnstt-ssh"
    const val SUBSCRIPTIONS = "subscriptions"
    const val PER_APP = "per-app"
    const val SPLIT = "split-tunneling"
    const val COLLECTION_DETAIL = "collection/{collectionId}"
    const val EXPORT = "export/{target}"
    const val TOOL = "tool/{toolId}"

    val BOTTOM_ROUTES = setOf(HOME, CONFIGS, TOOLS, SETTINGS)

    /**
     * True for the four bottom-bar (tab) destinations. Tab destinations must
     * ALWAYS be entered through the single state-saving tab navigation policy
     * (see RivoApp.navigateBottom) — never via a plain navigate() push, which
     * breaks the tab back-stack invariant and was the root cause of the
     * "bottom navigation stops working after Profile → Settings" bug.
     */
    fun isTabRoute(route: String?): Boolean = route != null && route in BOTTOM_ROUTES

    fun collectionDetail(collectionId: String) = "collection/$collectionId"
    fun export(target: String) = "export/" + java.net.URLEncoder.encode(target, "UTF-8")
    fun tool(toolId: String) = "tool/$toolId"
}
