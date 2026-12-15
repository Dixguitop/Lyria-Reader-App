package com.lyria.reader.ai

import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.lyria.reader.core.network.AssetUrls
import com.lyria.reader.ui.common.FxCard
import com.lyria.reader.ui.common.GlowIcon
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.common.LyriaDialog
import com.lyria.reader.ui.common.SectionLabel
import com.lyria.reader.ui.common.appear
import kotlinx.coroutines.launch
import java.util.Locale

/** Texto legible sobre el color de acento (en temas claros como Obsidiana el acento es casi blanco). */
private fun readableOn(color: Color): Color = if (color.luminance() > 0.6f) Color(0xFF111111) else Color.White

private data class Suggestion(val icon: ImageVector, val title: String, val subtitle: String, val prompt: String, val capability: String?)

private val SUGGESTIONS = listOf(
    Suggestion(Icons.Filled.Search, "Buscar una obra", "Mangas, manhwas y manhuas", "Quiero buscar una obra nueva para leer", "search"),
    Suggestion(Icons.Filled.PlayArrow, "Seguir leyendo", "Retoma donde lo dejaste", "Quiero seguir leyendo donde lo dejé", null),
    Suggestion(Icons.Filled.Favorite, "Mi biblioteca", "Favoritos y listas", "Llévame a mi biblioteca", "navigation"),
    Suggestion(Icons.Filled.Star, "Recomiéndame", "Algo para leer hoy", "Recomiéndame algo para leer hoy", "search"),
)

