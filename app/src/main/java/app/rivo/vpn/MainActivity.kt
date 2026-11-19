package app.rivo.vpn

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import app.rivo.vpn.ui.imports.PendingImportBus
import app.rivo.vpn.ui.RivoApp
import app.rivo.vpn.ui.theme.RivoColors
import app.rivo.vpn.ui.theme.RivoTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleImportIntent(intent)
        setContent {
            RivoTheme {
                Surface(modifier = Modifier.fillMaxSize().background(RivoColors.Background)) {
                    RivoApp()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleImportIntent(intent)
    }

    /** File manager "Open with RIVO VPN" and share-sheet imports. */
    private fun handleImportIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let { uri ->
                PendingImportBus.post(fileNameOf(uri) ?: "import.rivo", uri)
            }
            Intent.ACTION_SEND -> {
                val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                uri?.let { PendingImportBus.post(fileNameOf(it) ?: "import.rivo", it) }
            }
        }
    }

    private fun fileNameOf(uri: Uri): String? {
        return try {
            val cursor = contentResolver.query(uri, null, null, null, null)
            cursor?.use {
                val idx = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && it.moveToFirst()) it.getString(idx) else null
            }
        } catch (e: Exception) {
            null
        } ?: uri.lastPathSegment
    }
}
