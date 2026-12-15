package com.lyria.reader.ai

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.lyria.reader.core.datastore.SettingsStore
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Botón flotante de Lyria AI: se arrastra, recuerda su posición (fracción del área, así respeta cualquier pantalla),
 * respeta el tamaño elegido en ajustes y no sale de los márgenes. Un toque abre el chat.
 * [bottomInset]/[topInset] dejan libres la barra inferior y la superior de la app.
 */
@Composable
fun AiFab(
    settings: SettingsStore, sizeKey: String, animated: Boolean,
    topInset: androidx.compose.ui.unit.Dp, bottomInset: androidx.compose.ui.unit.Dp, onClick: () -> Unit,
) {
    val sizeDp = when (sizeKey) { "sm" -> 46.dp; "lg" -> 68.dp; else -> 56.dp }
    val scope = rememberCoroutineScope()
    val savedX by settings.aiFabX.collectAsState(initial = null)
    val savedY by settings.aiFabY.collectAsState(initial = null)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val sizePx = with(density) { sizeDp.toPx() }
        val margin = with(density) { 12.dp.toPx() }
        val minX = margin; val maxX = (with(density) { maxWidth.toPx() } - sizePx - margin).coerceAtLeast(minX)
        val minY = with(density) { topInset.toPx() } + margin
        val maxY = (with(density) { (maxHeight - bottomInset).toPx() } - sizePx - margin).coerceAtLeast(minY)
        // Posición por defecto: abajo a la derecha.
        var x by mutableFloatStateOf(Float.NaN)
        var y by mutableFloatStateOf(Float.NaN)
        LaunchedEffect(savedX, savedY, maxX, maxY) {
            x = (savedX?.let { minX + it * (maxX - minX) } ?: maxX).coerceIn(minX, maxX)
            y = (savedY?.let { minY + it * (maxY - minY) } ?: maxY).coerceIn(minY, maxY)
        }
        if (!x.isNaN() && !y.isNaN()) {
            val pulse by rememberInfiniteTransition(label = "pulso").animateFloat(
                1f, if (animated) 1.07f else 1f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "escala",
            )
            val scheme = MaterialTheme.colorScheme
            Box(
                Modifier
                    .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                    .size(sizeDp).scale(pulse)
                    .shadow(12.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)))
                    .border(2.5.dp, scheme.primary, CircleShape)
                    .pointerInput(maxX, maxY) {
                        detectDragGestures(
                            onDragEnd = {
                                val fx = if (maxX > minX) (x - minX) / (maxX - minX) else 1f
                                val fy = if (maxY > minY) (y - minY) / (maxY - minY) else 1f
                                scope.launch { settings.setAiFab(fx, fy) }
                            },
                        ) { change, drag ->
                            change.consume()
                            x = (x + drag.x).coerceIn(minX, maxX)
                            y = (y + drag.y).coerceIn(minY, maxY)
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(com.lyria.reader.R.drawable.ly_avatar), contentDescription = "Abrir Lyria AI",
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
