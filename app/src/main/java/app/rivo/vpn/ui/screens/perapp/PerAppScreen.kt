package app.rivo.vpn.ui.screens.perapp

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.rivo.vpn.RivoApplication
import app.rivo.vpn.ui.theme.RivoColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private class AppEntry(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap
)

private fun Drawable.toImageBitmap(): ImageBitmap {
    val w = intrinsicWidth.coerceAtLeast(1)
    val h = intrinsicHeight.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    setBounds(0, 0, canvas.width, canvas.height)
    draw(canvas)
    return bitmap.asImageBitmap()
}

/**
 * Per-app routing (split tunneling). Two modes:
 *  - "exclude": selected apps connect directly, everything else goes through the tunnel.
 *  - "include": only the selected apps go through the tunnel.
 * Selection is applied when the TUN interface is (re)established — reconnect to apply changes.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PerAppScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val graph = (context.applicationContext as RivoApplication).graph
    val preferences = graph.preferences
    val scope = rememberCoroutineScope()

    val settings by preferences.settings.collectAsState(initial = app.rivo.vpn.data.prefs.RivoSettings())
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val seen = HashSet<String>()
            val out = ArrayList<AppEntry>()
            @Suppress("DEPRECATION")
            val resolved = pm.queryIntentActivities(intent, 0)
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName) continue
                if (!seen.add(pkg)) continue
                val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                val icon = runCatching { info.loadIcon(pm)?.toImageBitmap() }.getOrNull()
                    ?: Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()
                out.add(AppEntry(pkg, label, icon))
            }
            out.sortedBy { it.label.lowercase() }
        }
    }

    val selected = settings.perAppPackages
    val includeMode = settings.perAppMode == "include"
    val filtered = (apps ?: emptyList()).filter {
        query.isBlank() || it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
    }

    Column(Modifier.fillMaxSize().background(RivoColors.Background)) {
        TopAppBar(
            title = {
                Column {
                    Text("Per-app routing", fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (settings.perAppEnabled) "${selected.size} app(s) ${if (includeMode) "tunnelled" else "bypassing"}" else "Everything is tunnelled",
                        style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText
                    )
                }
            },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = RivoColors.Background)
        )

        // Master switch
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(RivoColors.SoftPurple)
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Split tunneling", fontWeight = FontWeight.Bold, color = RivoColors.PrimaryText)
                Text("Applied the next time the tunnel is established", style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText)
            }
            Switch(
                checked = settings.perAppEnabled,
                onCheckedChange = { scope.launch { preferences.setPerAppEnabled(it) } },
                colors = SwitchDefaults.colors(checkedTrackColor = RivoColors.PrimaryPurple)
            )
        }

        // Mode selector
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("exclude" to "EXCLUDE SELECTED", "include" to "ONLY SELECTED").forEach { (mode, label) ->
                val isSelected = (mode == "include") == includeMode
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .then(if (isSelected) Modifier.background(RivoColors.PrimaryPurple) else Modifier.background(RivoColors.SoftPurple))
                        .clickable { scope.launch { preferences.setPerAppMode(mode) } }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(label, color = if (isSelected) Color.White else RivoColors.PrimaryPurpleDark, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(
            if (includeMode) "Only the apps ticked below will use the VPN tunnel. All other apps connect directly."
            else "Ticked apps connect directly; all other traffic uses the VPN tunnel. Rivo VPN itself always connects directly.",
            style = MaterialTheme.typography.bodySmall,
            color = RivoColors.SecondaryText,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
        )

        // Search
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            placeholder = { Text("Search apps…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )

        // Bulk actions on the filtered set
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (apps == null) "Loading installed apps…" else "${filtered.size} of ${apps!!.size} apps", style = MaterialTheme.typography.labelMedium, color = RivoColors.SecondaryText)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    "Select all", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RivoColors.PrimaryPurple,
                    modifier = Modifier.clickable {
                        scope.launch {
                            val merged = settings.perAppPackages + filtered.map { it.packageName }
                            preferences.setPerAppPackages(merged)
                        }
                    }.padding(4.dp)
                )
                Text(
                    "Clear", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = RivoColors.Error,
                    modifier = Modifier.clickable {
                        scope.launch {
                            val remaining = if (query.isBlank()) emptySet() else settings.perAppPackages - filtered.map { it.packageName }.toSet()
                            preferences.setPerAppPackages(remaining)
                        }
                    }.padding(4.dp)
                )
            }
        }
        Spacer(Modifier.size(4.dp))

        val rowAlpha = if (settings.perAppEnabled) 1f else 0.45f
        if (apps != null && filtered.isEmpty()) {
            Text(
                if (query.isBlank()) "No launchable apps found on this device." else "Nothing matches “$query”.",
                modifier = Modifier.padding(24.dp), color = RivoColors.SecondaryText
            )
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(filtered, key = { it.packageName }) { appEntry ->
                    val isChecked = appEntry.packageName in selected
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { scope.launch { preferences.togglePerAppPackage(appEntry.packageName, !isChecked) } }
                            .padding(horizontal = 6.dp, vertical = 7.dp)
                    ) {
                        Image(appEntry.icon, contentDescription = null, modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)))
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(appEntry.label, fontWeight = FontWeight.SemiBold, color = RivoColors.PrimaryText.copy(alpha = rowAlpha), maxLines = 1)
                            Text(appEntry.packageName, style = MaterialTheme.typography.labelSmall, color = RivoColors.SecondaryText.copy(alpha = rowAlpha), maxLines = 1)
                        }
                        Checkbox(
                            checked = isChecked,
                            onCheckedChange = { scope.launch { preferences.togglePerAppPackage(appEntry.packageName, it) } },
                            colors = CheckboxDefaults.colors(checkedColor = RivoColors.PrimaryPurple)
                        )
                    }
                    HorizontalDivider(color = RivoColors.Border.copy(alpha = 0.5f))
                }
                item { Spacer(Modifier.height(28.dp)) }
            }
        }
    }
}
