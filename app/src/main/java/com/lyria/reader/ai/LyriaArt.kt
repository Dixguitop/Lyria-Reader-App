package com.lyria.reader.ai

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.RepeatMode
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lyria.reader.R

/** Estados visuales de Lyria (mismos nombres que `registry.js` / `stateMachine.js` de la web). */
enum class LyriaMood(@DrawableRes val art: Int, val special: Boolean = false) {
    Idle(R.drawable.ly_avatar), Greeting(R.drawable.ly_greeting), Thinking(R.drawable.ly_thinking),
    Listening(R.drawable.ly_listening), Working(R.drawable.ly_working), Celebrating(R.drawable.ly_celebrating),
    Success(R.drawable.ly_success), Confused(R.drawable.ly_confused), Apologizing(R.drawable.ly_apologizing),
    Sleeping(R.drawable.ly_sleeping, true), Worried(R.drawable.ly_worried, true),
    Reading(R.drawable.ly_reading, true), Explaining(R.drawable.ly_explaining, true);

    companion object {
        /** Nombre que envía el servidor en eventos `state` → estado. null si no hay ilustración (no se inventa). */
        fun from(name: String?): LyriaMood? = entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
    }
}

/** Ilustración de Lyria en un estado; cambia con fundido. `round` recorta en círculo (avatar). */
@Composable
fun LyriaPortrait(mood: LyriaMood, modifier: Modifier = Modifier, round: Boolean = false, floating: Boolean = false, size: Dp? = null) {
    val base = if (size != null) modifier.size(size) else modifier
    val float by rememberInfiniteTransition(label = "flotar").animateFloat(
        1f, if (floating) 1.035f else 1f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "escala",
    )
    Crossfade(mood, modifier = base.scale(float), label = "estado") { m ->
        val shape = if (round) Modifier.clip(CircleShape).border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier
        Image(
            painterResource(m.art), contentDescription = null, contentScale = if (round) ContentScale.Crop else ContentScale.Fit,
            modifier = shape.then(if (m.special) Modifier else Modifier.aspectRatio(1f)),
        )
    }
}
