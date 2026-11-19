package app.rivo.vpn.ui.imports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.core.util.Formatters
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.theme.RivoSectionLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private sealed interface ImportPhase {
    data object Idle : ImportPhase
    data object Reading : ImportPhase
    data object NeedPassword : ImportPhase
    data class Done(val outcome: ImportOutcome.Success) : ImportPhase
    data class Failed(val kind: ImportFailure, val message: String) : ImportPhase
}

/**
 * Single import UX hosted at the app root: SAF pick, VIEW/SEND intents, QR and
 * clipboard all funnel here. Handles decryption, recipient authorization, expiry,
 * integrity checks, duplicate detection and merging — with real error messages.
 */
@Composable
fun ImportSheetHost() {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val pending by PendingImportBus.current.collectAsState()

    var phase by remember { mutableStateOf<ImportPhase>(ImportPhase.Idle) }
    var bytes by remember { mutableStateOf<ByteArray?>(null) }
    var password by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf<String?>(null) }

    val scope = androidx.compose.runtime.rememberCoroutineScope()

    fun attempt(passwordAttempt: String?) {
        val payload = bytes ?: return
        scope.launch(Dispatchers.IO) {
            val existing = graph.configRepository.getAll()
            when (val outcome = ImportProcessor.importBytes(payload, graph.deviceToken, passwordAttempt, existing)) {
                ImportOutcome.PasswordRequired -> phase = ImportPhase.NeedPassword
                is ImportOutcome.Failure -> phase = ImportPhase.Failed(outcome.kind, outcome.message)
                is ImportOutcome.Success -> {
                    if (outcome.imported.isNotEmpty()) graph.configRepository.saveAll(outcome.imported)
                    phase = ImportPhase.Done(outcome)
                }
            }
        }
    }

    LaunchedEffect(pending) {
        val current = pending ?: return@LaunchedEffect
        phase = ImportPhase.Reading
        password = ""; passwordError = null
        val loaded = ImportProcessor.readBytes(context, current)
        if (loaded == null) {
            phase = ImportPhase.Failed(ImportFailure.READ_ERROR, "Could not read the selected file.")
            return@LaunchedEffect
        }
        bytes = loaded
        attempt(null)
    }

    fun dismissAll() {
        PendingImportBus.next()
        phase = ImportPhase.Idle
        bytes = null
        password = ""
        passwordError = null
    }

    when (val currentPhase = phase) {
        ImportPhase.Idle -> Unit

        ImportPhase.Reading -> {
            AlertDialog(
                onDismissRequest = {},
                confirmButton = {},
                title = { Text("Reading file…") },
                text = { Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.padding(end = 12.dp)); Text("Validating container and decrypting") } }
            )
        }

        ImportPhase.NeedPassword -> {
            AlertDialog(
                onDismissRequest = { dismissAll() },
                confirmButton = {
                    Button(onClick = {
                        if (password.length < 6) {
                            passwordError = "Password must be at least 6 characters"
                        } else {
                            passwordError = null
                            scope.launch {
                                phase = ImportPhase.Reading
                                attempt(password)
                            }
                        }
                    }) { Text("Unlock") }
                },
                dismissButton = { TextButton(onClick = { dismissAll() }) { Text("Cancel") } },
                title = { Text("Password-protected file") },
                text = {
                    Column {
                        Text("This RIVO file is encrypted with a password. Enter it to import.")
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; passwordError = null },
                            label = { Text("Password") },
                            isError = passwordError != null,
                            supportingText = passwordError?.let { { Text(it) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            )
        }

        is ImportPhase.Done -> {
            val outcome = currentPhase.outcome
            AlertDialog(
                onDismissRequest = { dismissAll() },
                confirmButton = { Button(onClick = { dismissAll() }) { Text("Done") } },
                title = { Text("Import complete") },
                text = {
                    Column {
                        Text("“${outcome.title}”", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                        if (outcome.viaRecipient) Text("Authorized via this device's access token.", fontSize = 12.sp, color = RivoColors.Success)
                        if (outcome.viaPassword) Text("Unlocked with password.", fontSize = 12.sp, color = RivoColors.Success)
                        Spacer(Modifier.height(8.dp))
                        RivoSectionLabel("Imported (${outcome.imported.size})")
                        outcome.imported.take(6).forEach { cfg ->
                            Text("• ${cfg.name} — ${cfg.protocol.label}", fontSize = 13.sp)
                        }
                        if (outcome.imported.size > 6) Text("…and ${outcome.imported.size - 6} more", fontSize = 12.sp, color = RivoColors.SecondaryText)
                        if (outcome.duplicatesSkipped.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text("${outcome.duplicatesSkipped.size} duplicate(s) skipped", fontSize = 12.sp, color = RivoColors.Warning)
                        }
                        outcome.expiresAt?.let {
                            Spacer(Modifier.height(8.dp))
                            Text("File expiry: ${Formatters.dateTime(it)}", fontSize = 12.sp, color = RivoColors.SecondaryText)
                        }
                    }
                }
            )
        }

        is ImportPhase.Failed -> {
            val accessDenied = currentPhase.kind == ImportFailure.ACCESS_DENIED
            AlertDialog(
                onDismissRequest = { dismissAll() },
                confirmButton = { Button(onClick = { dismissAll() }) { Text("OK") } },
                title = { Text(if (accessDenied) "Access Denied" else "Import failed") },
                text = {
                    Column {
                        Text(currentPhase.message, color = if (accessDenied) RivoColors.Error else RivoColors.PrimaryText)
                        if (accessDenied) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "The exporter restricted this file to specific device access tokens. " +
                                    "Ask them to re-export including this device's token (Settings → Device Access).",
                                fontSize = 12.sp, color = RivoColors.SecondaryText
                            )
                        }
                    }
                }
            )
        }
    }
}
