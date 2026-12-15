package com.lyria.reader.ui.profile

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Brush
import com.lyria.reader.ui.common.FxCard
import com.lyria.reader.ui.common.GlowIcon
import com.lyria.reader.ui.common.SectionLabel
import com.lyria.reader.ui.common.appear
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.lyria.reader.R
import com.lyria.reader.core.common.ApiResult
import com.lyria.reader.core.network.AssetUrls
import com.lyria.reader.core.network.ProfileLogroDto
import com.lyria.reader.core.network.ProfileResumenDto
import com.lyria.reader.core.network.ProfileTitleDto
import com.lyria.reader.core.network.UserDto
import com.lyria.reader.data.SessionState
import com.lyria.reader.domain.Gamification
import com.lyria.reader.ui.common.ErrorState
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.common.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private enum class ProfileTab(val label: String) {
    Resumen("Resumen"),
    Titulos("Títulos"),
    Logros("Logros"),
    Actividad("Actividad"),
    Estadisticas("Estadísticas"),
    Preferencias("Preferencias"),
    Editar("Editar perfil"),
}

@Composable
fun ProfileScreen(onOpenSettings: () -> Unit) {
    val container = LocalContainer.current
    val session by container.authRepository.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    when (val s = session) {
        SessionState.Loading -> CenterLoading()
        is SessionState.Failed -> ErrorState(s.error, onRetry = { scope.launch { container.authRepository.restore() } })
        SessionState.LoggedOut -> LoginForm(onOpenSettings)
        is SessionState.LoggedIn -> LoggedInProfile(user = s.user, onOpenSettings = onOpenSettings, onLogout = {
            scope.launch { container.authRepository.logout() }
        })
    }
}

@Composable
private fun CenterLoading() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
    }
}

