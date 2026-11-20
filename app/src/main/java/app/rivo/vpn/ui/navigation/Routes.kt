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

    fun collectionDetail(collectionId: String) = "collection/$collectionId"
    fun export(target: String) = "export/" + java.net.URLEncoder.encode(target, "UTF-8")
    fun tool(toolId: String) = "tool/$toolId"
}
