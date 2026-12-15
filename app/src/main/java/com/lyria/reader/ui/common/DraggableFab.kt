package com.lyria.reader.ui.common

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class SavedPos(val x: Float?, val y: Float?)

private fun pickFraction(drag: Float, saved: Float?, default: Float): Float {
    val v = if (!drag.isNaN()) drag else saved ?: default
    return if (v.isNaN()) default else v.coerceIn(0f, 1f)
}

/**
 * Botón flotante arrastrable, compartido por el de Lyria AI y el de comunidad.
 *
 * Por qué existe (bug original): los dos botones guardaban su posición con `mutableFloatStateOf(NaN)` SIN `remember`.
 * Cada recomposición creaba un estado nuevo en NaN y, como el `LaunchedEffect` no se relanzaba, el botón no se dibujaba nunca.
 * Aquí todo el estado va en `remember`, la posición se guarda como fracción del área útil y se calcula en cada
 * composición (así nunca queda en NaN y sobrevive a giros de pantalla o cambios de barras).
 *
 * @param topReserved / bottomReserved alto EXTRA a respetar además de las barras del sistema (TopAppBar 64 dp, NavigationBar 80 dp).
 */
@Composable
fun DraggableFab(
    size: Dp,
    savedX: Flow<Float?>,
    savedY: Flow<Float?>,
    defaultFx: Float,
    defaultFy: Float,
    topReserved: Dp,
    bottomReserved: Dp,
    label: String,
    onSave: suspend (Float, Float) -> Unit,
    onTap: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    // null = DataStore aún no respondió: no se pinta para evitar el salto de la posición por defecto a la guardada.
    val saved by produceState<SavedPos?>(null, savedX, savedY) {
        combine(savedX, savedY) { x, y -> SavedPos(x, y) }.collect { value = it }
    }
    var dragFx by remember { mutableFloatStateOf(Float.NaN) }
    var dragFy by remember { mutableFloatStateOf(Float.NaN) }
    var dragging by remember { mutableStateOf(false) }
    // Cuando llega un valor guardado nuevo (fin de arrastre o "Restablecer posición") manda el guardado.
    LaunchedEffect(saved) { if (!dragging) { dragFx = Float.NaN; dragFy = Float.NaN } }

    val s = saved
    if (s != null) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val density = LocalDensity.current
            val bars = WindowInsets.systemBars
            val sizePx = with(density) { size.toPx() }
            val margin = with(density) { 12.dp.toPx() }
            val minX = margin
            val maxX = maxOf(minX, with(density) { maxWidth.toPx() } - sizePx - margin)
            val minY = bars.getTop(density) + with(density) { topReserved.toPx() } + margin
            val maxY = maxOf(minY, with(density) { maxHeight.toPx() } - bars.getBottom(density) - with(density) { bottomReserved.toPx() } - sizePx - margin)
            val rangeX = maxX - minX
            val rangeY = maxY - minY

            val fx = pickFraction(dragFx, s.x, defaultFx)
            val fy = pickFraction(dragFy, s.y, defaultFy)
            val currentFx by rememberUpdatedState(fx)
            val currentFy by rememberUpdatedState(fy)
            val tap by rememberUpdatedState(onTap)

            Box(
                Modifier
                    .offset { IntOffset((minX + fx * rangeX).roundToInt(), (minY + fy * rangeY).roundToInt()) }
                    .size(size)
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = label
                        onClick { tap(); true }
                    }
                    .pointerInput(rangeX, rangeY) {
                        // Un solo detector para toque y arrastre: el toque solo cuenta si no pasó el umbral de movimiento.
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var moved = false
                            var travel = Offset.Zero
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUpIgnoreConsumed()) {
                                    if (!moved) tap()
                                    break
                                }
                                if (!change.pressed) break
                                val delta = change.positionChange()
                                travel += delta
                                if (!moved && travel.getDistance() > viewConfiguration.touchSlop) {
                                    moved = true
                                    dragging = true
                                    dragFx = currentFx
                                    dragFy = currentFy
                                }
                                if (moved) {
                                    change.consume()
                                    if (rangeX > 0f) dragFx = (dragFx + delta.x / rangeX).coerceIn(0f, 1f)
                                    if (rangeY > 0f) dragFy = (dragFy + delta.y / rangeY).coerceIn(0f, 1f)
                                }
                            }
                            if (moved) {
                                dragging = false
                                val fxEnd = dragFx
                                val fyEnd = dragFy
                                scope.launch { onSave(fxEnd, fyEnd) }
                            }
                        }
                    },
                content = content,
            )
        }
    }
}

/** Flor de sakura (5 pétalos) para decorar el botón de Lyria, igual que `Sakura` de LyriaFab.jsx. */
fun DrawScope.drawSakura(center: Offset, radius: Float, color: Color, rotation: Float = 0f) {
    rotate(rotation, center) {
        for (i in 0 until 5) {
            rotate(72f * i, center) {
                drawOval(
                    color = color,
                    topLeft = Offset(center.x - radius * 0.30f, center.y - radius),
                    size = Size(radius * 0.60f, radius * 0.95f),
                )
            }
        }
        drawCircle(Color(0xFF1A0006), radius * 0.16f, center)
    }
}
