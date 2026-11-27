package app.rivo.vpn.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Snackbar
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.data.repository.AppLog
import app.rivo.vpn.ui.components.NewCollectionDialog
import app.rivo.vpn.ui.components.QuickActionsSheet
import app.rivo.vpn.ui.imports.ImportSheetHost
import app.rivo.vpn.ui.imports.PendingImportBus
import app.rivo.vpn.ui.navigation.RivoBottomBar
import app.rivo.vpn.ui.navigation.Routes
import app.rivo.vpn.ui.screens.about.AboutScreen
import app.rivo.vpn.ui.screens.collections.CollectionDetailScreen
import app.rivo.vpn.ui.screens.configs.ConfigsScreen
import app.rivo.vpn.ui.screens.deviceaccess.DeviceAccessScreen
import app.rivo.vpn.ui.screens.export.ExportScreen
import app.rivo.vpn.ui.screens.history.HistoryScreen
import app.rivo.vpn.ui.screens.home.HomeScreen
import app.rivo.vpn.ui.screens.logs.LogsScreen
import app.rivo.vpn.ui.screens.perapp.PerAppScreen
import app.rivo.vpn.ui.screens.settings.SettingsScreen
import app.rivo.vpn.ui.screens.tools.ToolsScreen
import app.rivo.vpn.ui.screens.tools.ToolDetailScreen
import app.rivo.vpn.ui.theme.RivoColors
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color

