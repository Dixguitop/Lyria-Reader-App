package com.lyria.reader.ui.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Efectos compartidos. Todo sale de MaterialTheme.colorScheme, así que cambia al cambiar el tema
 * (nada va con colores fijos).
 */

/** Entrada suave (fundido + subida) con retardo opcional; sirve para escalonar bloques de una pantalla. */
fun Modifier.appear(delayMs: Int = 0): Modifier = composed {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(delayMs.toLong()); shown = true }
    val a by animateFloatAsState(if (shown) 1f else 0f, tween(450), label = "appear")
    graphicsLayer { alpha = a; translationY = (1f - a) * 36f }
}

/** Tarjeta con degradado del tema, borde luminoso y animación al pulsar. */
@Composable
fun FxCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    corner: Dp = 20.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(corner)
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.975f else 1f, tween(120), label = "press")
    val base = MaterialTheme.colorScheme.surfaceVariant
    Column(
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.16f), base.copy(alpha = 0.55f), base.copy(alpha = 0.35f))))
            .border(1.dp, Brush.linearGradient(listOf(accent.copy(alpha = 0.55f), accent.copy(alpha = 0.08f))), shape)
            .then(if (onClick != null) Modifier.clickable(interactionSource = press, indication = null, onClick = onClick) else Modifier),
        content = content,
    )
}

/** Icono dentro de un círculo con degradado del color de acento. */
@Composable
fun GlowIcon(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 44.dp, accent: Color = MaterialTheme.colorScheme.primary) {
    Box(
        modifier.size(size).clip(CircleShape)
            .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.40f), accent.copy(alpha = 0.10f))))
            .border(BorderStroke(1.dp, accent.copy(alpha = 0.45f)), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(size * 0.5f)) }
}

/** Título de sección con una barrita de acento. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(width = 4.dp, height = 16.dp).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.primary))
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
    }
}