@Composable
private fun LoggedInProfile(user: UserDto, onOpenSettings: () -> Unit, onLogout: () -> Unit) {
    val container = LocalContainer.current
    val vm: ProfileViewModel = viewModel(factory = viewModelFactory {
        initializer { ProfileViewModel(container.profileRepository, container.authRepository) }
    })
    val resumenState by vm.resumen.collectAsStateWithLifecycle()
    val syncing by vm.syncing.collectAsStateWithLifecycle()
    var tab by remember { mutableIntStateOf(0) }
    val tabs = ProfileTab.entries

    Column(Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            tabs.forEachIndexed { i, t ->
                Tab(
                    selected = tab == i,
                    onClick = { tab = i },
                    text = {
                        Text(
                            t.label,
                            color = if (tab == i) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                )
            }
        }

        when (val r = resumenState) {
            UiState.Loading -> CenterLoading()
            is UiState.Failed -> ErrorState(r.error, onRetry = { vm.refresh(sync = true) })
            is UiState.Content -> {
                val data = r.data
                // Preferir usuario del resumen (más fresco tras sync)
                val u = data.usuario
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (syncing) {
                        Text("Sincronizando logros…", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = {
                            val dir = if (targetState > initialState) 1 else -1
                            (fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 6 * dir }) togetherWith
                                (fadeOut(tween(160)) + slideOutHorizontally(tween(200)) { -it / 8 * dir })
                        },
                        label = "profileTab",
                    ) { idx ->
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (tabs[idx]) {
                                ProfileTab.Resumen -> ResumenTab(u, data, onGoTitulos = { tab = 1 }, onEdit = { tab = tabs.indexOf(ProfileTab.Editar) })
                                ProfileTab.Titulos -> TitulosTab(u, data.titulos, onEquip = vm::setActiveTitle)
                                ProfileTab.Logros -> LogrosTab(data)
                                ProfileTab.Actividad -> ActividadTab(data)
                                ProfileTab.Estadisticas -> StatsTab(data)
                                ProfileTab.Preferencias -> PrefsTab(onLogout)
                                ProfileTab.Editar -> EditTab(u, onOpenSettings, onLogout)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AvatarBlock(user: UserDto, size: Int = 96) {
    if (!user.avatar.isNullOrBlank()) {
        AsyncImage(
            model = AssetUrls.resolve(user.avatar),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size.dp).clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
        )
    } else {
        Box(
            Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                (user.username ?: user.correo).firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ResumenTab(user: UserDto, data: ProfileResumenDto, onGoTitulos: () -> Unit, onEdit: () -> Unit) {
    val xp = user.xp
    val progress = Gamification.xpProgress(xp)
    val level = maxOf(user.level, progress.level)
    val rank = Gamification.rankForLevel(level)
    val stats = data.stats
    val scheme = MaterialTheme.colorScheme
    val animatedPct by animateFloatAsState(progress.pct.coerceIn(0f, 1f), tween(900), label = "xp")

    // Tarjeta principal: gradiente del tema + botón de editar arriba a la derecha.
    FxCard(Modifier.fillMaxWidth().appear(0)) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(listOf(scheme.primary.copy(alpha = 0.22f), androidx.compose.ui.graphics.Color.Transparent)),
                ),
            )
            FilledTonalIconButton(
                onClick = onEdit,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).size(36.dp),
            ) { Icon(Icons.Filled.Edit, contentDescription = "Editar perfil", modifier = Modifier.size(18.dp)) }

            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AvatarBlock(user, 92)
                Spacer(Modifier.height(10.dp))
                Text(user.username ?: stringResource(R.string.profile_no_username), style = MaterialTheme.typography.headlineSmall, color = scheme.onSurface, fontWeight = FontWeight.Bold)
                Text(user.correo, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("${rank.label} · Nv. $level", filled = true)
                    if (!user.activeTitle.isNullOrBlank()) Pill(user.activeTitle) else Pill("Equipa un título", onClick = onGoTitulos)
                }
                if (user.bio.isNotBlank()) {
                    Text(user.bio, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface, modifier = Modifier.padding(top = 12.dp))
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Experiencia", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                    Text("${progress.into} / ${progress.need} XP", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
                LinearProgressIndicator(
                    progress = { animatedPct },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = scheme.primary,
                    trackColor = scheme.surfaceVariant,
                )
            }
        }
    }

    SectionLabel("Tu actividad")
    val tiles = listOf(
        stats.capitulos.toString() to "Capítulos",
        stats.completadas.toString() to "Completadas",
        stats.favoritos.toString() to "Favoritos",
        "$xp XP" to "Experiencia",
        "${stats.rachaActual} d" to "Racha actual",
        "${stats.rachaMejor} d" to "Mejor racha",
        stats.diasActivos.toString() to "Días activos",
        stats.ultimos7.toString() to "Últimos 7 días",
    )
    tiles.chunked(2).forEachIndexed { row, pair ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            pair.forEachIndexed { col, (v, l) -> StatCard(Modifier.weight(1f).appear(60 + (row * 2 + col) * 40), v, l) }
        }
    }
}

@Composable
private fun Pill(text: String, filled: Boolean = false, onClick: (() -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = if (filled) scheme.onPrimary else scheme.primary,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(shape)
            .background(if (filled) scheme.primary else scheme.primary.copy(alpha = 0.12f))
            .border(1.dp, scheme.primary.copy(alpha = 0.5f), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 5.dp),
    )
}

@Composable
private fun StatCard(modifier: Modifier, value: String, label: String) {
    FxCard(modifier, corner = 16.dp) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TitulosTab(user: UserDto, titles: List<ProfileTitleDto>, onEquip: (String?) -> Unit) {
    Text("Títulos desbloqueados", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Text(
        "Toca un título desbloqueado para equiparlo. Vuelve a tocarlo para quitarlo.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    val unlocked = titles.filter { it.desbloqueado }
    val locked = titles.filter { !it.desbloqueado }
    if (unlocked.isEmpty()) {
        Text("Lee capítulos para desbloquear títulos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            unlocked.forEach { t ->
                val active = user.activeTitle == t.nombre
                FxCard(Modifier.fillMaxWidth(), onClick = { onEquip(if (active) null else t.nombre) }, corner = 16.dp) {
                  Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    GlowIcon(if (active) Icons.Filled.Check else Icons.Filled.Star, size = 36.dp)
                    Column(Modifier.weight(1f)) {
                        Text(t.nombre + if (active) " ✓" else "", fontWeight = FontWeight.SemiBold, color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text(t.descripcion, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
            }
        }
    }
    if (locked.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Text("Por desbloquear", style = MaterialTheme.typography.titleSmall)
        locked.forEach { t ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text(t.nombre, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(t.descripcion, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (t.objetivo > 1) {
                    LinearProgressIndicator(
                        progress = { (t.progreso.toFloat() / t.objetivo).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(4.dp),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text("${t.progreso} / ${t.objetivo}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun LogrosTab(data: ProfileResumenDto) {
    val logros = data.logros
    val done = logros.count { it.desbloqueado }
    val xp = logros.filter { it.reclamado || it.desbloqueado }.sumOf { it.xp }
    Text("Logros", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Text("$done / ${logros.size} · $xp XP en recompensas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    LinearProgressIndicator(
        progress = { if (logros.isEmpty()) 0f else done.toFloat() / logros.size },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = MaterialTheme.colorScheme.primary,
    )

    var cat by remember { mutableStateOf("todos") }
    val cats = listOf("todos") + data.categorias.map { it.id }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cats.forEach { c ->
            val label = data.categorias.find { it.id == c }?.nombre ?: "Todos"
            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(label) })
        }
    }

    val list = if (cat == "todos") logros else logros.filter { it.categoria == cat }
    list.forEach { l -> LogroRow(l) }
}

@Composable
private fun LogroRow(l: ProfileLogroDto) {
    FxCard(Modifier.fillMaxWidth(), corner = 16.dp) {
      Column(Modifier.fillMaxWidth().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                l.nombre + if (l.desbloqueado) " ✓" else "",
                fontWeight = FontWeight.SemiBold,
                color = if (l.desbloqueado) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text("+${l.xp} XP", color = if (l.desbloqueado) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        Text(l.descripcion, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (l.objetivo > 1) {
            LinearProgressIndicator(
                progress = { (l.progreso.toFloat() / l.objetivo).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp).height(4.dp),
                color = MaterialTheme.colorScheme.primary,
            )
            Text("${l.progreso} / ${l.objetivo}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
}

@Composable
private fun ActividadTab(data: ProfileResumenDto) {
    Text("Actividad reciente", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    val items = data.actividad.recientes
    if (items.isEmpty()) {
        Text("Aún no hay lecturas registradas en tu cuenta.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    items.forEach { it ->
      FxCard(Modifier.fillMaxWidth(), corner = 16.dp) {
        Row(
            Modifier.fillMaxWidth().padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val cover = AssetUrls.resolve(it.cover)
            if (cover != null) {
                AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)))
            } else {
                Box(Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
            }
            Column(Modifier.weight(1f)) {
                Text(it.titulo, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                val cap = it.capitulo?.let { n -> "Cap. ${if (n % 1.0 == 0.0) n.toInt() else n}" } ?: "Capítulo"
                Text("$cap · ${it.leidoEn?.take(10) ?: ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
      }
    }
}

@Composable
private fun StatsTab(data: ProfileResumenDto) {
    val s = data.stats
    Text("Estadísticas", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    val rows = listOf(
        "Capítulos leídos" to s.capitulos.toString(),
        "Obras distintas" to s.obras.toString(),
        "Obras completadas" to s.completadas.toString(),
        "Favoritos" to s.favoritos.toString(),
        "En listas" to s.obrasEnListas.toString(),
        "Géneros tocados" to s.generos.toString(),
        "Días activos" to s.diasActivos.toString(),
        "Racha actual" to "${s.rachaActual} días",
        "Mejor racha" to "${s.rachaMejor} días",
        "Máx. en un día" to s.maxPorDia.toString(),
        "Últimos 7 días" to s.ultimos7.toString(),
        "Últimos 30 días" to s.ultimos30.toString(),
        "Promedio / día activo" to s.promedioPorDia.toString(),
        "Comentarios" to s.comentarios.toString(),
        "Primera lectura" to (s.primeraLectura?.take(10) ?: "—"),
    )
    FxCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            rows.forEach { (label, value) ->
                Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(value, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun PrefsTab(onLogout: () -> Unit) {
    Text("Preferencias del perfil", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Text(
        "Las preferencias avanzadas del perfil (pestaña inicial, mostrar correo, avisos de logros) se guardan en la cuenta desde la web. En Android puedes gestionar sesión y ajustes de la app aquí.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.logout))
    }
}

@Composable
private fun EditTab(user: UserDto, onOpenSettings: () -> Unit, onLogout: () -> Unit) {
    val container = LocalContainer.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by remember(user.username) { mutableStateOf(user.username.orEmpty()) }
    var bio by remember(user.bio) { mutableStateOf(user.bio) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            saving = true; error = null; message = null
            val dataUrl = withContext(Dispatchers.IO) { uriToJpegDataUrl(context, uri) }
            if (dataUrl == null) {
                error = context.getString(R.string.profile_error); saving = false; return@launch
            }
            when (container.authRepository.updateProfile(avatarDataUrl = dataUrl)) {
                is ApiResult.Success -> message = context.getString(R.string.profile_saved)
                else -> error = context.getString(R.string.profile_error)
            }
            saving = false
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AvatarBlock(user, 104)
        TextButton(onClick = { pickImage.launch("image/*") }, enabled = !saving) {
            Text(stringResource(R.string.profile_pick_avatar))
        }
        OutlinedTextField(
            value = username,
            onValueChange = { if (it.length <= 20) username = it },
            label = { Text(stringResource(R.string.profile_username)) },
            supportingText = { Text(stringResource(R.string.profile_username_rules)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = bio,
            onValueChange = { if (it.length <= 300) bio = it },
            label = { Text(stringResource(R.string.profile_bio)) },
            supportingText = { Text("${bio.length} / 300") },
            modifier = Modifier.fillMaxWidth(),
            minLines = 2,
            maxLines = 4,
        )
        Button(
            onClick = {
                scope.launch {
                    saving = true; error = null; message = null
                    when (container.authRepository.updateProfile(username = username.trim().ifBlank { null }, bio = bio)) {
                        is ApiResult.Success -> message = context.getString(R.string.profile_saved)
                        else -> error = context.getString(R.string.profile_error)
                    }
                    saving = false
                }
            },
            enabled = !saving && username.trim().length >= 3,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(if (saving) stringResource(R.string.profile_saving) else stringResource(R.string.profile_save))
        }
        message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (saving) CircularProgressIndicator(Modifier.size(22.dp))
        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.settings_title)) }
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.logout)) }
    }
}

private fun uriToJpegDataUrl(context: android.content.Context, uri: Uri): String? = try {
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri))
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
    }
    val size = minOf(bitmap.width, bitmap.height)
    val x = (bitmap.width - size) / 2
    val y = (bitmap.height - size) / 2
    val squared = Bitmap.createBitmap(bitmap, x, y, size, size)
    val scaled = Bitmap.createScaledBitmap(squared, 200, 200, true)
    val baos = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 80, baos)
    val b64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    "data:image/jpeg;base64,$b64"
} catch (_: Exception) {
    null
}

@Composable
private fun LoginForm(onOpenSettings: () -> Unit) {
    val container = LocalContainer.current
    val vm: LoginViewModel = viewModel(factory = viewModelFactory { initializer { LoginViewModel(container.authRepository) } })
    val ui by vm.ui.collectAsStateWithLifecycle()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.login_title), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        if (!ui.codeSent) {
            Text(stringResource(R.string.login_body))
            OutlinedTextField(
                value = ui.email, onValueChange = vm::onEmail, singleLine = true,
                label = { Text(stringResource(R.string.login_email)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = vm::sendCode, enabled = !ui.loading, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.login_send_code))
            }
        } else {
            Text(stringResource(R.string.login_code_sent, ui.email.trim()))
            OutlinedTextField(
                value = ui.code, onValueChange = vm::onCode, singleLine = true,
                label = { Text(stringResource(R.string.login_code)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(onClick = vm::verify, enabled = !ui.loading && ui.code.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.login_verify))
            }
            TextButton(onClick = vm::changeEmail) { Text(stringResource(R.string.login_change_email)) }
        }
        if (ui.loading) CircularProgressIndicator()
        (ui.errorRes?.let { stringResource(it) } ?: ui.errorText)?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_title)) }
    }
}
