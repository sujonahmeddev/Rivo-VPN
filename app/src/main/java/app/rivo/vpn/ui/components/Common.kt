package app.rivo.vpn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rivo.vpn.core.model.Protocol
import app.rivo.vpn.ui.theme.RivoColors
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import app.rivo.vpn.ui.theme.glassCard

@Composable
fun ProtocolBadge(protocol: Protocol, modifier: Modifier = Modifier) {
    val (bg, fg) = protocolColors(protocol)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = protocol.label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            letterSpacing = 0.4.sp
        )
    }
}

private fun protocolColors(protocol: Protocol): Pair<Color, Color> = when (protocol.category) {
    "Proxy" -> Color(0xFFE7F7EF) to Color(0xFF16A36A)
    "Tunnel" -> RivoColors.SoftPurple to RivoColors.PrimaryPurpleDark
    "V2Ray" -> Color(0xFFF0EAFF) to RivoColors.PrimaryPurple
    "Shadowsocks" -> Color(0xFFE8F0FF) to Color(0xFF2F5FD0)
    "DNS Tunnel" -> Color(0xFFFFF4E0) to Color(0xFFB06C00)
    "VPN" -> Color(0xFFE9FBFF) to Color(0xFF087E8B)
    else -> RivoColors.SoftPurple to RivoColors.PrimaryPurple
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(RivoColors.SoftPurple),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
        Spacer(Modifier.height(6.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = RivoColors.SecondaryText,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(RivoColors.PrimaryPurple)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                Text(actionLabel, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(10.dp).clip(CircleShape).background(color))
}

@Composable
fun DetailRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = RivoColors.PrimaryText,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText, modifier = Modifier.weight(1f))
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            modifier = Modifier.weight(1.4f)
        )
        trailing?.invoke()
    }
}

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
