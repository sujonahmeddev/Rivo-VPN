package app.rivo.vpn.ui.screens.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Https
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.ui.unit.dp
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoColors

data class ToolSpec(val id: String, val title: String, val subtitle: String, val icon: ImageVector)

val TOOLS = listOf(
    ToolSpec("ip", "IP Lookup", "Your public IP & geo", Icons.Filled.Public),
    ToolSpec("ping", "Ping Test", "TCP latency, loss, jitter", Icons.Filled.Timer),
    ToolSpec("speed", "Speed Test", "Download & upload Mbps", Icons.Filled.Speed),
    ToolSpec("host", "Host Checker", "Resolve & reverse DNS", Icons.Filled.Dns),
    ToolSpec("dns", "DNS Lookup", "A, AAAA, MX, NS, TXT", Icons.Filled.Language),
    ToolSpec("port", "Port Checker", "Is a port reachable?", Icons.Filled.Lan),
    ToolSpec("tls", "TLS Checker", "Cert chain & expiry", Icons.Filled.Https),
    ToolSpec("traceroute", "Traceroute", "Hop-by-hop route", Icons.Filled.CallSplit),
    ToolSpec("netinfo", "Network Information", "Transport, link, addresses", Icons.Filled.Wifi),
    ToolSpec("diagnostics", "Connection Diagnostics", "End-to-end health checks", Icons.Filled.Build),
    ToolSpec("validate", "Config Validator", "Validate a saved or pasted config", Icons.Filled.CheckCircle),
    ToolSpec("tester", "Config Tester", "11-stage diagnostic of a saved config", Icons.Filled.Build),
    ToolSpec("json", "JSON Validator", "Syntax & error position report", Icons.Filled.Code)
)

@Composable
fun ToolsScreen(onOpenTool: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(RivoColors.Background).padding(horizontal = 18.dp).padding(top = 16.dp)) {
        Text("Tools", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryText)
        Text("Real network operations — nothing here is simulated", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(TOOLS, key = { it.id }) { tool ->
                GlassCard(modifier = Modifier.fillMaxWidth(), radius = 20.dp, onClick = { onOpenTool(tool.id) }) {
                    Column(Modifier.padding(14.dp)) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(CircleShape).background(RivoColors.SoftPurple),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(tool.icon, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(22.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(tool.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                        Text(tool.subtitle, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, maxLines = 2)
                    }
                }
            }
        }
    }
}
