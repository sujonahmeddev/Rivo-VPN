package app.rivo.vpn.service

import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.core.model.ConnectionStatus
import app.rivo.vpn.core.model.SessionResult
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.data.repository.AppLog
import app.rivo.vpn.engine.EngineFactory
import app.rivo.vpn.engine.TunnelEngine
import app.rivo.vpn.net.relay.RelayStats
import app.rivo.vpn.net.relay.RivoTunRelay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.InetSocketAddress
import java.net.Socket

class RivoVpnService : VpnService() {

    companion object {
        const val ACTION_CONNECT = "app.rivo.vpn.action.CONNECT"
        const val ACTION_DISCONNECT = "app.rivo.vpn.action.DISCONNECT"
        const val EXTRA_CONFIG_ID = "config_id"

        @Volatile
        var instance: RivoVpnService? = null
            private set
    }

    private val serviceScope = kotlinx.coroutines.CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile private var relay: RivoTunRelay? = null
    private val relayStats = RelayStats()
    @Volatile private var engine: TunnelEngine? = null
    @Volatile private var vpnInterface: ParcelFileDescriptor? = null
    @Volatile private var currentConfig: VpnConfig? = null
    @Volatile private var sessionStartedAt: Long = 0L
    @Volatile private var reconnectAttempt = 0
    @Volatile private var intentionallyStopped = false
    /** True while [vpnInterface] is a kill-switch blockade TUN (no relay attached). */
    @Volatile private var blockadeActive = false
    private var statsTicker: Job? = null
    private var reconnectJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val graph get() = (application as RivoApplication).graph

