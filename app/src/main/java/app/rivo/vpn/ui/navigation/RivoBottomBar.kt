package app.rivo.vpn.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VpnLock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rivo.vpn.ui.theme.RivoColors

/**
 * Five-destination bottom bar with the central gradient Quick Actions button.
 * The plus button is larger than the other destinations and floats above the bar.
 */
@Composable
fun RivoBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    onQuickActions: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth().height(78.dp)) {
        // Bar background
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .align(Alignment.BottomCenter)
                .background(Color.White)
                .border(1.dp, RivoColors.Border.copy(alpha = 0.9f), RoundedCornerShape(0.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Home, label = "Home",
                selected = currentRoute == Routes.HOME,
                onClick = { onNavigate(Routes.HOME) }
            )
            BottomItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.VpnLock, label = "Configs",
                selected = currentRoute == Routes.CONFIGS,
                onClick = { onNavigate(Routes.CONFIGS) }
            )
            Box(modifier = Modifier.weight(1f)) // space for the FAB
            BottomItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Build, label = "Tools",
                selected = currentRoute == Routes.TOOLS,
                onClick = { onNavigate(Routes.TOOLS) }
            )
            BottomItem(
                modifier = Modifier.weight(1f),
                icon = Icons.Filled.Settings, label = "Settings",
                selected = currentRoute == Routes.SETTINGS,
                onClick = { onNavigate(Routes.SETTINGS) }
            )
        }

        // Central Quick Actions FAB
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-18).dp)
                .size(64.dp)
                .shadow(16.dp, CircleShape, ambientColor = Color(0x807950E8), spotColor = Color(0x807950E8))
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(RivoColors.PrimaryPurple, RivoColors.SecondaryPurple)))
                .border(2.dp, Color.White, CircleShape)
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onQuickActions),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Add, contentDescription = "Quick actions",
                tint = Color.White, modifier = Modifier.size(34.dp)
            )
        }
    }
}

@Composable
private fun BottomItem(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) RivoColors.PrimaryPurple else RivoColors.SecondaryText
    Box(
        modifier = modifier
            .height(66.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.layout.Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(23.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = tint,
                fontSize = 10.sp
            )
        }
    }
}
