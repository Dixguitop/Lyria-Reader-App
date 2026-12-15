package com.lyria.reader.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Vista especial a pantalla completa (preocupada / durmiendo / leyendo / explicando), con colores del tema. */
@Composable
fun SpecialScreen(
    mood: LyriaMood, title: String, message: String?, onClose: () -> Unit,
    onRetry: (() -> Unit)? = null, onSettings: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(scheme.background, scheme.primary.copy(alpha = 0.28f), scheme.background)))) {
            IconButton(onClick = onClose, Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(8.dp)) { Icon(Icons.Filled.Close, "Cerrar") }
            Column(Modifier.align(Alignment.Center).systemBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                LyriaPortrait(mood, Modifier.fillMaxWidth(), floating = true)
                Text(title, style = MaterialTheme.typography.headlineSmall, color = scheme.onBackground, textAlign = TextAlign.Center)
                if (!message.isNullOrBlank()) Text(message, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onRetry != null) Button(onClick = onRetry) { Icon(Icons.Filled.Refresh, null, Modifier.size(16.dp)); Text("Reintentar", Modifier.padding(start = 6.dp)) }
                    if (onSettings != null) OutlinedButton(onClick = onSettings) { Icon(Icons.Filled.Settings, null, Modifier.size(16.dp)); Text("Ajustes", Modifier.padding(start = 6.dp)) }
                    OutlinedButton(onClick = onClose) { Text("Volver") }
                }
            }
        }
    }
}
