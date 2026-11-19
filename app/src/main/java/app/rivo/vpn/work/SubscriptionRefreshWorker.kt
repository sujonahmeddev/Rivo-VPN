package app.rivo.vpn.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.data.repository.AppLog

/**
 * Background subscription refresher. Scheduled once per app start as unique periodic work
 * (6h, network-connected constraint); refreshes only subscriptions whose own interval is due.
 * Failures are logged, never crash-looping: per-subscription errors are already captured by
 * the repository and returned as outcomes.
 */
class SubscriptionRefreshWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val graph = (applicationContext as RivoApplication).graph
        return try {
            val outcomes = graph.subscriptionRepository.refreshAll(autoOnly = true)
            AppLog.info("Subscription", "Background refresh pass: ${outcomes.size} due subscription(s) processed")
            Result.success()
        } catch (t: Throwable) {
            AppLog.warn("Subscription", "Background refresh pass failed: ${t.message}")
            Result.success()
        }
    }
}
