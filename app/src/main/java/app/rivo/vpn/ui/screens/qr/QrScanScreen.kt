package app.rivo.vpn.ui.screens.qr

import android.net.Uri
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.core.model.VpnConfig
import app.rivo.vpn.net.parsers.ShareLinkParser
import app.rivo.vpn.net.parsers.ShareLinkResult
import app.rivo.vpn.net.parsers.WireGuardConfParser
import app.rivo.vpn.net.parsers.WireGuardConfResult
import app.rivo.vpn.ui.components.EmptyState
import app.rivo.vpn.ui.components.GlassCard
import app.rivo.vpn.ui.components.ProtocolBadge
import app.rivo.vpn.ui.theme.RivoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class QrTab { CREATE, READ }

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun QrScanScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(QrTab.CREATE) }

    // ---------------------------------------------------------- create state
    val configs by graph.configRepository.observeAll().collectAsState(initial = emptyList<VpnConfig>())
    var selectedConfig by remember { mutableStateOf<VpnConfig?>(null) }
    var includeSecret by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var qrTooBig by remember { mutableStateOf(false) }

    // ---------------------------------------------------------- read state
    var readResult by remember { mutableStateOf<String?>(null) }
    var readOk by remember { mutableStateOf<Boolean?>(null) }
    var rawText by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            readResult = null; readOk = null; rawText = null
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        val bytes = input.readBytes()
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@runCatching null
                        RivoQrCodec.decodeBitmap(bitmap)
                    }
                }.getOrNull()
            }
            if (decoded == null) {
                readOk = false
                readResult = "No QR code found in that image. Try a sharper, well-lit photo or screenshot."
            } else {
                rawText = decoded
                importQrText(decoded, graph) { ok, message ->
                    readOk = ok
                    readResult = message
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = { Text("QR Code", fontWeight = FontWeight.ExtraBold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )
        Row(modifier = Modifier.padding(horizontal = 18.dp).padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FilterChip(selected = tab == QrTab.CREATE, onClick = { tab = QrTab.CREATE }, label = { Text("Create QR") })
            FilterChip(selected = tab == QrTab.READ, onClick = { tab = QrTab.READ }, label = { Text("Import from image") })
        }

        when (tab) {
            QrTab.CREATE -> Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 30.dp)
            ) {
                Text("Generate a QR code for a saved configuration. Anyone scanning it can add the configuration — include the password only with people you trust.", style = MaterialTheme.typography.bodySmall, color = RivoColors.SecondaryText)
                Spacer(Modifier.height(14.dp))
                if (configs.isEmpty()) {
                    EmptyState(
                        icon = Icons.Filled.QrCode2,
                        title = "No configurations",
                        subtitle = "Create or import a configuration first.",
                        modifier = Modifier.padding(top = 10.dp)
                    )
                    return@Column
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(configs, key = { it.id }) { config ->
                        val selected = selectedConfig?.id == config.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (selected) RivoColors.SoftPurple else Color.White)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(config.name, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(config.endpointSummary(), style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            ProtocolBadge(config.protocol)
                            IconButton(onClick = {
                                selectedConfig = if (selected) null else config
                                qrBitmap = null; qrTooBig = false
                            }) {
                                Icon(
                                    if (selected) Icons.Filled.CheckCircle else Icons.Filled.QrCode2,
                                    contentDescription = if (selected) "Selected" else "Select",
                                    tint = if (selected) RivoColors.PrimaryPurple else RivoColors.SecondaryText
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                GlassCard(Modifier.fillMaxWidth(), radius = 16.dp) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = RivoColors.Warning)
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Include password", fontWeight = FontWeight.SemiBold)
                            Text("Off by default — the scanner gets everything except the credential", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
                        }
                        Switch(checked = includeSecret, onCheckedChange = { includeSecret = it; qrBitmap = null })
                    }
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = {
                        val config = selectedConfig
                        if (config != null) {
                            val content = RivoQrCodec.encode(config, includeSecret)
                            val bitmap = RivoQrCodec.renderQr(content)
                            qrTooBig = bitmap == null
                            qrBitmap = bitmap
                        }
                    },
                    enabled = selectedConfig != null,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RivoColors.PrimaryPurple),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null)
                    Spacer(Modifier.size(10.dp))
                    Text("Generate QR code", fontWeight = FontWeight.Bold)
                }
                if (qrTooBig) {
                    Spacer(Modifier.height(10.dp))
                    Text("This configuration is too large for a single QR code — use Export (.rivo) instead.", color = RivoColors.Error, style = MaterialTheme.typography.bodySmall)
                }
                qrBitmap?.let { bitmap ->
                    Spacer(Modifier.height(18.dp))
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(Color.White).padding(16.dp)
                        ) {
                            androidx.compose.foundation.Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "QR code for ${selectedConfig?.name}",
                                modifier = Modifier.size(260.dp),
                                contentScale = ContentScale.Fit
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(selectedConfig?.name ?: "", fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                        Text(if (includeSecret) "Contains credentials — share carefully" else "Password not included", style = MaterialTheme.typography.labelSmall, color = if (includeSecret) RivoColors.Warning else RivoColors.Success)
                    }
                }
            }

            QrTab.READ -> Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier.size(110.dp).clip(CircleShape).background(RivoColors.SoftPurple),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.QrCode2, contentDescription = null, tint = RivoColors.PrimaryPurple, modifier = Modifier.size(52.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text("Pick an image of a RIVO QR code (or a share link QR) from your gallery.", style = MaterialTheme.typography.bodyMedium, color = RivoColors.SecondaryText, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = { imagePicker.launch(arrayOf("image/*")) },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RivoColors.PrimaryPurple),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null)
                    Spacer(Modifier.size(10.dp))
                    Text("Choose image…", fontWeight = FontWeight.Bold)
                }
                readResult?.let { result ->
                    Spacer(Modifier.height(16.dp))
                    GlassCard(Modifier.fillMaxWidth(), radius = 16.dp) {
                        Row(Modifier.padding(16.dp)) {
                            Icon(
                                if (readOk == true) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                                contentDescription = null,
                                tint = if (readOk == true) RivoColors.Success else RivoColors.Error
                            )
                            Spacer(Modifier.size(10.dp))
                            Text(result, style = MaterialTheme.typography.bodySmall, color = RivoColors.PrimaryText)
                        }
                    }
                }
                rawText?.let { raw ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Decoded content (${raw.length} chars)",
                        style = MaterialTheme.typography.labelSmall,
                        color = RivoColors.SecondaryText
                    )
                }
            }
        }
    }
}

