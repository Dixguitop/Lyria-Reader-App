package com.lyria.reader.ui.common

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.lyria.reader.R
import com.lyria.reader.core.datastore.SettingsStore
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Enlaces de comunidad y apoyo (misma fuente que la web). */
object SocialLinks {
    const val DISCORD = "https://discord.gg/c9TMgFfNGH"
    const val TIKTOK = "https://www.tiktok.com/@lyria.reader?_r=1&_t=ZS-9CA5PgqvKia"
    const val KOFI = "https://ko-fi.com/dixguitop"
}

/**
 * Botón flotante de comunidad (corazón): arrastrable, recuerda posición y abre el panel social.
 * Independiente del FAB de Lyria AI.
 */
@Composable
fun SocialFab(
    settings: SettingsStore,
    topInset: androidx.compose.ui.unit.Dp,
    bottomInset: androidx.compose.ui.unit.Dp,
    onOpen: () -> Unit,
) {
    val sizeDp = 48.dp
    val scope = rememberCoroutineScope()
    val savedX by settings.socialFabX.collectAsState(initial = null)
    val savedY by settings.socialFabY.collectAsState(initial = null)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val sizePx = with(density) { sizeDp.toPx() }
        val margin = with(density) { 12.dp.toPx() }
        val minX = margin
        val maxX = (with(density) { maxWidth.toPx() } - sizePx - margin).coerceAtLeast(minX)
        val minY = with(density) { topInset.toPx() } + margin
        val maxY = (with(density) { (maxHeight - bottomInset).toPx() } - sizePx - margin).coerceAtLeast(minY)
        // Por defecto: abajo a la izquierda (el de Lyria suele ir a la derecha).
        var x by mutableFloatStateOf(Float.NaN)
        var y by mutableFloatStateOf(Float.NaN)
        LaunchedEffect(savedX, savedY, maxX, maxY) {
            x = (savedX?.let { minX + it * (maxX - minX) } ?: minX).coerceIn(minX, maxX)
            y = (savedY?.let { minY + it * (maxY - minY) } ?: maxY).coerceIn(minY, maxY)
        }
        if (!x.isNaN() && !y.isNaN()) {
            val scheme = MaterialTheme.colorScheme
            Box(
                Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .size(sizeDp)
                    .shadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(scheme.surface)
                    .border(1.5.dp, scheme.primary.copy(alpha = 0.55f), CircleShape)
                    .pointerInput(maxX, maxY) {
                        detectDragGestures(
                            onDragEnd = {
                                val fx = if (maxX > minX) (x - minX) / (maxX - minX) else 0f
                                val fy = if (maxY > minY) (y - minY) / (maxY - minY) else 1f
                                scope.launch { settings.setSocialFab(fx, fy) }
                            },
                        ) { change, drag ->
                            change.consume()
                            x = (x + drag.x).coerceIn(minX, maxX)
                            y = (y + drag.y).coerceIn(minY, maxY)
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures(onTap = { onOpen() }) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = stringResource(R.string.social_fab_cd),
                    tint = scheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** Panel de comunidad y apoyo (Discord, TikTok, Ko-fi). */
@Composable
fun SocialSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: ActivityNotFoundException) { /* sin navegador */ }
    }
    LyriaDialog(
        onDismiss = onDismiss,
        icon = Icons.Filled.Favorite,
        title = stringResource(R.string.social_title),
        subtitle = stringResource(R.string.social_subtitle),
        actions = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.info_close)) }
        },
    ) {
        SocialRow(emoji = "🎮", label = stringResource(R.string.social_discord)) { open(SocialLinks.DISCORD) }
        SocialRow(emoji = "🎵", label = stringResource(R.string.social_tiktok)) { open(SocialLinks.TIKTOK) }
        SocialRow(emoji = "☕", label = stringResource(R.string.social_kofi)) { open(SocialLinks.KOFI) }
        Text(
            stringResource(R.string.social_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun SocialRow(emoji: String, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .clickableNoIndication(onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(emoji, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun Modifier.clickableNoIndication(onClick: () -> Unit): Modifier =
    this.then(
        Modifier.pointerInput(onClick) {
            detectTapGestures(onTap = { onClick() })
        },
    )