@Composable
fun RivoApp() {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var quickActionsVisible by remember { mutableStateOf(false) }
    var newCollectionVisible by remember { mutableStateOf(false) }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEachIndexed { index, uri ->
            val name = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
                }
            }.getOrNull() ?: "configuration.rivo"
            PendingImportBus.post(name, uri)
        }
        if (uris.size > 1) {
            scope.launch { snackbarHostState.showSnackbar("Importing ${uris.size} files…") }
        }
    }

    fun snackbar(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    /**
     * THE single navigation policy for bottom-bar (tab) destinations.
     *
     * Every entry into HOME / CONFIGS / TOOLS / SETTINGS goes through here —
     * the bottom bar itself AND in-screen shortcuts (e.g. the Home Profile
     * icon). Entering a tab destination with a plain navigate() push (the old
     * Profile behaviour) stacks it as a detail destination outside the
     * save/restore tab bookkeeping, which corrupts subsequent tab switching:
     * the bar appeared to stop working while Settings stayed on screen.
     *
     * Pattern (canonical Navigation Compose tab pattern): pop back to the
     * start destination saving each popped tab's state, never create a
     * duplicate of the tab on top, and restore the tab's saved state when
     * returning to it. The Android Back button therefore always lands on
     * HOME from any tab and exits from HOME, and each tab's state survives
     * tab switches and configuration changes via the saved-state registry.
     */
    fun navigateBottom(route: String) {
        require(Routes.isTabRoute(route)) { "navigateBottom is only for tab destinations: $route" }
        if (currentRoute == route) return // already there: no duplicate, no state churn
        navController.navigate(route) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun handleQuickAction(action: String) {
        quickActionsVisible = false
        when (action) {
            "import" -> importLauncher.launch(arrayOf("*/*"))
            "export" -> navController.navigate(Routes.export("all"))
            "collection" -> newCollectionVisible = true
            "dnstt" -> navController.navigate(Routes.DNSTT_SSH)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = RivoColors.Background,
            bottomBar = {
                if (Routes.isTabRoute(currentRoute)) {
                    RivoBottomBar(currentRoute = currentRoute, onNavigate = ::navigateBottom, onQuickActions = { quickActionsVisible = true })
                }
            },
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = RivoColors.PrimaryText,
                        contentColor = Color.White
                    )
                }
            }
        ) { padding ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.padding(padding)
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        onOpenConfigs = { navigateBottom(Routes.CONFIGS) },
                        onOpenLogs = { navController.navigate(Routes.LOGS) },
                        onOpenHistory = { navController.navigate(Routes.HISTORY) },
                        onOpenSettings = { navigateBottom(Routes.SETTINGS) },
                        onOpenNotifications = { navController.navigate(Routes.LOGS) }
                    )
                }
                composable(Routes.CONFIGS) {
                    ConfigsScreen(
                        onBack = null,
                        onOpenExport = { target -> navController.navigate(Routes.export(target)) },
                        onOpenCustom = { navController.navigate(Routes.DNSTT_SSH) },
                        onImport = { importLauncher.launch(arrayOf("*/*")) }
                    )
                }
                composable(Routes.TOOLS) { ToolsScreen(onOpenTool = { toolId -> navController.navigate(Routes.tool(toolId)) }) }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onOpenDeviceAccess = { navController.navigate(Routes.DEVICE_ACCESS) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                        onOpenLogs = { navController.navigate(Routes.LOGS) },
                        onOpenPerApp = { navController.navigate(Routes.PER_APP) },
                        onOpenSplitTunneling = { navController.navigate(Routes.SPLIT) },
                        onBackup = { navController.navigate(Routes.export("all")) },
                        onRestore = { importLauncher.launch(arrayOf("*/*")) },
                        onClearHistory = {}
                    )
                }
                composable(Routes.DEVICE_ACCESS) { DeviceAccessScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.LOGS) { LogsScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.HISTORY) { HistoryScreen(onBack = { navController.popBackStack() }) }
                composable(
                    Routes.COLLECTION_DETAIL,
                    arguments = listOf(navArgument("collectionId") { type = NavType.StringType })
                ) { entry ->
                    CollectionDetailScreen(
                        collectionId = entry.arguments?.getString("collectionId").orEmpty(),
                        onBack = { navController.popBackStack() },
                        onOpenExport = { target -> navController.navigate(Routes.export(target)) }
                    )
                }
                composable(Routes.ABOUT) { AboutScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.PER_APP) { PerAppScreen(onBack = { navController.popBackStack() }) }
                composable(Routes.SPLIT) {
                    app.rivo.vpn.ui.screens.split.SplitTunnelingScreen(
                        onBack = { navController.popBackStack() },
                        onOpenAppPicker = { navController.navigate(Routes.PER_APP) }
                    )
                }
                composable(Routes.DNSTT_SSH) {
                    app.rivo.vpn.ui.screens.dnstt.DnsttSshScreen(
                        onCancel = { navController.popBackStack() },
                        onSaved = {
                            navController.popBackStack()
                            snackbar("DNSTT + SSH configuration saved")
                        }
                    )
                }
                composable(
                    Routes.EXPORT,
                    arguments = listOf(navArgument("target") { type = NavType.StringType })
                ) { entry ->
                    ExportScreen(
                        target = runCatching { java.net.URLDecoder.decode(entry.arguments?.getString("target").orEmpty(), "UTF-8") }.getOrDefault("all").ifEmpty { "all" },
                        onBack = { navController.popBackStack() },
                        onExported = { fileName -> snackbar("Exported to $fileName") }
                    )
                }
                composable(
                    Routes.TOOL,
                    arguments = listOf(navArgument("toolId") { type = NavType.StringType })
                ) { entry ->
                    ToolDetailScreen(toolId = entry.arguments?.getString("toolId").orEmpty(), onBack = { navController.popBackStack() })
                }
            }
        }

        if (quickActionsVisible) {
            QuickActionsSheet(onDismiss = { quickActionsVisible = false }, onAction = ::handleQuickAction)
        }
        if (newCollectionVisible) {
            NewCollectionDialog(
                onDismiss = { newCollectionVisible = false },
                onCreate = { name, color ->
                    newCollectionVisible = false
                    scope.launch {
                        graph.collectionRepository.create(name, color)
                        snackbar("Collection “$name” created")
                    }
                }
            )
        }
        ImportSheetHost()
    }
}
