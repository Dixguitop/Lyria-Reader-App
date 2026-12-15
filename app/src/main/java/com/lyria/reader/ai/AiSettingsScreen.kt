package com.lyria.reader.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyria.reader.data.SessionState
import com.lyria.reader.ui.common.FxCard
import com.lyria.reader.ui.common.GlowIcon
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.common.LyriaDialog
import com.lyria.reader.ui.common.SectionLabel
import com.lyria.reader.ui.common.appear
import kotlinx.coroutines.launch

private val CAPS = listOf(
    "text" to "Conversación textual",
    "vision" to "Análisis de imágenes",
    "attach" to "Adjuntar imágenes",
    "navigation" to "Navegación por la app",
    "search" to "Búsqueda de obras",
    "openWork" to "Apertura de fichas",
    "openChapter" to "Apertura de capítulos",
    "library" to "Gestión de biblioteca (siempre con confirmación)",
    "spokenReplies" to "Respuestas habladas",
)

@Composable
fun AiSettingsScreen(onBack: () -> Unit, onOpenChat: () -> Unit) {
    val container = LocalContainer.current
    val repo = container.aiRepository
    val scope = rememberCoroutineScope()
    val session by container.authRepository.state.collectAsStateWithLifecycle()
    val consent by container.settingsStore.aiConsent.collectAsStateWithLifecycle(initialValue = false)
    val st by repo.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var busy by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }          // key:<id> | models:<id> | actions | confirm:<what> | result
    var resultText by remember { mutableStateOf("") }

    fun <T> act(okMsg: String? = null, block: suspend () -> Result<T>) {
        scope.launch {
            busy = true
            block().onSuccess { if (okMsg != null) snackbar.showSnackbar(okMsg) }.onFailure { snackbar.showSnackbar(it.message ?: "No se pudo completar.") }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
            Text("Lyria AI", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onOpenChat, enabled = consent && st?.active?.connected == true) { Text("Abrir chat") }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FxCard(Modifier.fillMaxWidth().appear(0)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LyriaPortrait(if (consent && st?.settings?.enabled != false) LyriaMood.Greeting else LyriaMood.Sleeping, Modifier.fillMaxWidth(), floating = st?.settings?.animations == true)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        LyriaPortrait(LyriaMood.Idle, round = true, size = 40.dp)
                        Column(Modifier.weight(1f)) {
                            Text("Usar Lyria AI en esta app", style = MaterialTheme.typography.titleSmall)
                            Text("Al activarla aceptas que tus mensajes se envíen al proveedor de IA que elijas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(consent, { scope.launch { container.settingsStore.setAiConsent(it) } })
                    }
                }
            }

            if (session !is SessionState.LoggedIn) {
                Text("Inicia sesión para configurar Lyria AI: tus ajustes, claves y conversaciones se guardan en tu cuenta.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            val s = st
            if (s == null) { Text("Cargando…", color = MaterialTheme.colorScheme.onSurfaceVariant); return@Column }

            OutlinedButton(onClick = { dialog = "explain" }, modifier = Modifier.fillMaxWidth()) { Text("¿Cómo funciona Lyria?") }
            // ── Asistente ──
            SectionLabel("Asistente")
            FxCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToggleRow("Activar Lyria AI", null, s.settings.enabled) { v -> act { repo.setSwitch("enabled", v) } }
                    ToggleRow("Mostrar botón flotante", "Un botón movible para abrir el chat desde cualquier pantalla.", s.settings.fabVisible) { v -> act { repo.setSwitch("fabVisible", v) } }
                    ToggleRow("Avisos visuales", "Pantalla completa de Lyria cuando hay un problema grave (conexión, clave o modelo).", s.settings.visualNotifications) { v -> act { repo.setSwitch("visualNotifications", v) } }
                    ToggleRow("Animaciones", "Movimiento suave del botón flotante y de la ilustración.", s.settings.animations) { v -> act { repo.setSwitch("animations", v) } }
                    Text("Tamaño del botón", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("sm" to "Pequeño", "md" to "Normal", "lg" to "Grande").forEach { (k, l) ->
                            FilterChip(selected = s.settings.characterSize == k, onClick = { act { repo.setCharacterSize(k) } }, label = { Text(l) })
                        }
                    }
                    OutlinedButton(onClick = { scope.launch { container.settingsStore.resetAiFab(); snackbar.showSnackbar("Posición restablecida.") } }, modifier = Modifier.padding(top = 4.dp)) { Text("Restablecer posición del botón") }
                }
            }

            // ── Nivel de pensamiento ──
            SectionLabel("Nivel de pensamiento")
            FxCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        THINKING_LEVELS.forEach { (id, label, _) ->
                            FilterChip(selected = s.settings.thinking == id, onClick = { act { repo.setThinking(id) } }, label = { Text(label) })
                        }
                    }
                    Text(THINKING_LEVELS.firstOrNull { it.first == s.settings.thinking }?.third ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("«Rápido» es el valor por defecto. También puedes cambiarlo desde el chat.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // ── Capacidades ──
            SectionLabel("Capacidades")
            FxCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CAPS.forEach { (k, label) ->
                        val on = s.settings.capabilities[k] != false
                        val why = if (on) s.effective.unavailable[k] else null
                        ToggleRow(label, why?.let { "No disponible ahora: $it" }, on) { v -> act { repo.setCapability(k, v) } }
                    }
                    ToggleRow("Conversación por voz en tiempo real", "Aún no disponible en la app de Android.", false, enabled = false) { }
                }
            }

            // ── Proveedor ──
            SectionLabel("Proveedor de IA")
            FxCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val a = s.active
                    Text(if (a.connected) "Conectada · ${a.provider} · ${a.model}" else "Sin conexión: falta una API key disponible", style = MaterialTheme.typography.titleSmall)
                    if (a.keySource == "default") Text("Usas la clave del propietario: ${s.limits.usedToday} de ${s.limits.defaultKeyPerDay} solicitudes hoy.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (a.keySource == "user") Text("Usas tu propia API key.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(enabled = !busy, onClick = {
                        scope.launch {
                            busy = true
                            repo.preflight(a.provider, a.model).onSuccess { r ->
                                resultText = if (r.ok) "Conexión correcta." + (r.whoPays?.let { "\nQuién paga: $it" } ?: "") + r.warnings.joinToString("") { "\n• $it" }
                                else r.message ?: "No se pudo conectar."
                                dialog = "result"
                            }.onFailure { snackbar.showSnackbar(it.message ?: "Error") }
                            busy = false
                        }
                    }) { Text("Probar conexión") }
                }
            }
            s.providers.forEach { p ->
                FxCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            if (s.active.provider == p.id) Text("ACTIVO", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("Modelo: ${p.selectedModel ?: p.defaultModel ?: "—"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            when { p.keys.hasOwnKey -> "Tu API key: ${p.keys.masked}"; p.keys.defaultAvailable -> "Clave predeterminada disponible"; else -> "Sin API key" },
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (p.keys.hasOwnKey && p.keys.defaultAvailable) ToggleRow("Usar la clave predeterminada", "En vez de la tuya (con límite diario).", p.keyMode == "default") { v ->
                            act { repo.setKeyMode(p.id, if (v) "default" else "auto") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (s.active.provider != p.id) Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    repo.switchProvider(p.id, p.selectedModel).onSuccess { r ->
                                        if (r.ok) snackbar.showSnackbar("Ahora usas ${p.label}.")
                                        else { resultText = (r.message ?: "No se pudo cambiar de proveedor.") + "\nSe conserva el proveedor anterior."; dialog = "result" }
                                    }.onFailure { snackbar.showSnackbar(it.message ?: "Error") }
                                    busy = false
                                }
                            }) { Text("Usar") }
                            OutlinedButton(enabled = !busy, onClick = { dialog = "models:${p.id}" }) { Text("Modelo") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { dialog = "key:${p.id}" }) { Icon(Icons.Filled.Lock, null, Modifier.padding(end = 4.dp)); Text(if (p.keys.hasOwnKey) "Cambiar key" else "Añadir key") }
                            if (p.keys.hasOwnKey) TextButton(enabled = !busy, onClick = { act("API key eliminada.") { repo.deleteKey(p.id) } }) { Text("Eliminar key") }
                        }
                        p.dataNotice?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }

            // ── Privacidad ──
            SectionLabel("Privacidad y permisos")
            FxCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ToggleRow("Pedir confirmación antes de navegar o abrir", "Los cambios en tu biblioteca siempre piden confirmación.", s.settings.permissions.confirmLowRisk) { v -> act { repo.setConfirmAll(v) } }
                    OutlinedButton(onClick = { dialog = "actions" }, modifier = Modifier.fillMaxWidth()) { Text("Historial de acciones") }
                    OutlinedButton(onClick = { dialog = "confirm:conversations" }, modifier = Modifier.fillMaxWidth()) { Text("Eliminar todas las conversaciones") }
                    OutlinedButton(onClick = { dialog = "confirm:memory" }, modifier = Modifier.fillMaxWidth()) { Text("Borrar memoria de Lyria") }
                    OutlinedButton(onClick = { dialog = "confirm:familiarity" }, modifier = Modifier.fillMaxWidth()) { Text("Restablecer familiaridad") }
                }
            }
        }
        SnackbarHost(snackbar)
    }

    // ── Diálogos ──
    val d = dialog
    when {
        d == null -> Unit
        d == "result" -> LyriaDialog(onDismiss = { dialog = null }, icon = Icons.Filled.Settings, title = "Proveedor de IA", actions = { TextButton(onClick = { dialog = null }) { Text("Cerrar") } }) { Text(resultText) }
        d.startsWith("key:") -> KeyDialog(d.removePrefix("key:"), onClose = { dialog = null }) { provider, key ->
            scope.launch {
                busy = true
                val r = repo.validateKey(provider, key).fold({ repo.saveKey(provider, key) }, { Result.failure(it) })
                r.onSuccess { snackbar.showSnackbar("API key validada y guardada."); dialog = null }.onFailure { snackbar.showSnackbar(it.message ?: "Clave no válida.") }
                busy = false
            }
        }
        d.startsWith("models:") -> ModelsDialog(d.removePrefix("models:"), onClose = { dialog = null }) { provider, model ->
            dialog = null
            scope.launch {
                busy = true
                repo.switchProvider(provider, model).onSuccess { r ->
                    if (r.ok) snackbar.showSnackbar("Modelo y proveedor actualizados.") else { resultText = r.message ?: "No se pudo usar ese modelo."; dialog = "result" }
                }.onFailure { snackbar.showSnackbar(it.message ?: "Error") }
                busy = false
            }
        }
        d == "explain" -> SpecialScreen(
            LyriaMood.Explaining, "Cómo funciona Lyria",
            "Pídele que busque una obra, abra una ficha o un capítulo, o navegue por la app. Para cambiar tu biblioteca siempre te pedirá confirmación. Tú decides qué puede hacer en Capacidades.",
            onClose = { dialog = null },
        )
        d == "actions" -> ActionsDialog(onClose = { dialog = null })
        d.startsWith("confirm:") -> {
            val what = d.removePrefix("confirm:")
            val (title, body) = when (what) {
                "conversations" -> "Eliminar conversaciones" to "Se borrarán todas tus conversaciones con Lyria AI. No se puede deshacer."
                "memory" -> "Borrar memoria" to "Lyria olvidará las preferencias que guardó sobre ti."
                else -> "Restablecer familiaridad" to "Lyria volverá a tratarte como la primera vez."
            }
            LyriaDialog(
                onDismiss = { dialog = null }, icon = Icons.Filled.Delete, title = title,
                actions = {
                    TextButton(onClick = { dialog = null }) { Text("Cancelar") }
                    Button(onClick = {
                        dialog = null
                        when (what) {
                            "conversations" -> act("Conversaciones eliminadas.") { repo.deleteAllConversations() }
                            "memory" -> act("Memoria borrada.") { repo.clearMemory() }
                            else -> act("Familiaridad restablecida.") { repo.resetFamiliarity() }
                        }
                    }) { Text("Confirmar") }
                },
            ) { Text(body) }
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun KeyDialog(provider: String, onClose: () -> Unit, onSave: (String, String) -> Unit) {
    var key by remember { mutableStateOf("") }
    LyriaDialog(
        onDismiss = onClose, icon = Icons.Filled.Lock, title = "API key",
        actions = {
            TextButton(onClick = onClose) { Text("Cancelar") }
            Button(onClick = { onSave(provider, key.trim()) }, enabled = key.trim().length >= 8) { Text("Validar y guardar") }
        },
    ) {
        Text("La clave se envía una sola vez al servidor de Lyria para validarla y guardarla cifrada; no se vuelve a mostrar ni se guarda en el teléfono.", style = MaterialTheme.typography.bodySmall)
        OutlinedTextField(key, { key = it }, singleLine = true, label = { Text("API key") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}

@Composable
private fun ModelsDialog(provider: String, onClose: () -> Unit, onPick: (String, String) -> Unit) {
    val repo = LocalContainer.current.aiRepository
    var models by remember { mutableStateOf<List<AiModelOption>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(provider) { repo.models(provider).onSuccess { models = it }.onFailure { error = it.message } }
    LyriaDialog(onDismiss = onClose, icon = Icons.Filled.Settings, title = "Elegir modelo", actions = { TextButton(onClick = onClose) { Text("Cerrar") } }) {
        when {
            error != null -> Text(error!!, color = MaterialTheme.colorScheme.error)
            models == null -> Text("Cargando modelos…")
            models!!.isEmpty() -> Text("El proveedor no devolvió modelos.")
            else -> Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                models!!.forEach { m -> Text(m.label, Modifier.fillMaxWidth().clickable { onPick(provider, m.id) }.padding(vertical = 10.dp)) }
            }
        }
    }
}

@Composable
private fun ActionsDialog(onClose: () -> Unit) {
    val repo = LocalContainer.current.aiRepository
    val scope = rememberCoroutineScope()
    var list by remember { mutableStateOf<List<AiActionLog>?>(null) }
    androidx.compose.runtime.LaunchedEffect(Unit) { list = repo.actions().getOrNull().orEmpty() }
    LyriaDialog(
        onDismiss = onClose, icon = Icons.Filled.Settings, title = "Historial de acciones",
        actions = {
            TextButton(onClick = { scope.launch { repo.clearActions(); list = emptyList() } }, enabled = !list.isNullOrEmpty()) { Text("Borrar historial") }
            TextButton(onClick = onClose) { Text("Cerrar") }
        },
    ) {
        when {
            list == null -> Text("Cargando…")
            list!!.isEmpty() -> Text("Todavía no hay acciones registradas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                list!!.take(60).forEach { a ->
                    Column {
                        Text(a.description, style = MaterialTheme.typography.bodySmall)
                        Text(listOfNotNull(a.status, a.createdAt?.take(16)?.replace('T', ' ')).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
