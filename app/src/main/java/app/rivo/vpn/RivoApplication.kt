package app.rivo.vpn

import android.app.Application
import app.rivo.vpn.data.repository.AppLog
import app.rivo.vpn.engine.xray.XrayRuntime
import app.rivo.vpn.engine.dnstt.DnsttRuntime
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import app.rivo.vpn.work.SubscriptionRefreshWorker
import java.util.concurrent.TimeUnit

class RivoApplication : Application() {

    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        XrayRuntime.attach(this)
        DnsttRuntime.attach(this)
        DnsttRuntime.logBinaryState()
        graph = AppGraph(this)
        app.rivo.vpn.service.AutoConnectManager.start(this, graph)
        scheduleSubscriptionRefresh()
        AppLog.info("App", "Rivo VPN starting (pid ${android.os.Process.myPid()})")
    }

    /**
     * Keep due subscriptions fresh even when the app is never opened. Unique work name keeps
     * this idempotent across restarts; the worker itself re-checks per-subscription intervals.
     */
    private fun scheduleSubscriptionRefresh() {
        runCatching {
            val request = PeriodicWorkRequestBuilder<SubscriptionRefreshWorker>(6, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                UNIQUE_SUBSCRIPTION_REFRESH,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }.onFailure { AppLog.warn("Subscription", "Could not schedule background refresh: ${it.message}") }
    }

    private companion object {
        const val UNIQUE_SUBSCRIPTION_REFRESH = "rivo_subscription_refresh"
    }
}
