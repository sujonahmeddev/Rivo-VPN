package app.rivo.vpn.ui.screens.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GitHub
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.theme.RivoSectionLabel

private const val REPOSITORY_URL = "https://github.com/sujonahmeddev/Rivo-VPN"
private const val ISSUES_URL = "https://github.com/sujonahmeddev/Rivo-VPN/issues"
private const val VERSION_NAME = "1.0.0"
private const val VERSION_CODE = "100"

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Text("About", fontWeight = FontWeight.ExtraBold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 30.dp)
        ) {
            // ------------------------------------------------ brand block
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(RivoColors.PrimaryPurple),
                    contentAlignment = Alignment.Center
                ) {
                    Text("R", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = Color.White)
                }
                Spacer(Modifier.height(12.dp))
                Text("RIVO VPN", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryText)
                Text("Fast, private, encrypted tunnels — with real engines only", style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text("v$VERSION_NAME ($VERSION_CODE)", style = MaterialTheme.typography.labelMedium, color = RivoColors.PrimaryPurpleDark, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Project")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column {
                    LinkRow(context, Icons.Filled.GitHub, "GitHub repository", REPOSITORY_URL) { copied = false }
                    DividerLine()
                    LinkRow(context, Icons.Filled.GitHub, "Report an issue", ISSUES_URL) { copied = false }
                    DividerLine()
                    LinkRow(context, Icons.Filled.Description, "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0") { copied = false }
                }
            }

            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Open source")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    Bullet("Kotlin 1.9.24 · Jetpack Compose · AndroidX", "Apache-2.0")
                    Bullet("JSch 0.1.55 (SSH engine)", "BSD-style license")
                    Bullet("ZXing core 3.5.3 (QR encode/decode)", "Apache-2.0")
                    Bullet("kotlinx.coroutines · kotlinx.serialization-json", "Apache-2.0")
                    Text("Full dependency list: THIRD_PARTY_LICENSES.md in the repository.", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.padding(top = 8.dp))
                }
            }

            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Security model")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    SecurityRow("Encrypted at rest", "Configurations and credentials are sealed with AES-256-GCM; exported .rivo files use PBKDF2-HMAC-SHA256 key derivation and per-file nonces.")
                    SecurityRow("No analytics", "No telemetry, accounts, crash reporters or advertising identifiers. Network access happens only when a feature you invoked needs the network.")
                    SecurityRow("Honest engines", "Bundled engines: SSH (JSch), HTTP CONNECT and SOCKS4/5 proxy. Other protocol families are managed and exportable but never silently faked.")
                    SecurityRow("Device tokens", "Recipient-restricted .rivo files are a client-side convenience, not an access-control system — a determined attacker with the file and token can attempt offline cracking. See README.md.")
                }
            }

            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Developer")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("sujonahmeddev", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                    Text("Built with Jetpack Compose. Contributions and issue reports welcome on GitHub.", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.padding(top = 2.dp))
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(14.dp))
                    .background(RivoColors.SoftPurple),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Shield, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.padding(10.dp).size(18.dp))
                Text("No tracking. No accounts. No cloud.", style = MaterialTheme.typography.labelLarge, color = RivoColors.PrimaryPurpleDark, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 14.dp))
            }
        }
    }
}

@Composable
private fun LinkRow(context: Context, icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, url: String, onCopy: () -> Unit) {
    var copied by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(21.dp))
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
            Text(url.removePrefix("https://"), style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        androidx.compose.material3.IconButton(onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(title, url))
            copied = true
            onCopy()
        }) {
            Icon(Icons.Filled.ContentCopy, contentDescription = if (copied) "Copied" else "Copy link", tint = if (copied) RivoColors.Success else RivoColors.SecondaryText)
        }
    }
}

@Composable
private fun Bullet(text: String, license: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text("•", color = RivoColors.PrimaryPurple, modifier = Modifier.padding(end = 8.dp))
        Column {
            Text(text, style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText)
            Text(license, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, fontSize = 10.sp)
        }
    }
}

@Composable
private fun SecurityRow(title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Filled.Security, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(18.dp).padding(top = 2.dp))
        Spacer(Modifier.size(10.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
            Text(body, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun DividerLine() {
    androidx.compose.material3.HorizontalDivider(color = RivoColors.Border.copy(alpha = 0.7f), thickness = 1.dp)
}
