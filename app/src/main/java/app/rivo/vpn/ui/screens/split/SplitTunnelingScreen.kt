package app.rivo.vpn.ui.screens.split

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.data.prefs.RivoSettings
import app.rivo.vpn.service.PerAppRouting
import app.rivo.vpn.service.RoutingMode
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.theme.RivoSectionLabel
import kotlinx.coroutines.launch

/**
 * Smart Split Tunneling (Phase 9) — a visual overview over the SAME central
 * routing model as Per-App VPN ([PerAppRouting] + the shared preferences).
 * There is intentionally no second routing implementation: picking a mode
 * here writes the exact preferences the Per-App screen edits, and the VPN
 * service resolves both through [PerAppRouting.resolve].
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SplitTunnelingScreen(onBack: () -> Unit, onOpenAppPicker: () -> Unit) {
    val context = LocalContext.current
    val preferences = (context.applicationContext as RivoApplication).graph.preferences
    val scope = rememberCoroutineScope()
    val settings by preferences.settings.collectAsState(initial = RivoSettings())

    val decision = PerAppRouting.resolve(
        enabled = settings.perAppEnabled,
        mode = settings.perAppMode,
        selected = settings.perAppPackages,
        ownPackage = context.packageName
    )

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Text("Smart Split Tunneling", fontWeight = FontWeight.ExtraBold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp).padding(bottom = 30.dp)
        ) {
            Text(
                "Choose which apps travel through the VPN tunnel and which connect directly. This is the same routing the Per-App screen edits — one shared system, applied when the tunnel is (re)established.",
                style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText
            )

            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("Routing mode")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column {
                    ModeRow(
                        title = "All apps use the VPN",
                        subtitle = "Split tunneling off — everything is tunnelled",
                        selected = decision.mode == RoutingMode.ALL_APPS && !settings.perAppEnabled,
                        onClick = { scope.launch { preferences.setPerAppEnabled(false) } }
                    )
                    ModeRow(
                        title = "Only selected apps use the VPN",
                        subtitle = "Everything else connects directly",
                        selected = settings.perAppEnabled && settings.perAppMode == "include",
                        onClick = {
                            scope.launch {
                                preferences.setPerAppMode("include")
                                preferences.setPerAppEnabled(true)
                            }
                        }
                    )
                    ModeRow(
                        title = "Selected apps bypass the VPN",
                        subtitle = "Selected apps connect directly; the rest are tunnelled",
                        selected = settings.perAppEnabled && settings.perAppMode == "exclude",
                        onClick = {
                            scope.launch {
                                preferences.setPerAppMode("exclude")
                                preferences.setPerAppEnabled(true)
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("Effective routing")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    EffectiveRow("Through the VPN", when (decision.mode) {
                        RoutingMode.ALL_APPS -> "All apps (except Rivo VPN itself)"
                        RoutingMode.SELECTED_ONLY -> "${decision.allowed.size} selected app(s)"
                        RoutingMode.EXCLUDED -> "All apps except ${decision.disallowed.size - 1} bypassed"
                    })
                    EffectiveRow("Direct / bypassing", when (decision.mode) {
                        RoutingMode.ALL_APPS -> "Rivo VPN itself only"
                        RoutingMode.SELECTED_ONLY -> "Every app not selected"
                        RoutingMode.EXCLUDED -> "${decision.disallowed.size - 1} selected app(s) + Rivo VPN itself"
                    })
                    Spacer(Modifier.height(8.dp))
                    Text(decision.note, style = MaterialTheme.typography.labelSmall, color = RivoColors.PrimaryPurpleDark, fontWeight = FontWeight.Bold)
                    Text(
                        "Changes apply the next time the tunnel is established — reconnect to apply them now.",
                        style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            GlassCard(Modifier.fillMaxWidth(), radius = 18.dp, onClick = onOpenAppPicker) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Apps, contentDescription = null, tint = RivoColors.PrimaryPurple)
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Choose apps", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
                        Text(
                            "${settings.perAppPackages.size} app(s) selected — search, tick, Select all / Clear",
                            style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText
                        )
                    }
                    Text("OPEN", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryPurple)
                }
            }
        }
    }
}

@Composable
private fun ModeRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected, onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = RivoColors.PrimaryPurple)
        )
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
        }
    }
}

@Composable
private fun EffectiveRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
    }
}
