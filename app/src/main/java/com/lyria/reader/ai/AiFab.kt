package com.lyria.reader.ai

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lyria.reader.R
import com.lyria.reader.core.datastore.SettingsStore
import com.lyria.reader.ui.common.DraggableFab
import com.lyria.reader.ui.common.drawSakura

/**
 * Botón flotante de Lyria AI (mismo look que LyriaFab.jsx de la web): avatar con anillo y halo del color del tema,
 * pétalos de sakura y punto de estado. Se arrastra, recuerda su posición y un toque abre el chat.
 * [topInset]/[bottomInset] son el alto extra de la barra superior/inferior de la app (las barras del sistema se suman solas).
 */
@Composable
fun AiFab(
    settings: SettingsStore, sizeKey: String, animated: Boolean,
    topInset: Dp, bottomInset: Dp, onClick: () -> Unit,
) {
    val sizeDp = when (sizeKey) { "sm" -> 52.dp; "lg" -> 76.dp; else -> 62.dp }
    val scheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "lyria-fab")
    val glow by transition.animateFloat(
        initialValue = 0.75f, targetValue = if (animated) 1f else 0.75f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "halo",
    )
    val spin by transition.animateFloat(
        initialValue = 0f, targetValue = if (animated) 360f else 0f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing)), label = "petalos",
    )

    DraggableFab(
        size = sizeDp,
        savedX = settings.aiFabX,
        savedY = settings.aiFabY,
        defaultFx = 1f,
        defaultFy = 0.78f, // por encima del botón de comunidad y de la barra inferior
        topReserved = topInset,
        bottomReserved = bottomInset,
        label = "Abrir Lyria AI",
        onSave = { x, y -> settings.setAiFab(x, y) },
        onTap = onClick,
    ) {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val d = this.size.minDimension
                val halo = d * 0.95f
                drawCircle(
                    Brush.radialGradient(listOf(scheme.primary.copy(alpha = 0.42f * glow), Color.Transparent), center = center, radius = halo),
                    radius = halo, center = center,
                )
                drawSakura(Offset(d * 0.98f, d * 0.06f), d * 0.17f, scheme.primary.copy(alpha = 0.95f), spin)
                drawSakura(Offset(d * 0.02f, d * 0.94f), d * 0.13f, scheme.primary.copy(alpha = 0.85f), -spin)
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.fillMaxSize()
                    .shadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(scheme.surface)
                    .border(2.5.dp, Brush.sweepGradient(listOf(scheme.primary, scheme.primary.copy(alpha = 0.35f), scheme.primary)), CircleShape)
                    .padding(3.dp)
                    .clip(CircleShape),
            ) {
                Image(
                    painterResource(R.drawable.ly_avatar), contentDescription = null,
                    contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
            }
            // Punto de estado (como `ly-fab__dot` en la web).
            Box(
                Modifier.align(Alignment.BottomEnd).size(sizeDp * 0.24f)
                    .clip(CircleShape).background(scheme.primary).border(2.dp, scheme.surface, CircleShape),
            )
        }
    }
}
