package app.rivo.vpn.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.rivo.vpn.ui.theme.RivoColors

val COLLECTION_COLORS = listOf("#7950E8", "#A78BFA", "#2F5FD0", "#087E8B", "#16A36A", "#E8A33A", "#E5485D")

@Composable
fun NewCollectionDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, color: String) -> Unit,
    title: String = "New collection"
) {
    var name by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(COLLECTION_COLORS.first()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        confirmButton = {
            TextButton(onClick = {
                if (name.trim().isEmpty()) {
                    error = "Name must not be empty"
                } else {
                    onCreate(name.trim(), color)
                }
            }) { Text("Create", color = RivoColors.PrimaryPurple, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text("Collection name") },
                    isError = error != null,
                    supportingText = error?.let { { Text(it) } },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                Text("Color", style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = RivoColors.SecondaryText)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    COLLECTION_COLORS.forEach { candidate ->
                        val selected = candidate == color
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(android.graphics.Color.parseColor(candidate)))
                                .then(
                                    if (selected) Modifier.border(3.dp, RivoColors.PrimaryText.copy(alpha = 0.75f), CircleShape)
                                    else Modifier.border(1.dp, Color.White, CircleShape)
                                )
                                .clickable { color = candidate }
                        )
                    }
                }
            }
        }
    )
}