@Composable
fun AiChatScreen(nav: AiNav, onBack: () -> Unit, onOpenSettings: () -> Unit, page: String?) {
    val container = LocalContainer.current
    val context = LocalContext.current
    // El ViewModel vive en la Activity (no en esta pantalla): al minimizar, la conversación —y la respuesta en curso— se conservan.
    val owner = remember(context) {
        var c = context
        while (c is android.content.ContextWrapper && c !is androidx.activity.ComponentActivity) c = c.baseContext
        c as? androidx.activity.ComponentActivity
    } ?: checkNotNull(LocalViewModelStoreOwner.current)
    val vm: AiChatViewModel = viewModel(viewModelStoreOwner = owner, factory = viewModelFactory { initializer { AiChatViewModel(container) } })
    val consent by container.settingsStore.aiConsent.collectAsStateWithLifecycle(initialValue = false)
    val st by vm.state.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val mood by vm.mood.collectAsStateWithLifecycle()
    val special by vm.special.collectAsStateWithLifecycle()
    val elapsed by vm.elapsed.collectAsStateWithLifecycle()
    val attachments by vm.attachments.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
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

    val s = st
    val blocked: String? = when {
        !consent -> "Activa Lyria AI en sus ajustes para empezar a conversar."
        s == null -> null
        !s.settings.enabled -> "Lyria AI está desactivada en tus ajustes."
        !s.active.connected -> "Aún no hay una API key disponible para el proveedor activo."
        !s.can("text") -> "La conversación textual está desactivada en Capacidades."
        else -> null
    }
    val status = when {
        busy && mood == LyriaMood.Working -> "Trabajando…" + (if (elapsed >= 4) " $elapsed s" else "")
        busy && mood == LyriaMood.Thinking -> "Pensando…" + (if (elapsed >= 4) " $elapsed s" else "")
        busy -> "Escribiendo…"
        s == null -> "Cargando…"
        !s.active.connected -> "Sin conexión con la IA"
        else -> s.active.model.ifBlank { "Lista para ayudarte" }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ChatHeader(
            status = status,
            online = s?.active?.connected == true,
            mood = if (mood.special) LyriaMood.Idle else mood,
            onHistory = { vm.loadConversations(); showHistory = true },
            onNew = vm::newChat,
            onSettings = onOpenSettings,
            onMinimize = onBack,
            onClose = { vm.newChat(); onBack() },   // cerrar = terminar la conversación; minimizar la conserva
        )

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                s == null && consent -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                blocked != null -> BlockedCard(blocked, sleeping = s?.settings?.enabled == false, onSettings = onOpenSettings)
                messages.isEmpty() -> WelcomeHero(
                    mood = if (mood == LyriaMood.Idle) LyriaMood.Greeting else mood,
                    floating = s?.settings?.animations == true,
                    can = { cap -> s?.can(cap) == true },
                    onPick = { prompt -> vm.send(prompt) },
                )
                else -> LazyColumn(
                    Modifier.fillMaxSize(), state = listState,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(messages, key = { it.key }) { m ->
                        MessageBubble(
                            m, onOpenWork = { nav.openWork(it) },
                            onConfirm = { itemKey, ok -> vm.confirm(m.key, itemKey, ok) },
                            onRetry = vm::retry,
                            onCopy = { text -> clipboard.setText(AnnotatedString(text)); scope.launch { snackbar.showSnackbar("Copiado") } },
                        )
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }

        if (blocked == null && consent && s != null) {
            ChatInput(
                input = input, onInput = { input = it }, limit = s.limits.messageChars, busy = busy,
                canAttach = s.can("attach"), attachments = attachments, onRemoveAttachment = vm::removeAttachment,
                onAttach = { if (s.settings.privacy.imageNoticeAccepted) picker.launch("image/*") else noticeForImages = true },
                onSend = { vm.send(input); input = "" }, onStop = vm::cancel,
                thinking = s.settings.thinking, onThinking = vm::setThinking, elapsed = elapsed,
            )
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

// ───────────────────────────── Cabecera ─────────────────────────────

@Composable
private fun ChatHeader(
    status: String, online: Boolean, mood: LyriaMood,
    onHistory: () -> Unit, onNew: () -> Unit, onSettings: () -> Unit, onMinimize: () -> Unit, onClose: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    FxCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), corner = 24.dp) {
        Row(
            Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                LyriaPortrait(mood, round = true, size = 46.dp)
                Box(
                    Modifier.align(Alignment.BottomEnd).size(13.dp).clip(CircleShape)
                        .background(if (online) scheme.primary else scheme.onSurfaceVariant)
                        .border(2.dp, scheme.surface, CircleShape),
                )
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Lyria AI", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                Text(status, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            HeaderAction(Icons.Filled.Menu, "Historial", onHistory)
            HeaderAction(Icons.Filled.Add, "Nueva conversación", onNew)
            HeaderAction(Icons.Filled.Settings, "Ajustes de Lyria AI", onSettings)
            HeaderAction(Icons.Filled.KeyboardArrowDown, "Minimizar", onMinimize)
            HeaderAction(Icons.Filled.Close, "Cerrar y terminar la conversación", onClose)
        }
    }
}

@Composable
private fun HeaderAction(icon: ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(icon, contentDescription = description, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
    }
}

// ───────────────────────────── Estados vacíos ─────────────────────────────

@Composable
private fun WelcomeHero(mood: LyriaMood, floating: Boolean, can: (String) -> Boolean, onPick: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val items = SUGGESTIONS.filter { it.capability == null || can(it.capability) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FxCard(Modifier.fillMaxWidth().appear(0), corner = 28.dp) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LyriaPortrait(mood, floating = floating, size = 170.dp)
                Text("¿Qué quieres leer hoy?", style = MaterialTheme.typography.titleLarge, color = scheme.onSurface, textAlign = TextAlign.Center)
                Text(
                    "Pídeme buscar una obra, abrir un capítulo o gestionar tu biblioteca. Las acciones sobre tu biblioteca siempre te pedirán confirmación.",
                    style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
            }
        }
        if (items.isNotEmpty()) {
            SectionLabel("Prueba con…")
            items.chunked(2).forEachIndexed { row, pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEachIndexed { col, sg ->
                        SuggestionCard(sg, Modifier.weight(1f).appear(80 + (row * 2 + col) * 50)) { onPick(sg.prompt) }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SuggestionCard(sg: Suggestion, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FxCard(modifier, onClick = onClick, corner = 18.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            GlowIcon(sg.icon, size = 38.dp)
            Text(sg.title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
            Text(sg.subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BlockedCard(message: String, sleeping: Boolean, onSettings: () -> Unit) {
    Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        FxCard(Modifier.fillMaxWidth().appear(0), corner = 28.dp) {
            Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LyriaPortrait(if (sleeping) LyriaMood.Sleeping else LyriaMood.Worried, Modifier.fillMaxWidth().height(170.dp))
                Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
                Button(onClick = onSettings) {
                    Icon(Icons.Filled.Settings, null, Modifier.size(16.dp))
                    Text("Abrir ajustes", Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

// ───────────────────────────── Mensajes ─────────────────────────────

@Composable
private fun MessageBubble(
    m: UiMsg, onOpenWork: (String) -> Unit, onConfirm: (String, Boolean) -> Unit,
    onRetry: () -> Unit, onCopy: (String) -> Unit,
) {
    if (m.role == "user") UserBubble(m) else AssistantMessage(m, onOpenWork, onConfirm, onRetry, onCopy)
}

@Composable
private fun UserBubble(m: UiMsg) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        Box(
            Modifier.widthIn(max = 300.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                .background(Brush.linearGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.78f))))
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            SelectionContainer {
                Text(
                    (if (m.images > 0) "🖼 ×${m.images}  " else "") + m.text,
                    color = readableOn(scheme.primary), style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun AssistantMessage(
    m: UiMsg, onOpenWork: (String) -> Unit, onConfirm: (String, Boolean) -> Unit,
    onRetry: () -> Unit, onCopy: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val streaming = m.status == MsgStatus.Streaming
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
        LyriaPortrait(LyriaMood.Idle, round = true, size = 34.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (m.text.isNotBlank() || streaming || m.images > 0) {
                FxCard(Modifier.widthIn(max = 340.dp), corner = 18.dp) {
                    Box(Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                        if (m.text.isBlank()) TypingDots()
                        else {
                            val codeBg = scheme.onSurface.copy(alpha = 0.10f)
                            val rendered = remember(m.text, codeBg) { renderChatMarkdown(m.text, codeBg) }
                            SelectionContainer { Text(rendered, color = scheme.onSurface, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
            m.tools.forEach { ToolChip(it) }
            if (m.cards.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(m.cards, key = { it.id }) { c -> WorkCardItem(c) { onOpenWork(c.id) } }
            }
            m.confirms.forEach { c -> ConfirmCard(c, onConfirm) }
            m.notice?.let { Text(it, color = scheme.error, style = MaterialTheme.typography.labelMedium) }
            if (m.status == MsgStatus.Error) ErrorCard(m.error ?: "Error", m.retryable, onRetry)
            if (m.status == MsgStatus.Cancelled) Text("Respuesta detenida", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            if (m.status == MsgStatus.Done && m.text.isNotBlank()) {
                Text(
                    "Copiar", style = MaterialTheme.typography.labelSmall, color = scheme.primary,
                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onCopy(m.text) }.padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TypingDots() {
    val color = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "escribiendo")
    Row(Modifier.padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val a by transition.animateFloat(
                initialValue = 0.25f, targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durationMillis = 600, delayMillis = i * 160), RepeatMode.Reverse),
                label = "punto$i",
            )
            Box(Modifier.size(7.dp).graphicsLayer { alpha = a }.background(color, CircleShape))
        }
    }
}

@Composable
private fun ToolChip(text: String) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Row(
        Modifier.clip(shape).background(scheme.primary.copy(alpha = 0.12f)).border(1.dp, scheme.primary.copy(alpha = 0.3f), shape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(Icons.Filled.Check, null, Modifier.size(12.dp), tint = scheme.primary)
        Text(text, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun WorkCardItem(c: AiCard, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.width(116.dp).height(168.dp).clip(shape)
            .border(1.dp, Brush.linearGradient(listOf(scheme.primary.copy(alpha = 0.55f), scheme.primary.copy(alpha = 0.08f))), shape)
            .clickable(onClick = onClick),
    ) {
        AsyncImage(AssetUrls.resolve(c.cover), c.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color(0xCC000000))))
        Text(
            c.title, Modifier.align(Alignment.BottomStart).padding(8.dp),
            color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ConfirmCard(c: ConfirmItem, onConfirm: (String, Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val icon = when (c.action.type) {
        "set_favorite" -> Icons.Filled.Favorite
        "set_reading_status" -> Icons.Filled.Check
        "open_work", "open_chapter" -> Icons.Filled.PlayArrow
        else -> Icons.Filled.Star
    }
    FxCard(Modifier.widthIn(max = 340.dp), corner = 18.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlowIcon(icon, size = 38.dp)
                Column(Modifier.weight(1f)) {
                    Text("Confirmación", style = MaterialTheme.typography.labelSmall, color = scheme.primary)
                    Text(describeAction(c.action), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
                }
            }
            when (c.status) {
                "pending" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onConfirm(c.key, true) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Check, null, Modifier.size(16.dp)); Text("Confirmar", Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(onClick = { onConfirm(c.key, false) }, modifier = Modifier.weight(1f)) { Text("Cancelar") }
                }
                "done" -> StatusLine(Icons.Filled.Check, "Hecho", scheme.primary)
                "rejected" -> StatusLine(Icons.Filled.Close, "Cancelado", scheme.onSurfaceVariant)
                else -> StatusLine(Icons.Filled.Warning, "No se pudo completar", scheme.error)
            }
        }
    }
}

@Composable
private fun StatusLine(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, Modifier.size(16.dp), tint = color)
        Text(text, style = MaterialTheme.typography.labelLarge, color = color)
    }
}

@Composable
private fun ErrorCard(message: String, retryable: Boolean, onRetry: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FxCard(Modifier.widthIn(max = 340.dp), accent = scheme.error, corner = 16.dp) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Filled.Warning, null, Modifier.size(20.dp), tint = scheme.error)
                Text(message, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface, modifier = Modifier.weight(1f))
            }
            if (retryable) TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Filled.Refresh, null, Modifier.size(16.dp)); Text("Reintentar", Modifier.padding(start = 4.dp))
            }
        }
    }
}

// ───────────────────────────── Entrada ─────────────────────────────

@Composable
private fun ChatInput(
    input: String, onInput: (String) -> Unit, limit: Int, busy: Boolean, canAttach: Boolean,
    attachments: List<AiImage>, onRemoveAttachment: (Int) -> Unit,
    onAttach: () -> Unit, onSend: () -> Unit, onStop: () -> Unit,
    thinking: String, onThinking: (String) -> Unit, elapsed: Int,
) {
    val scheme = MaterialTheme.colorScheme
    val canSend = input.isNotBlank() || attachments.isNotEmpty()
    val active = busy || canSend
    val shape = RoundedCornerShape(28.dp)
    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (attachments.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(attachments.size) { i ->
                Box {
                    attachments[i].preview?.let { Image(it.asImageBitmap(), null, Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop) }
                    IconButton(
                        onClick = { onRemoveAttachment(i) },
                        modifier = Modifier.align(Alignment.TopEnd).size(22.dp).background(scheme.surface.copy(alpha = 0.85f), CircleShape),
                    ) { Icon(Icons.Filled.Close, "Quitar", Modifier.size(14.dp)) }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            ThinkingChip(thinking, enabled = !busy, onPick = onThinking)
            if (busy && elapsed >= 4) Text("${thinkingLabel(thinking)} · $elapsed s", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
        }
        Row(
            Modifier.fillMaxWidth().clip(shape).background(scheme.surface)
                .border(1.dp, Brush.linearGradient(listOf(scheme.primary.copy(alpha = 0.5f), scheme.primary.copy(alpha = 0.1f))), shape)
                .padding(start = 4.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (canAttach) IconButton(onClick = onAttach, enabled = !busy, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Filled.Add, contentDescription = "Adjuntar imagen", tint = scheme.primary)
            }
            TextField(
                value = input, onValueChange = { if (it.length <= limit) onInput(it) },
                placeholder = { Text("Escribe a Lyria…") }, modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(22.dp), maxLines = 5,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent,
                    cursorColor = scheme.primary,
                ),
            )
            Box(
                Modifier.padding(bottom = 4.dp).size(44.dp).clip(CircleShape)
                    .background(if (active) Brush.linearGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.75f))) else SolidColor(scheme.surfaceVariant))
                    .clickable(enabled = active, role = Role.Button, onClick = if (busy) onStop else onSend),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (busy) Icons.Filled.Close else Icons.AutoMirrored.Filled.Send,
                    contentDescription = if (busy) "Detener" else "Enviar",
                    tint = if (active) readableOn(scheme.primary) else scheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        if (input.length > limit * 8 / 10) {
            Text("${input.length}/$limit", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, modifier = Modifier.align(Alignment.End))
        } else if (input.isEmpty() && attachments.isEmpty()) {
            Text(
                "Lyria puede equivocarse. Verifica lo importante.",
                style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

// ───────────────────────────── Nivel de pensamiento ─────────────────────────────

/** id, etiqueta, descripción. El servidor traduce cada nivel al ajuste de su modelo. */
internal val THINKING_LEVELS = listOf(
    Triple("fast", "Rápido", "Responde enseguida. Ideal para el día a día."),
    Triple("balanced", "Equilibrado", "Piensa un poco antes de responder."),
    Triple("deep", "Profundo", "Se toma su tiempo para razonar. Puede tardar más de un minuto."),
)
internal fun thinkingLabel(id: String) = THINKING_LEVELS.firstOrNull { it.first == id }?.second ?: "Rápido"

@Composable
private fun ThinkingChip(value: String, enabled: Boolean, onPick: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Box {
        Row(
            Modifier.clip(shape).background(scheme.primary.copy(alpha = 0.12f)).border(1.dp, scheme.primary.copy(alpha = if (enabled) 0.45f else 0.2f), shape)
                .clickable(enabled = enabled) { open = true }.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Filled.Star, null, Modifier.size(13.dp), tint = scheme.primary)
            Text(thinkingLabel(value), style = MaterialTheme.typography.labelMedium, color = scheme.onSurface)
            Icon(Icons.Filled.KeyboardArrowUp, null, Modifier.size(14.dp), tint = scheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            THINKING_LEVELS.forEach { (id, label, desc) ->
                DropdownMenuItem(
                    onClick = { open = false; if (id != value) onPick(id) },
                    text = {
                        Column {
                            Text(label + if (id == value) "  ✓" else "", style = MaterialTheme.typography.titleSmall, color = if (id == value) scheme.primary else scheme.onSurface)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.widthIn(max = 240.dp))
                        }
                    },
                )
            }
        }
    }
}

// ───────────────────────────── Historial ─────────────────────────────

@Composable
private fun HistoryDialog(vm: AiChatViewModel, onClose: () -> Unit) {
    val list by vm.conversations.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<AiConversationSummary?>(null) }
    var title by remember { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme
    LyriaDialog(
        onDismiss = onClose, icon = Icons.Filled.Menu, title = "Conversaciones",
        actions = { TextButton(onClick = onClose) { Text("Cerrar") } },
    ) {
        val items = list
        when {
            items == null -> CircularProgressIndicator()
            items.isEmpty() -> Text("Aún no tienes conversaciones guardadas.", color = scheme.onSurfaceVariant)
            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { c ->
                    FxCard(Modifier.fillMaxWidth(), onClick = { vm.openConversation(c.id); onClose() }, corner = 14.dp) {
                        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.title.ifBlank { "Conversación" }, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                c.updatedAt?.takeIf { it.length >= 10 }?.let { Text(it.take(10), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant) }
                            }
                            IconButton(onClick = { renaming = c; title = c.title }) { Icon(Icons.Filled.Edit, "Renombrar", Modifier.size(18.dp)) }
                            IconButton(onClick = { vm.deleteConversation(c.id) }) { Icon(Icons.Filled.Delete, "Eliminar", Modifier.size(18.dp)) }
                        }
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
