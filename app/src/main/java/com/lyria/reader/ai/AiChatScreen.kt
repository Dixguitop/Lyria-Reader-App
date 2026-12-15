package com.lyria.reader.ai

import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.lyria.reader.core.network.AssetUrls
import com.lyria.reader.ui.common.FxCard
import com.lyria.reader.ui.common.GlowIcon
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.common.LyriaDialog
import com.lyria.reader.ui.common.appear
import java.util.Locale

@Composable
fun AiChatScreen(nav: AiNav, onBack: () -> Unit, onOpenSettings: () -> Unit, page: String?) {
    val container = LocalContainer.current
    val context = LocalContext.current
    val vm: AiChatViewModel = viewModel(factory = viewModelFactory { initializer { AiChatViewModel(container) } })
    val consent by container.settingsStore.aiConsent.collectAsStateWithLifecycle(initialValue = false)
    val st by vm.state.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val mood by vm.mood.collectAsStateWithLifecycle()
    val special by vm.special.collectAsStateWithLifecycle()
    val attachments by vm.attachments.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var showHistory by remember { mutableStateOf(false) }
    var noticeForImages by remember { mutableStateOf(false) }

    vm.executor = remember(nav) { AiActionExecutor(container, nav) }
    vm.currentPage = page

    LaunchedEffect(vm) { vm.toast.collect { snackbar.showSnackbar(it) } }

    // Respuestas habladas: voz del sistema (TextToSpeech), solo si la capacidad está activa.
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(Unit) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status -> if (status == TextToSpeech.SUCCESS) { engine?.language = Locale("es"); tts = engine } }
        onDispose { engine?.stop(); engine?.shutdown() }
    }
    LaunchedEffect(vm, tts) {
        vm.spoken.collect { text ->
            val s = vm.state.value
            if (s?.can("spokenReplies") == true) {
                tts?.setSpeechRate((s.settings.voice.rate).toFloat().coerceIn(0.5f, 2f))
                tts?.speak(text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "lyria")
            }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) vm.attach(context, uri) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, messages.lastOrNull()?.text?.length) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex) }

    Column(Modifier.fillMaxSize().imePadding()) {
        // Cabecera
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Minimizar") }
            LyriaPortrait(LyriaMood.Idle, round = true, size = 38.dp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("Lyria AI", style = MaterialTheme.typography.titleMedium)
                st?.let { Text(it.active.model.ifBlank { "Sin conexión con la IA" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            IconButton(onClick = { vm.loadConversations(); showHistory = true }) { Icon(Icons.Filled.Menu, contentDescription = "Historial") }
            IconButton(onClick = vm::newChat) { Icon(Icons.Filled.Add, contentDescription = "Nueva conversación") }
            IconButton(onClick = onOpenSettings) { Icon(Icons.Filled.Settings, contentDescription = "Ajustes de Lyria AI") }
            IconButton(onClick = onBack) { Icon(Icons.Filled.Close, contentDescription = "Cerrar") }
        }

        val s = st
        val blocked: String? = when {
            !consent -> "Activa Lyria AI en sus ajustes para empezar a conversar."
            s == null -> null
            !s.settings.enabled -> "Lyria AI está desactivada en tus ajustes."
            !s.active.connected -> "Aún no hay una API key disponible para el proveedor activo."
            !s.can("text") -> "La conversación textual está desactivada en Capacidades."
            else -> null
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (s == null && consent) {
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            } else if (blocked != null) {
                Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LyriaPortrait(if (s?.settings?.enabled == false) LyriaMood.Sleeping else LyriaMood.Worried, Modifier.fillMaxWidth().height(170.dp))
                    Text(blocked, style = MaterialTheme.typography.bodyLarge)
                    Button(onClick = onOpenSettings) { Text("Abrir ajustes") }
                }
            } else if (messages.isEmpty()) {
                Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LyriaPortrait(if (mood == LyriaMood.Idle) LyriaMood.Greeting else mood, floating = st?.settings?.animations == true, size = 190.dp)
                    Text("¿Qué quieres leer hoy?", style = MaterialTheme.typography.titleLarge)
                    Text("Pídeme buscar una obra, abrir un capítulo o gestionar tu biblioteca. Las acciones sobre tu biblioteca siempre te pedirán confirmación.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Box(Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(messages, key = { it.key }) { m ->
                        MessageBubble(
                            m, onOpenWork = { nav.openWork(it) },
                            onConfirm = { itemKey, ok -> vm.confirm(m.key, itemKey, ok) },
                            onRetry = vm::retry,
                        )
                    }
                }
                if (busy || mood != LyriaMood.Idle) LyriaPortrait(mood, Modifier.align(Alignment.TopEnd).padding(8.dp), floating = st?.settings?.animations == true, size = 84.dp)
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }

        // Entrada
        if (blocked == null && consent && s != null) {
            if (attachments.isNotEmpty()) LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(attachments.size) { i ->
                    Box {
                        attachments[i].preview?.let { Image(it.asImageBitmap(), null, Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop) }
                        IconButton(onClick = { vm.removeAttachment(i) }, Modifier.align(Alignment.TopEnd).size(22.dp).background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f), RoundedCornerShape(50))) {
                            Icon(Icons.Filled.Close, "Quitar", Modifier.size(14.dp))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (s.can("attach")) IconButton(onClick = { if (s.settings.privacy.imageNoticeAccepted) picker.launch("image/*") else noticeForImages = true }, enabled = !busy) {
                    Icon(Icons.Filled.Add, contentDescription = "Adjuntar imagen")
                }
                OutlinedTextField(
                    value = input, onValueChange = { if (it.length <= s.limits.messageChars) input = it },
                    placeholder = { Text("Escribe a Lyria…") }, modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(22.dp), maxLines = 4,
                )
                if (busy) FilledIconButton(onClick = vm::cancel) { Icon(Icons.Filled.Close, contentDescription = "Detener") }
                else FilledIconButton(onClick = { vm.send(input); input = "" }, enabled = input.isNotBlank() || attachments.isNotEmpty()) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Enviar")
                }
            }
        }
    }

    special?.let { sp ->
        SpecialScreen(sp.mood, "Algo no va bien", sp.message, onClose = vm::dismissSpecial,
            onRetry = if (sp.retry) ({ vm.dismissSpecial(); vm.retry() }) else null, onSettings = { vm.dismissSpecial(); onOpenSettings() })
    }
    if (noticeForImages) {
        LyriaDialog(
            onDismiss = { noticeForImages = false }, icon = Icons.Filled.Star, title = "Enviar imágenes",
            actions = {
                TextButton(onClick = { noticeForImages = false }) { Text("Cancelar") }
                Button(onClick = { vm.acceptImageNotice(); noticeForImages = false; picker.launch("image/*") }) { Text("Entendido") }
            },
        ) {
            Text("Las imágenes que adjuntes se envían al proveedor de IA activo para analizarlas, y quedan sujetas a sus políticas de privacidad. Evita enviar imágenes con datos personales.")
        }
    }
    if (showHistory) HistoryDialog(vm, onClose = { showHistory = false })
}

