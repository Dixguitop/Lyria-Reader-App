package com.lyria.reader

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lyria.reader.core.datastore.AppAppearance
import com.lyria.reader.ui.LyriaRoot
import com.lyria.reader.ui.theme.LyriaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as LyriaApp).container
        handleIntent(intent)
        setContent {
            val appearance by container.settingsStore.appearance
                .collectAsStateWithLifecycle(initialValue = AppAppearance())
            LyriaTheme(appearance = appearance) {
                LyriaRoot(container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** Tocar una notificación de descargas abre directamente el centro de descargas. */
    private fun handleIntent(intent: Intent?) {
        val route = intent?.getStringExtra(EXTRA_ROUTE) ?: return
        (application as LyriaApp).container.requestRoute(route)
        intent.removeExtra(EXTRA_ROUTE)
    }

    companion object { const val EXTRA_ROUTE = "com.lyria.reader.extra.ROUTE" }
}