    override fun onCreate() {
        super.onCreate()
        instance = this
        RivoNotifications.ensureChannel(this)
        registerNetworkCallback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CONNECT -> {
                val configId = intent.getStringExtra(EXTRA_CONFIG_ID)
                startForeground(
                    RivoNotifications.NOTIFICATION_ID,
                    RivoNotifications.build(this, "Rivo VPN", "Connecting…")
                )
                if (configId != null) connect(configId)
                else {
                    failAndStop("No configuration selected")
                }
            }
            ACTION_DISCONNECT -> {
                intentionallyStopped = true
                disconnectAndStop(SessionResult.STOPPED)
            }
            else -> {
                if (VpnState.status.value == ConnectionStatus.DISCONNECTED) stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    // ------------------------------------------------------------ connect

    private fun connect(configId: String, isReconnect: Boolean = false) {
        reconnectJob = serviceScope.launch {
            intentionallyStopped = false
            // A new connection attempt releases any kill-switch blockade TUN first.
            if (blockadeActive) {
                try { vpnInterface?.close() } catch (_: Exception) {}
                vpnInterface = null
                blockadeActive = false
                AppLog.info("VpnService", "Kill-switch blockade released for a new connection attempt")
            }
            VpnState.status.value = if (isReconnect) ConnectionStatus.RECONNECTING else ConnectionStatus.CONNECTING
            VpnState.errorMessage.value = null
            VpnState.publicIp.value = null
            VpnState.pingMs.value = null

            val config = graph.configRepository.getById(configId)
            if (config == null) {
                failAndStop("Configuration not found")
                return@launch
            }
            val settings = graph.preferences.settings.first()

            // 1) Build + validate the engine
            val newEngine = EngineFactory.create(config.protocol) { socket -> protect(socket) }
            engine = newEngine
            val validation = newEngine.validateConfiguration(config)
            if (!validation.valid) {
                failAndStop("Invalid configuration: ${validation.errors.joinToString("; ")}")
                return@launch
            }

            // 2) Establish the TUN interface BEFORE the engine opens any socket.
            //
            // Root cause of the recurring "Could not exclude engine socket from the
            // VPN interface (protect failed)" error: the engine used to be connected
            // first, so every VpnService.protect() call ran while no VPN interface
            // existed yet. protect() is only meaningful against an established VPN,
            // and on several Android builds it returns false in that state — which
            // aborted every connection before it started. With the TUN established
            // first, protect() marks engine sockets to bypass an interface that
            // actually exists. If the engine then fails, the TUN is torn down again
            // below; nothing is left half-open.
            val pfd = establishTun(settings)
            if (pfd == null) {
                newEngine.disconnect()
                failAndStop("Could not create the VPN interface — is the VPN permission granted?")
                return@launch
            }
            vpnInterface = pfd
            relayStats.reset()

            // 3) Establish + authenticate the tunnel session (sockets now protected
            //    against the live TUN; failures close the TUN again via failAndStop).
            updateNotification("Connecting to ${config.name}…")
            val timeoutMs = (settings.connectTimeoutSeconds + 15L) * 1000L
            val result = withTimeoutOrNull(timeoutMs) { newEngine.connect(config) }
            if (result == null) {
                failAndStop("Connection to ${config.host} timed out")
                return@launch
            }
            if (!result.success) {
                failAndStop(result.error ?: "Engine failed to connect")
                return@launch
            }

            val newRelay = RivoTunRelay(
                tunInterface = pfd,
                engine = newEngine,
                dnsServer = settings.dns,
                stats = relayStats,
                protectSocket = { socket -> protect(socket) },
                protectDatagramSocket = { datagram -> protect(datagram) }
            )
            relay = newRelay
            newRelay.start()

            // 4) Live state
            currentConfig = config
            sessionStartedAt = System.currentTimeMillis()
            reconnectAttempt = 0
            VpnState.status.value = ConnectionStatus.CONNECTED
            VpnState.activeConfigId.value = config.id
            VpnState.activeConfigName.value = config.name
            VpnState.activeHost.value = "${config.host}:${config.port}"
            VpnState.activeProtocol.value = config.protocol
            VpnState.sessionStartedAt.value = sessionStartedAt
            VpnState.resetCounters()
            VpnState.pingMs.value = result.latencyMs

            graph.configRepository.markConnected(config.id)
            graph.preferences.setActiveConfigId(config.id)
            AppLog.info("VpnService", "Connected to ${config.name} (${config.protocol.label}) via ${config.host}:${config.port}")

            startStatsTicker()
            measurePingAsync(config)
            updateNotification("Connected to ${config.name}")
        }
    }

    private fun establishTun(settings: app.rivo.vpn.data.prefs.RivoSettings): ParcelFileDescriptor? {
        return try {
            val mtu = settings.mtu.coerceIn(576, 9000)
            val dns = settings.dns
            val builder = Builder()
                .setSession("Rivo VPN")
                .setMtu(mtu)
                .addAddress("10.77.0.2", 32)
                .addRoute("0.0.0.0", 0)
                .setBlocking(true)

            // Per-app routing — resolved through the ONE central implementation
            // (PerAppRouting) shared by the Per-App screen and Smart Split
            // Tunneling. Android forbids mixing allowed/disallowed lists within
            // one session; the resolver already accounts for that.
            val routing = PerAppRouting.resolve(
                enabled = settings.perAppEnabled,
                mode = settings.perAppMode,
                selected = settings.perAppPackages,
                ownPackage = packageName
            )
            routing.allowed.forEach { pkg -> try { builder.addAllowedApplication(pkg) } catch (_: Exception) {} }
            routing.disallowed.forEach { pkg -> try { builder.addDisallowedApplication(pkg) } catch (_: Exception) {} }
            if (routing.mode == RoutingMode.ALL_APPS && settings.perAppEnabled) {
                AppLog.warn("VpnService", "Per-app routing: ${routing.note}")
            } else {
                AppLog.info("VpnService", "Per-app routing: ${routing.note}")
            }

            val resolverIp = dns.trim().takeIf { it.isNotEmpty() } ?: "1.1.1.1"
            try {
                builder.addDnsServer(resolverIp)
            } catch (e: Exception) {
                builder.addDnsServer("1.1.1.1")
            }
            builder.establish()
        } catch (e: Exception) {
            AppLog.error("VpnService", "establish() failed: ${e.message}")
            null
        }
    }

    private fun measurePingAsync(config: VpnConfig) {
        serviceScope.launch {
            val latency = measureTcpLatency(config.host, config.port, 3000)
            VpnState.pingMs.value = latency
        }
    }

    /** TCP-connect latency to the tunnel endpoint (protected, outside the TUN). */
    private suspend fun measureTcpLatency(host: String, port: Int, timeoutMs: Int): Long? = withContext(Dispatchers.IO) {
        try {
            val start = SystemClock.elapsedRealtime()
            val socket = Socket()
            if (!protect(socket)) {
                // Never measure through the TUN itself: an unprotected socket would be
                // routed into our own relay and report meaningless (or looping) latency.
                runCatching { socket.close() }
                return@withContext null
            }
            socket.connect(InetSocketAddress(host, port), timeoutMs)
            val rtt = SystemClock.elapsedRealtime() - start
            runCatching { socket.close() }
            rtt
        } catch (e: Exception) {
            null
        }
    }

    // ------------------------------------------------------------ stats

    private fun startStatsTicker() {
        statsTicker?.cancel()
        statsTicker = serviceScope.launch {
            var tick = 0
            while (true) {
                delay(1000)
                val r = relay ?: break
                VpnState.updateCounters(
                    r.stats.bytesDown.get(), r.stats.bytesUp.get(),
                    r.stats.packetsDown.get(), r.stats.packetsUp.get()
                )
                tick++
                if (tick % 30 == 0) r.reapIdleFlows()
            }
        }
    }

    // ------------------------------------------------------------ disconnect

    private fun disconnectAndStop(result: SessionResult) {
        serviceScope.launch {
            blockadeActive = false // explicit disconnect always releases the kill-switch blockade
            VpnState.status.value = ConnectionStatus.DISCONNECTING
            reconnectJob?.cancel()
            reconnectJob = null
            val config = currentConfig
            val startedAt = sessionStartedAt
            statsTicker?.cancelAndJoin()
            statsTicker = null

            relay?.stop()
            relay = null
            try { vpnInterface?.close() } catch (_: Exception) {}
            vpnInterface = null

            val eng = engine
            engine = null
            try { eng?.let { withTimeoutOrNull(2000) { it.disconnect() }; it.cleanup() } } catch (_: Exception) {}

            if (config != null && startedAt > 0) {
                val durationSec = (System.currentTimeMillis() - startedAt) / 1000
                graph.historyRepository.record(
                    configId = config.id,
                    configName = config.name,
                    protocol = config.protocol.label,
                    host = "${config.host}:${config.port}",
                    startedAt = startedAt,
                    durationSeconds = durationSec,
                    bytesUp = relayStats.bytesUp.get(),
                    bytesDown = relayStats.bytesDown.get(),
                    result = result
                )
                AppLog.info(
                    "VpnService",
                    "Session ended: ${config.name}, duration=${durationSec}s, " +
                        "down=${relayStats.bytesDown.get()}B, up=${relayStats.bytesUp.get()}B, result=$result"
                )
            }

            currentConfig = null
            sessionStartedAt = 0L
            VpnState.status.value = ConnectionStatus.DISCONNECTED
            VpnState.sessionStartedAt.value = null
            VpnState.speedDown.value = 0
            VpnState.speedUp.value = 0
            VpnState.publicIp.value = null

            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun failAndStop(message: String) {
        serviceScope.launch {
            // Kill switch: if a LIVE session just died unexpectedly and the
            // switch is armed, do not let traffic fall back to the open
            // network — hold a blocking TUN instead (see KillSwitch.kt).
            val hadLiveSession = sessionStartedAt > 0L && currentConfig != null
            val settings = runCatching { graph.preferences.settings.first() }.getOrNull()

            statsTicker?.cancelAndJoin()
            statsTicker = null
            relay?.stop()
            relay = null
            try { vpnInterface?.close() } catch (_: Exception) {}
            vpnInterface = null
            val eng = engine
            engine = null
            try { eng?.let { withTimeoutOrNull(1500) { it.disconnect() }; it.cleanup() } } catch (_: Exception) {}

            if (settings != null && hadLiveSession &&
                KillSwitch.shouldBlock(settings.killSwitchEnabled, intentionallyStopped)
            ) {
                // establishTun applies per-app routing as well, so apps that
                // bypassed the tunnel keep bypassing; only tunnel traffic is held.
                val pfd = establishTun(settings)
                if (pfd != null) {
                    vpnInterface = pfd
                    blockadeActive = true
                    currentConfig = null
                    sessionStartedAt = 0L
                    val routing = PerAppRouting.resolve(
                        settings.perAppEnabled, settings.perAppMode, settings.perAppPackages, packageName
                    )
                    VpnState.status.value = ConnectionStatus.BLOCKED
                    VpnState.errorMessage.value = message
                    VpnState.sessionStartedAt.value = null
                    VpnState.speedDown.value = 0
                    VpnState.speedUp.value = 0
                    val text = KillSwitch.blockadeDescription(routing.mode)
                    AppLog.error("VpnService", "Connection failed: $message — $text")
                    runCatching {
                        startForeground(
                            RivoNotifications.NOTIFICATION_ID,
                            RivoNotifications.build(this@RivoVpnService, "Rivo VPN — kill switch", text)
                        )
                    }
                    return@launch // service stays alive, holding the blockade
                }
                AppLog.warn("VpnService", "Kill switch armed but the blocking interface could not be created")
            }

            currentConfig = null
            sessionStartedAt = 0L
            VpnState.status.value = ConnectionStatus.FAILED
            VpnState.errorMessage.value = message
            VpnState.sessionStartedAt.value = null
            VpnState.speedDown.value = 0
            VpnState.speedUp.value = 0
            AppLog.error("VpnService", "Connection failed: $message")

            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    // ------------------------------------------------------------ network changes / reconnect

    private fun registerNetworkCallback() {
        val manager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        networkCallback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                AppLog.warn("VpnService", "Default network lost")
                scheduleReconnectIfEnabled()
            }

            override fun onAvailable(network: Network) {
                // If we failed solely due to network loss and auto-reconnect is on, retry.
                if (VpnState.status.value == ConnectionStatus.FAILED) scheduleReconnectIfEnabled()
                // Kill-switch recovery: a network returned while the blockade is
                // held — try to rebuild the real tunnel (releases the blockade).
                if (VpnState.status.value == ConnectionStatus.BLOCKED && !intentionallyStopped) {
                    val configId = VpnState.activeConfigId.value
                    if (configId != null) {
                        serviceScope.launch {
                            val settings = runCatching { graph.preferences.settings.first() }.getOrNull()
                            if (settings?.autoReconnect == true && VpnState.status.value == ConnectionStatus.BLOCKED) {
                                AppLog.info("VpnService", "Network returned — kill-switch recovery reconnect")
                                connect(configId, isReconnect = true)
                            }
                        }
                    }
                }
            }
        }
        try {
            manager.registerDefaultNetworkCallback(networkCallback!!)
        } catch (e: Exception) {
            AppLog.warn("VpnService", "Could not register network callback: ${e.message}")
        }
    }

    private fun scheduleReconnectIfEnabled() {
        if (intentionallyStopped) return
        val configId = VpnState.activeConfigId.value ?: return
        if (VpnState.status.value != ConnectionStatus.CONNECTED && VpnState.status.value != ConnectionStatus.FAILED) return
        serviceScope.launch {
            val settings = graph.preferences.settings.first()
            if (!settings.autoReconnect) return@launch
            if (reconnectAttempt >= 3) {
                AppLog.warn("VpnService", "Auto-reconnect gave up after $reconnectAttempt attempts")
                return@launch
            }
            reconnectAttempt += 1
            AppLog.info("VpnService", "Network change detected — reconnecting (attempt $reconnectAttempt/3)")
            delay(1500)
            // Tear down the half-open tunnel quietly, then initiate a fresh connect.
            relay?.stop()
            relay = null
            try { vpnInterface?.close() } catch (_: Exception) {}
            vpnInterface = null
            val eng = engine
            engine = null
            try { eng?.let { withTimeoutOrNull(1500) { it.disconnect() }; it.cleanup() } } catch (_: Exception) {}
            VpnState.status.value = ConnectionStatus.RECONNECTING
            connect(configId, isReconnect = true)
        }
    }

    // ------------------------------------------------------------ lifecycle

    override fun onRevoke() {
        AppLog.warn("VpnService", "VPN permission revoked by the system")
        intentionallyStopped = true
        disconnectAndStop(SessionResult.STOPPED)
        super.onRevoke()
    }

    override fun onDestroy() {
        intentionallyStopped = true
        networkCallback?.let {
            runCatching { (getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager).unregisterNetworkCallback(it) }
        }
        networkCallback = null
        // Last-resort cleanup (disconnectAndStop usually ran already).
        relay?.stop()
        relay = null
        try { vpnInterface?.close() } catch (_: Exception) {}
        vpnInterface = null
        serviceScope.coroutineContext.cancel()
        instance = null
        super.onDestroy()
    }

    private fun updateNotification(text: String) {
        try {
            val notification = RivoNotifications.build(this, "Rivo VPN", text)
            val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
            manager.notify(RivoNotifications.NOTIFICATION_ID, notification)
        } catch (_: Exception) { /* notification updates are best-effort */ }
    }
}