@Composable
private fun MessageBubble(m: UiMsg, onOpenWork: (String) -> Unit, onConfirm: (String, Boolean) -> Unit, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val mine = m.role == "user"
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (m.text.isNotBlank() || m.status == MsgStatus.Streaming || m.images > 0) {
          Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!mine) LyriaPortrait(LyriaMood.Idle, round = true, size = 30.dp)
            Box(
                Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(18.dp))
                    .background(if (mine) scheme.primary else scheme.surfaceVariant)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                if (m.text.isBlank() && m.status == MsgStatus.Streaming) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(
                    (if (m.images > 0) "🖼 ×${m.images}  " else "") + m.text,
                    color = if (mine) scheme.onPrimary else scheme.onSurface, style = MaterialTheme.typography.bodyMedium,
                )
            }
          }
        }
        m.tools.forEach { Text("• $it", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant) }
        if (m.cards.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(m.cards, key = { it.id }) { c ->
                Column(Modifier.width(96.dp).clickable { onOpenWork(c.id) }) {
                    AsyncImage(AssetUrls.resolve(c.cover), c.title, Modifier.fillMaxWidth().height(138.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                    Text(c.title, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        m.confirms.forEach { c ->
            FxCard(Modifier.widthIn(max = 340.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(describeAction(c.action), style = MaterialTheme.typography.bodyMedium)
                    when (c.status) {
                        "pending" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onConfirm(c.key, true) }) { Icon(Icons.Filled.Check, null, Modifier.size(16.dp)); Text("Confirmar", Modifier.padding(start = 6.dp)) }
                            OutlinedButton(onClick = { onConfirm(c.key, false) }) { Text("Cancelar") }
                        }
                        "done" -> Text("Hecho", color = scheme.primary, style = MaterialTheme.typography.labelLarge)
                        "rejected" -> Text("Cancelado", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                        else -> Text("No se pudo completar", color = scheme.error, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        m.notice?.let { Text(it, color = scheme.error, style = MaterialTheme.typography.labelMedium) }
        if (m.status == MsgStatus.Error) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.error ?: "Error", color = scheme.error, style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f, fill = false))
            if (m.retryable) TextButton(onClick = onRetry) { Icon(Icons.Filled.Refresh, null, Modifier.size(16.dp)); Text("Reintentar", Modifier.padding(start = 4.dp)) }
        }
        if (m.status == MsgStatus.Cancelled) Text("Respuesta detenida", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun HistoryDialog(vm: AiChatViewModel, onClose: () -> Unit) {
    val list by vm.conversations.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<AiConversationSummary?>(null) }
    var title by remember { mutableStateOf("") }
    LyriaDialog(
        onDismiss = onClose, icon = Icons.Filled.Menu, title = "Conversaciones",
        actions = { TextButton(onClick = onClose) { Text("Cerrar") } },
    ) {
        when {
            list == null -> CircularProgressIndicator()
            list!!.isEmpty() -> Text("Aún no tienes conversaciones guardadas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            else -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                list!!.forEach { c ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.openConversation(c.id); onClose() }.padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(c.title.ifBlank { "Conversación" }, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { renaming = c; title = c.title }) { Icon(Icons.Filled.Edit, "Renombrar", Modifier.size(18.dp)) }
                        IconButton(onClick = { vm.deleteConversation(c.id) }) { Icon(Icons.Filled.Delete, "Eliminar", Modifier.size(18.dp)) }
                    }
                }
            }
        }
    }
    renaming?.let { c ->
        LyriaDialog(
            onDismiss = { renaming = null }, icon = Icons.Filled.Edit, title = "Renombrar",
            actions = {
                TextButton(onClick = { renaming = null }) { Text("Cancelar") }
                Button(onClick = { vm.renameConversation(c.id, title); renaming = null }, enabled = title.isNotBlank()) { Text("Guardar") }
            },
        ) { OutlinedTextField(title, { if (it.length <= 80) title = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
    }
}
