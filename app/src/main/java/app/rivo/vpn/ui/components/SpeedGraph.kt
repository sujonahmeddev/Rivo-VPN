package app.rivo.vpn.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.rivo.vpn.ui.theme.RivoColors
import kotlin.math.max

/**
 * Live throughput graph — renders the real byte-per-second samples the service streams
 * into VpnState once per second. Empty until a tunnel is up; never synthetic.
 */
@Composable
fun SpeedGraph(
    samplesBytesPerSecond: List<Long>,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth().height(140.dp)) {
        if (samplesBytesPerSecond.size < 2) {
            Box(modifier = Modifier.fillMaxWidth().height(140.dp))
        }
        Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
            val w = size.width
            val h = size.height

            // Faint horizontal grid lines
            val gridColor = RivoColors.Border
            for (i in 1..3) {
                val y = h * i / 4f
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
            }

            if (samplesBytesPerSecond.size < 2) return@Canvas

            val peak = max(samplesBytesPerSecond.maxOrNull() ?: 1L, 1_024L).toFloat()
            val step = w / (samplesBytesPerSecond.size - 1).toFloat()

            val linePath = Path()
            val fillPath = Path()
            samplesBytesPerSecond.forEachIndexed { index, value ->
                val x = index * step
                val y = h - (value.toFloat() / peak) * (h - 8.dp.toPx()) - 4.dp.toPx()
                if (index == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, h)
                    fillPath.lineTo(x, y)
                } else {
                    val previousValue = samplesBytesPerSecond[index - 1]
                    val previousX = (index - 1) * step
                    val previousY = h - (previousValue.toFloat() / peak) * (h - 8.dp.toPx()) - 4.dp.toPx()
                    val controlX = (previousX + x) / 2f
                    linePath.cubicTo(controlX, previousY, controlX, y, x, y)
                    fillPath.cubicTo(controlX, previousY, controlX, y, x, y)
                }
            }
            fillPath.lineTo(w, h)
            fillPath.close()

            drawPath(
                fillPath,
                brush = Brush.verticalGradient(
                    listOf(RivoColors.PrimaryPurple.copy(alpha = 0.32f), RivoColors.PrimaryPurple.copy(alpha = 0.02f))
                )
            )
            drawPath(
                linePath,
                color = RivoColors.PrimaryPurple,
                style = Stroke(width = 2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
            )
        }
    }
}
