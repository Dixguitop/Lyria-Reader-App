package com.lyria.reader.ui.intro

import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lyria.reader.R
import com.lyria.reader.ui.theme.LyriaBlack
import com.lyria.reader.ui.theme.LyriaRed
import com.lyria.reader.ui.theme.LyriaRedDark
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class IntroUi(val loaded: Boolean, val res: Int?)

private const val AUTO_ADVANCE_MS = 600L

@Composable
fun IntroScreen(session: IntroSession, preload: suspend () -> Unit, onFinish: () -> Unit) {
    val ui by produceState(IntroUi(loaded = false, res = null), session) {
        value = IntroUi(loaded = true, res = session.imageRes.await())
    }

    val imageAlpha = remember { Animatable(0f) }
    val imageScale = remember { Animatable(0.88f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffset = remember { Animatable(24f) }
    val hintAlpha = remember { Animatable(0f) }

    LaunchedEffect(ui.loaded) {
        if (!ui.loaded) return@LaunchedEffect
        // Carga real en paralelo con la animación; máximo 6 s de espera.
        val loading = launch { withTimeoutOrNull(6_000) { preload() } }
        launch {
            imageAlpha.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        }
        launch {
            imageScale.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        }
        delay(350)
        launch {
            titleAlpha.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffset.animateTo(0f, tween(500, easing = FastOutSlowInEasing))
        }
        delay(250)
        launch {
            hintAlpha.animateTo(1f, tween(400))
        }
        delay(AUTO_ADVANCE_MS)
        loading.join()
        onFinish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(LyriaBlack, LyriaRedDark.copy(alpha = 0.35f), LyriaBlack),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            val res = ui.res
            if (res != null) {
                Image(
                    painter = painterResource(res),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .alpha(imageAlpha.value)
                        .scale(imageScale.value),
                )
            } else {
                Box(Modifier.weight(1f))
            }
            Text(
                stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Black),
                color = LyriaRed,
                modifier = Modifier
                    .alpha(titleAlpha.value)
                    .padding(top = titleOffset.value.dp),
            )
            Text(
                "Preparando tu biblioteca…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.alpha(hintAlpha.value),
            )
        }
    }
}