private fun importQrText(text: String, graph: app.rivo.vpn.AppGraph, onResult: (Boolean, String) -> Unit) {
    when {
        RivoQrCodec.looksLikeRivoQr(text) -> {
            val config = RivoQrCodec.decode(text)
            if (config == null) {
                onResult(false, "The QR payload is malformed and cannot be imported.")
            } else {
                app.rivo.vpn.data.repository.AppLog.info("QR", "Imported configuration from RIVO QR (${config.protocol.label})")
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    graph.configRepository.save(config)
                }
                onResult(true, "Saved “${config.name}” (${config.protocol.label}). Check the Configs tab.")
            }
        }
        text.contains("[Interface]", ignoreCase = true) -> {
            when (val parsed = WireGuardConfParser.parse(text, name = "WireGuard (QR)")) {
                is WireGuardConfResult.Success -> {
                    kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                        graph.configRepository.save(parsed.config)
                    }
                    onResult(true, "Saved WireGuard configuration from QR.")
                }
                is WireGuardConfResult.Error -> onResult(false, "QR contains an invalid wg-quick configuration: ${parsed.message}")
            }
        }
        else -> when (val parsed = ShareLinkParser.parse(text)) {
            is ShareLinkResult.Success -> {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    graph.configRepository.saveAll(parsed.configs)
                }
                onResult(true, "Imported ${parsed.configs.size} configuration(s) from the QR share link.")
            }
            is ShareLinkResult.Error -> onResult(false, "Not a RIVO or recognized share-link QR code: ${parsed.message}")
        }
    }
}
