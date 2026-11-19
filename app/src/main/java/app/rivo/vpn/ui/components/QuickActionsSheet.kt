package app.rivo.vpn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rivo.vpn.ui.theme.RivoColors

data class QuickAction(val id: String, val label: String, val icon: ImageVector)

val QUICK_ACTIONS = listOf(
    QuickAction("import", "Import", Icons.Filled.FileDownload),
    QuickAction("export", "Export", Icons.Filled.FileUpload),
    QuickAction("custom", "Custom", Icons.Filled.Tune),
    QuickAction("qr", "QR Code", Icons.Filled.QrCodeScanner),
    QuickAction("collection", "New Collection", Icons.Filled.CreateNewFolder),
    QuickAction("clipboard", "Clipboard", Icons.Filled.ContentPaste),
    QuickAction("dnstt", "DNSTT + SSH", Icons.Filled.Dns)
)

/**
 * Premium quick actions bottom sheet: white translucent surface, purple icons,
 * soft shadows. Dismisses on outside-tap and on Android back (ModalBottomSheet
 * handles both), and every option performs its real function.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionsSheet(
    onDismiss: () -> Unit,
    onAction: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White.copy(alpha = 0.96f),
        scrimColor = Color(0x66211A31),
        tonalElevation = 0.dp,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp).padding(bottom = 28.dp)) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Quick actions",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = RivoColors.PrimaryText
            )
            Text(
                "Move configurations in, out and around",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = RivoColors.SecondaryText
            )
            Spacer(Modifier.height(18.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                QUICK_ACTIONS.chunked(3).forEach { rowItems ->
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { action ->
                            QuickActionCard(action, modifier = Modifier.weight(1f)) {
                                onAction(action.id)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun QuickActionCard(action: QuickAction, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .height(112.dp)
            .border(1.dp, RivoColors.Border, RoundedCornerShape(20.dp))
            .background(RivoColors.SoftPurple.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .background(Color.White, CircleShape)
                .border(1.dp, RivoColors.Border, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(action.icon, contentDescription = action.label, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(23.dp))
        }
        Spacer(Modifier.height(9.dp))
        Text(
            action.label,
            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = RivoColors.PrimaryText,
            fontSize = 12.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}
