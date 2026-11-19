package app.rivo.vpn.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * RIVO uses a single, light, white+purple theme. Dark color schemes are intentionally
 * NOT provided — the design language demands light glassmorphism everywhere.
 */
private val RivoColorScheme = lightColorScheme(
    primary = RivoColors.PrimaryPurple,
    onPrimary = Color.White,
    primaryContainer = RivoColors.SoftPurple,
    onPrimaryContainer = RivoColors.PrimaryPurpleDark,
    secondary = RivoColors.SecondaryPurple,
    onSecondary = Color.White,
    secondaryContainer = RivoColors.SoftPurple,
    onSecondaryContainer = RivoColors.PrimaryPurpleDark,
    background = RivoColors.Background,
    onBackground = RivoColors.PrimaryText,
    surface = RivoColors.Card,
    onSurface = RivoColors.PrimaryText,
    surfaceVariant = RivoColors.SoftPurple,
    onSurfaceVariant = RivoColors.SecondaryText,
    outline = RivoColors.Border,
    outlineVariant = RivoColors.Border,
    error = RivoColors.Error,
    onError = Color.White,
    errorContainer = Color(0xFFFDE8EA),
    onErrorContainer = RivoColors.Error
)

@Composable
fun RivoTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RivoColorScheme,
        content = content
    )
}

/**
 * iOS-inspired frosted-glass surface. Real blur is applied to decorative backdrop
 * layers (API 31+); on older devices the translucent fallback (drawn from the same
 * modifiers) keeps the design coherent.
 */
fun Modifier.glassCard(radius: Dp = 24.dp, alpha: Float = 0.78f): Modifier = this
    .shadow(elevation = 18.dp, shape = RoundedCornerShape(radius), ambientColor = Color(0x337950E8), spotColor = Color(0x2E7950E8))
    .clip(RoundedCornerShape(radius))
    .background(Color.White.copy(alpha = alpha), RoundedCornerShape(radius))
    .border(BorderStroke(1.dp, Color(0xB3FFFFFF)), RoundedCornerShape(radius))

/** Solid white card variant with the soft purple border. */
fun Modifier.solidCard(radius: Dp = 20.dp): Modifier = this
    .shadow(elevation = 10.dp, shape = RoundedCornerShape(radius), ambientColor = Color(0x1F7950E8), spotColor = Color(0x1F7950E8))
    .clip(RoundedCornerShape(radius))
    .background(RivoColors.Card, RoundedCornerShape(radius))
    .border(BorderStroke(1.dp, RivoColors.Border), RoundedCornerShape(radius))

/** Decorative blurred gradient backdrop used behind hero content (API 31+). */
fun Modifier.backgroundBlur(radius: Dp = 60.dp): Modifier = this.blur(radius)

/** Primary gradient for buttons and hero accents. */
val RivoPrimaryGradient: Brush
    get() = Brush.linearGradient(listOf(RivoColors.PrimaryPurple, RivoColors.SecondaryPurple))

val RivoSoftGlow: Brush
    get() = Brush.radialGradient(listOf(RivoColors.PrimaryPurple.copy(alpha = 0.35f), Color.Transparent))

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val clickableModifier = if (onClick != null) {
        modifier
            .glassCard(radius = radius)
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick)
    } else {
        modifier.glassCard(radius = radius)
    }
    Box(modifier = clickableModifier) { content() }
}

/** Thin elegant divider used inside detail cards. */
@Composable
fun RivoDivider(modifier: Modifier = Modifier) {
    androidx.compose.material3.HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = RivoColors.Border.copy(alpha = 0.8f)
    )
}

/** Section label used across screens. */
@Composable
fun RivoSectionLabel(text: String, modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(
        text = text.uppercase(),
        modifier = modifier,
        style = MaterialTheme.typography.labelMedium,
        color = RivoColors.SecondaryText,
        letterSpacing = androidx.compose.ui.unit.TextUnit(1.4f, androidx.compose.ui.unit.TextUnitType.Sp)
    )
}
