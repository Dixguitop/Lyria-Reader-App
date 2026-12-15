package com.lyria.reader.ui.common

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lyria.reader.R
import com.lyria.reader.core.datastore.SettingsStore

/** Enlaces de comunidad y apoyo (misma fuente que la web: constants/links.js). */
object SocialLinks {
    const val DISCORD = "https://discord.gg/c9TMgFfNGH"
    const val TIKTOK = "https://www.tiktok.com/@lyria.reader?_r=1&_t=ZS-9CA5PgqvKia"
    const val KOFI = "https://ko-fi.com/dixguitop"
}

/**
 * Botón flotante de comunidad (corazón): arrastrable, recuerda posición y abre el panel social.
 * Por defecto va abajo a la derecha (como en la web); el de Lyria AI queda encima.
 */
@Composable
fun SocialFab(
    settings: SettingsStore,
    topInset: Dp,
    bottomInset: Dp,
    onOpen: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    DraggableFab(
        size = 48.dp,
        savedX = settings.socialFabX,
        savedY = settings.socialFabY,
        defaultFx = 1f,
        defaultFy = 1f,
        topReserved = topInset,
        bottomReserved = bottomInset,
        label = stringResource(R.string.social_fab_cd),
        onSave = { x, y -> settings.setSocialFab(x, y) },
        onTap = onOpen,
    ) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                // Halo suave del color de acento (el tema manda).
                val r = this.size.minDimension * 0.85f
                drawCircle(
                    Brush.radialGradient(listOf(scheme.primary.copy(alpha = 0.28f), Color.Transparent), center = center, radius = r),
                    radius = r, center = center,
                )
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxSize()
                    .shadow(10.dp, CircleShape)
                    .clip(CircleShape)
                    .background(scheme.surface)
                    .border(1.5.dp, scheme.primary.copy(alpha = 0.6f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(22.dp))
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
        SocialCard("🎮", stringResource(R.string.social_discord), stringResource(R.string.social_discord_sub)) { open(SocialLinks.DISCORD) }
        SocialCard("🎵", stringResource(R.string.social_tiktok), stringResource(R.string.social_tiktok_sub)) { open(SocialLinks.TIKTOK) }
        SocialCard("☕", stringResource(R.string.social_kofi), stringResource(R.string.social_kofi_sub)) { open(SocialLinks.KOFI) }
        Text(
            stringResource(R.string.social_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp),
        )
    }
}

@Composable
private fun SocialCard(emoji: String, title: String, subtitle: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FxCard(Modifier.fillMaxWidth(), onClick = onClick, corner = 16.dp) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .background(scheme.primary.copy(alpha = 0.14f))
                    .border(1.dp, scheme.primary.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text(emoji, style = MaterialTheme.typography.titleMedium) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
        }
    }
}
