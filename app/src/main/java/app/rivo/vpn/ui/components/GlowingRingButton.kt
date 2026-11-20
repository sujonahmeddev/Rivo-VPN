package app.rivo.vpn.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rivo.vpn.core.model.ConnectionStatus
import app.rivo.vpn.ui.theme.RivoColors
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign

/**
 * The RIVO signature Glowing Ring connect button. Ring motion is deliberately tied to
 * the real connection state:
 *  - DISCONNECTED: slow idle sweep, purple.
 *  - CONNECTING: fast sweep + pulse, purple.
 *  - CONNECTED: steady green glow, subtle breathing pulse.
 *  - RECONNECTING: amber fast sweep + pulse (network changed; auto-retry in flight).
 *  - DISCONNECTING: desaturated purple, settling down.
 *  - FAILED: red, static glow.
 * Never faked — the caller passes the state emitted by the VPN service.
 */
@Composable
fun GlowingRingButton(
    status: ConnectionStatus,
    animationsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "glow-ring")

    val rotationSpeed = when {
        !animationsEnabled -> 60_000
        status == ConnectionStatus.CONNECTING || status == ConnectionStatus.RECONNECTING -> 1_300
        status == ConnectionStatus.DISCONNECTING -> 2_600
        else -> 9_000
    }
    val rotation by transition.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(rotationSpeed, easing = LinearEasing)),
        label = "ring-rotation"
    )
    val pulse by transition.animateFloat(
        initialValue = 0.94f, targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(if (status == ConnectionStatus.CONNECTING || status == ConnectionStatus.RECONNECTING) 650 else 2_600, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "ring-pulse"
    )

    val ringColor = when (status) {
        ConnectionStatus.DISCONNECTED, ConnectionStatus.CONNECTING -> RivoColors.PrimaryPurple
        ConnectionStatus.CONNECTED -> RivoColors.Success
        ConnectionStatus.RECONNECTING -> RivoColors.Warning
        ConnectionStatus.DISCONNECTING -> RivoColors.SecondaryText
        ConnectionStatus.FAILED -> RivoColors.Error
        ConnectionStatus.BLOCKED -> RivoColors.Error
    }
    val ringColorSecondary = when (status) {
        ConnectionStatus.DISCONNECTED, ConnectionStatus.CONNECTING -> RivoColors.SecondaryPurple
        ConnectionStatus.CONNECTED -> Color(0xFF4ADE9A)
        ConnectionStatus.RECONNECTING -> Color(0xFFF5C575)
        ConnectionStatus.DISCONNECTING -> Color(0xFFB9B4C7)
        ConnectionStatus.FAILED -> Color(0xFFFF8A97)
        ConnectionStatus.BLOCKED -> Color(0xFFFF8A97)
    }

    val pulseScale = if (animationsEnabled) pulse else 1f
    val sweepBrush = Brush.sweepGradient(
        listOf(
            Color.Transparent,
            ringColorSecondary.copy(alpha = 0.15f),
            ringColorSecondary.copy(alpha = 0.75f),
            ringColor,
            Color.White.copy(alpha = 0.9f),
            Color.Transparent
        )
    )

    Box(modifier = modifier.size(244.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer soft glow halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ringColor.copy(alpha = if (status == ConnectionStatus.CONNECTED) 0.34f else 0.26f), Color.Transparent),
                    center = center, radius = size.minDimension / 2f
                ),
                radius = (size.minDimension / 2f) * pulseScale
            )

            // Static track ring
            drawCircle(
                color = RivoColors.Border,
                radius = size.minDimension / 2f - 10.dp.toPx(),
                style = Stroke(width = 2.dp.toPx())
            )

            // Rotating gradient arc (the "glowing ring")
            val arcStroke = 9.dp.toPx()
            val arcRadius = size.minDimension / 2f - 6.dp.toPx()
            drawArc(
                brush = sweepBrush,
                startAngle = rotation,
                sweepAngle = if (status == ConnectionStatus.CONNECTED) 360f else 265f,
                useCenter = false,
                topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                size = androidx.compose.ui.geometry.Size(arcRadius * 2, arcRadius * 2),
                style = Stroke(width = arcStroke, cap = StrokeCap.Round),
                alpha = if (animationsEnabled) 0.95f else 0.8f
            )

            // Crisp inner ring
            drawCircle(
                color = ringColor.copy(alpha = 0.9f),
                radius = size.minDimension / 2f - 20.dp.toPx(),
                style = Stroke(width = 1.4.dp.toPx())
            )
        }

        // Power button core
        Box(
            modifier = Modifier
                .size(150.dp * pulseScale)
                .shadow(22.dp, CircleShape, ambientColor = ringColor.copy(alpha = 0.55f), spotColor = ringColor.copy(alpha = 0.55f))
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, ringColor.copy(alpha = 0.25f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                // Power glyph drawn as vector-equivalent path
                Canvas(modifier = Modifier.size(76.dp)) {
                    val stroke = size.width * 0.125f
                    val power = ringColor
                    // Vertical stem
                    drawRoundRect(
                        color = power,
                        topLeft = Offset(size.width / 2f - stroke / 2f, size.height * 0.04f),
                        size = androidx.compose.ui.geometry.Size(stroke, size.height * 0.37f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(stroke / 2f)
                    )
                    // Arc, open at the top
                    val arcRadius = size.width * 0.275f
                    val centerY = size.height * 0.60f
                    drawArc(
                        color = power,
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = Offset(size.width / 2f - arcRadius, centerY - arcRadius),
                        size = androidx.compose.ui.geometry.Size(arcRadius * 2, arcRadius * 2),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = when (status) {
                        ConnectionStatus.DISCONNECTED -> "CONNECT"
                        ConnectionStatus.CONNECTING -> "LINKING"
                        ConnectionStatus.CONNECTED -> "ACTIVE"
                        ConnectionStatus.RECONNECTING -> "RELINKING"
                        ConnectionStatus.DISCONNECTING -> "CLOSING"
                        ConnectionStatus.FAILED -> "RETRY"
                        ConnectionStatus.BLOCKED -> "BLOCKED"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp, letterSpacing = 3.sp),
                    fontWeight = FontWeight.ExtraBold,
                    color = ringColor
                )
            }
        }
    }
}
