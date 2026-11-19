package app.rivo.vpn.core.util

import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

object Formatters {

    fun bytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble() / 1024.0
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        return String.format(Locale.US, "%.1f %s", value, units[unit])
    }

    fun speed(bytesPerSecond: Long): String = bytes(bytesPerSecond) + "/s"

    fun duration(totalSeconds: Long): String {
        var seconds = totalSeconds.coerceAtLeast(0)
        val hours = TimeUnit.SECONDS.toHours(seconds); seconds -= TimeUnit.HOURS.toSeconds(hours)
        val minutes = TimeUnit.SECONDS.toMinutes(seconds); seconds -= TimeUnit.MINUTES.toSeconds(minutes)
        return if (hours > 0) String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        else String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun dateTime(epochMillis: Long): String =
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(epochMillis)) +
            "  " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(epochMillis))

    fun dateOnly(epochMillis: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(epochMillis))

    fun ping(ms: Long): String = if (ms < 0) "—" else "$ms ms"

    fun relativeExpiry(expiresAt: Long?, now: Long = System.currentTimeMillis()): String {
        if (expiresAt == null) return "No expiry"
        val diff = expiresAt - now
        if (diff <= 0) return "Expired"
        val days = TimeUnit.MILLISECONDS.toDays(diff)
        return when {
            days >= 1 -> "Expires in ${days}d"
            else -> "Expires in ${TimeUnit.MILLISECONDS.toHours(diff)}h"
        }
    }

    fun percent(part: Long, total: Long): Int =
        if (total <= 0) 100 else ((part.toDouble() / total.toDouble()) * 100).roundToInt().coerceIn(0, 100)
}
