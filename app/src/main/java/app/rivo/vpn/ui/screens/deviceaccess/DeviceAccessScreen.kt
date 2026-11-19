package app.rivo.vpn.ui.screens.deviceaccess

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rivo.vpn.core.security.AndroidDeviceIdentity
import app.rivo.vpn.core.security.DeviceTokenCodec
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.theme.RivoSectionLabel

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun DeviceAccessScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val identity = remember { AndroidDeviceIdentity(context.applicationContext) }
    var copied by remember { mutableStateOf(false) }

    val token = identity.deviceAccessToken()
    val shortFingerprint = DeviceTokenCodec.fingerprint(token).replace(":", " ")

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Text("Device Access", fontWeight = FontWeight.ExtraBold) },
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
            Text(
                "Authorize which devices can open a recipient-restricted .rivo file.",
                style = MaterialTheme.typography.bodyMedium,
                color = RivoColors.SecondaryText
            )

            Spacer(Modifier.height(16.dp))
            RivoSectionLabel("This device's token")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 20.dp) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(RivoColors.SoftPurple),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(26.dp)) }
                        Spacer(Modifier.size(14.dp))
                        Column {
                            Text("App-specific token", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                            Text("Fingerprint $shortFingerprint", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = RivoColors.PrimaryPurpleDark)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        token,
                        style = MaterialTheme.typography.labelLarge,
                        color = RivoColors.PrimaryText,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(RivoColors.SoftPurple)
                            .padding(12.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    androidx.compose.material3.Button(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("RIVO access token", token))
                            copied = true
                        },
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = RivoColors.PrimaryPurple),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.size(8.dp))
                        Text(if (copied) "Copied to clipboard" else "Copy token")
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("How recipient export works")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column(Modifier.padding(16.dp)) {
                    StepRow("1", "The sender picks this device as a recipient when exporting a .rivo file.")
                    StepRow("2", "RIVO wraps the file's encryption key to your token only — no server involved.")
                    StepRow("3", "Only a device whose token matches can decrypt the payload; expiry is checked before decryption.")
                }
            }

            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Honest limits")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Column {
                    WarnRow("Offline only — nothing leaves your device. There is no server to revoke a token; request a fresh file from the sender if a device is lost.")
                    DividerLine()
                    WarnRow("The token is derived from this device and this app. Reinstalling RIVO, wiping app data, or changing the device ID resets it — keep it safe if exports depend on it.")
                    DividerLine()
                    WarnRow("This is a client-side scheme: a sufficiently motivated attacker with your token and the file can derive the key. It is not a substitute for a server-side ACL, and it cannot hide metadata.")
                    DividerLine()
                    WarnRow("Compromise of the token does not compromise your other devices — each token authorizes only its own device.")
                }
            }

            Spacer(Modifier.height(18.dp))
            RivoSectionLabel("Privacy")
            GlassCard(Modifier.fillMaxWidth().padding(top = 8.dp), radius = 18.dp) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = RivoColors.Success, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(10.dp))
                    Text(
                        "No identity, account, contact list or advertising ID is used. The token never leaves the device unless you copy or share it yourself.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RivoColors.PrimaryText
                    )
                }
            }
        }
    }
}

@Composable
private fun StepRow(number: String, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier.size(22.dp).clip(RoundedCornerShape(11.dp)).background(RivoColors.PrimaryPurple),
            contentAlignment = Alignment.Center
        ) { Text(number, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.size(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun WarnRow(text: String) {
    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.Top) {
        Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = RivoColors.Warning, modifier = Modifier.size(19.dp))
        Spacer(Modifier.size(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText)
    }
}

@Composable
private fun DividerLine() {
    androidx.compose.material3.HorizontalDivider(color = RivoColors.Border.copy(alpha = 0.7f), thickness = 1.dp)
}
