package com.lyria.reader.ui.intro

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import com.lyria.reader.core.datastore.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlin.random.Random

/**
 * La imagen de intro se decide UNA vez por proceso (= sesión de la app) y se conserva en [imageRes].
 * No depende de recomposiciones, rotaciones ni navegación: el Deferred se crea al construir el AppContainer.
 * Si la elegida no se puede decodificar, se prueba la siguiente del mismo conjunto.
 */
class IntroSession(
    private val context: Context,
    private val settings: SettingsStore,
    scope: CoroutineScope,
) {
    /** null = no hay ninguna imagen utilizable (la intro se muestra solo con texto). */
    val imageRes: Deferred<Int?> = scope.async {
        val all = IntroImages.all
        val last = runCatching { settings.lastIntroIndex.first() }.getOrNull()
        val start = IntroPicker.pickIndex(all.size, last, Random.Default) ?: return@async null
        val chosen = IntroPicker.firstValid(all.size, start) { isDecodable(all[it]) }
        if (chosen == null) {
            Log.w(TAG, "Ninguna imagen de intro es decodificable")
            return@async null
        }
        if (chosen != start) Log.w(TAG, "Imagen de intro $start no decodificable; se usa $chosen")
        runCatching { settings.setLastIntroIndex(chosen) }
        all[chosen]
    }

    private fun isDecodable(resId: Int): Boolean = try {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, opts)
        opts.outWidth > 0 && opts.outHeight > 0
    } catch (e: Exception) {
        false
    }

    private companion object { const val TAG = "IntroSession" }
}
