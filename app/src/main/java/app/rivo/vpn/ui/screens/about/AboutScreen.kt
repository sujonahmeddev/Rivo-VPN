package app.rivo.vpn.ui.screens.about

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.theme.RivoSectionLabel

/**
 * Premium About page (White + Purple, glass cards).
 *
 * Everything shown is factual: the version comes from the installed package
 * metadata, licenses from [AboutInfo.LICENSES] (the real dependencies), and
 * Privacy Policy / Terms state plainly that no hosted document exists yet
 * instead of inventing a URL. Telegram destinations come from [AboutInfo];
 * raw URLs are never rendered as text.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var legalDialog by remember { mutableStateOf<String?>(null) }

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
                Text(AboutInfo.APP_NAME, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryText)
                Text(
                    "Real VPN engines with honest status — nothing simulated, nothing faked",
                    style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                val code = appVersionCode(context)
                Text(
                    "v${appVersionName(context)}" + if (code >= 0) " ($code)" else "",
                    style = MaterialTheme.typography.labelMedium, color = RivoColors.PrimaryPurpleDark, fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(18.dp))
            GlassCard(Modifier.fillMaxWidth(), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Rivo VPN is an open-source VPN client for Android. It runs genuine protocol engines on your device, encrypts your configurations at rest, and always tells you the truth about what is connected, what failed, and what could not be verified.",
                        style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText
                    )
                }
            }

            // ------------------------------------------------ developer & community
            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Developer & community")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column {
                    ActionRow(context, Icons.Filled.Send, "Telegram Channel", "Announcements and release news") {
                        openTelegram(context, AboutInfo.TELEGRAM_CHANNEL_URL, "Telegram Channel")
                    }
                    DividerLine()
                    ActionRow(context, Icons.Filled.Forum, "Contact Developer", "Chat with the developer on Telegram") {
                        openTelegram(context, AboutInfo.TELEGRAM_CONTACT_URL, "Contact Developer")
                    }
                    DividerLine()
                    LinkRow(context, Icons.Filled.Public, "GitHub repository", AboutInfo.REPOSITORY_URL)
                    DividerLine()
                    LinkRow(context, Icons.Filled.Public, "Report an issue", AboutInfo.ISSUES_URL)
                }
            }
            GlassCard(Modifier.fillMaxWidth().padding(top = 10.dp), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text(AboutInfo.DEVELOPER, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                    Text(
                        "Independent developer. Contributions and issue reports are welcome on GitHub; support requests are best sent via Contact Developer above.",
                        style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            // ------------------------------------------------ protocols
            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Supported protocols")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    Text("Working engines in this build", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                    Text(
                        AboutInfo.BUNDLED_PROTOCOLS.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Managed & validated only (no engine bundled yet)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                    Text(
                        AboutInfo.VALIDATION_ONLY_PROTOCOLS.joinToString(" · ") + ". Configurations for these are stored, validated and exportable; connecting fails honestly instead of pretending.",
                        style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // ------------------------------------------------ privacy & terms
            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Privacy & terms")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column {
                    ActionRow(context, Icons.Filled.Policy, "Privacy Policy", "How this build handles your data") { legalDialog = "privacy" }
                    DividerLine()
                    ActionRow(context, Icons.Filled.Description, "Terms of Service", "Terms for using this build") { legalDialog = "terms" }
                    DividerLine()
                    LinkRow(context, Icons.Filled.Description, "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0")
                }
            }

            // ------------------------------------------------ licenses
            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Open source licenses")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    AboutInfo.LICENSES.forEach { (component, license) -> Bullet(component, license) }
                    Text(
                        "Full dependency list: THIRD_PARTY_LICENSES.md in the repository.",
                        style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            // ------------------------------------------------ security model
            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Security model")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    SecurityRow("Encrypted at rest", "Configurations and credentials are sealed with AES-256-GCM; exported .rivo files use PBKDF2-HMAC-SHA256 key derivation and per-file nonces.")
                    SecurityRow("No analytics", "No telemetry, accounts, crash reporters or advertising identifiers. Network access happens only when a feature you invoked needs the network.")
                    SecurityRow("Honest engines", "Only the protocols listed above as working have real engines. Everything else fails loudly — never silently faked.")
                    SecurityRow("Device tokens", "Recipient-restricted .rivo files are a client-side convenience, not an access-control system — a determined attacker with the file and token can attempt offline cracking. See README.md.")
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

    when (legalDialog) {
        "privacy" -> LegalDialog(
            title = "Privacy Policy",
            body = "A hosted privacy policy is not yet configured for Rivo VPN, so here is exactly what this build does:\n\n" +
                "• No analytics, telemetry, accounts, or advertising identifiers.\n" +
                "• Configurations and credentials stay on your device, encrypted at rest (AES-256-GCM).\n" +
                "• Connection history and logs are stored locally; they leave the device only if you export them yourself.\n" +
                "• Network requests happen only for features you invoke (your VPN servers, subscriptions you added, and the network tools you run).\n\n" +
                "When an official policy is published, this entry will link to it — no URL is shown until one exists.",
            onDismiss = { legalDialog = null }
        )
        "terms" -> LegalDialog(
            title = "Terms of Service",
            body = "Hosted terms of service are not yet configured for Rivo VPN.\n\n" +
                "This build is provided under the Apache License 2.0, without warranties of any kind. You are responsible for the servers you connect to and for complying with the laws and network policies that apply to you.\n\n" +
                "When official terms are published, this entry will link to them — no URL is shown until one exists.",
            onDismiss = { legalDialog = null }
        )
    }
}

/**
 * Opens a Telegram destination: the Telegram app when installed, otherwise
 * the browser; if neither can handle it, the link is copied and the user is
 * told — a graceful failure, never a crash or a dead button.
 */
private fun openTelegram(context: Context, url: String, label: String) {
    val appIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).setPackage("org.telegram.messenger")
    val launched = runCatching { context.startActivity(appIntent) }.isSuccess ||
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }.isSuccess
    if (!launched) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, url))
        Toast.makeText(context, "No app could open $label — link copied instead", Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun LegalDialog(title: String, body: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body, style = MaterialTheme.typography.bodySmall) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } }
    )
}

@Composable
private fun ActionRow(context: Context, icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Transparent)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(21.dp))
        Spacer(Modifier.size(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
        }
        TextButton(onClick = onClick) { Text("Open", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun LinkRow(context: Context, icon: ImageVector, title: String, url: String) {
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
        IconButton(onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(title, url))
            copied = true
        }) {
            Icon(Icons.Filled.ContentCopy, contentDescription = if (copied) "Copied" else "Copy link", tint = if (copied) RivoColors.Success else RivoColors.SecondaryText)
        }
        TextButton(onClick = {
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                .onFailure { Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show() }
        }) { Text("Open", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun Bullet(text: String, license: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text("•", color = RivoColors.PrimaryPurple, modifier = Modifier.padding(end = 8.dp))
        Column {
            Text(text, style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText)
            Text(license, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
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
