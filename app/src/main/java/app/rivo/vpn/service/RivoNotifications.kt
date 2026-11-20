package app.rivo.vpn.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import app.rivo.vpn.MainActivity
import app.rivo.vpn.R

object RivoNotifications {
    const val CHANNEL_ID = "rivo_vpn"
    const val NOTIFICATION_ID = 2401

    fun ensureChannel(context: Context) {
        // Notification channels exist only on API 26+; below that NotificationCompat
        // posts without a channel. Guarding prevents NoClassDefFoundError on API 24–25.
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(CHANNEL_ID, "Rivo VPN connection", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Persistent notification while the VPN tunnel is active"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun build(
        context: Context,
        title: String,
        text: String,
        ongoing: Boolean = true
    ): Notification {
        ensureChannel(context)
        val openIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val disconnectIntent = PendingIntent.getService(
            context, 1,
            Intent(context, RivoVpnService::class.java).setAction(RivoVpnService.ACTION_DISCONNECT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_rivo)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Disconnect", disconnectIntent)
            .build()
    }
}
