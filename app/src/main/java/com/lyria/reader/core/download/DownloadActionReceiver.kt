package com.lyria.reader.core.download

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.lyria.reader.LyriaApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Botones de la notificación (pausar, cancelar y reanudar). No exportado: solo lo dispara la propia app. */
class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val container = (context.applicationContext as LyriaApp).container
        val repo = container.downloadRepository
        val pending = goAsync()
        container.appScope.launch(Dispatchers.IO) {
            try {
                when (intent.action) {
                    DownloadNotifier.ACTION_PAUSE_ALL -> repo.pauseAll()
                    DownloadNotifier.ACTION_CANCEL_ALL -> repo.cancelAll()
                    DownloadNotifier.ACTION_RESUME_ALL -> repo.resumeAll()
                }
            } finally {
                pending.finish()
            }
        }
    }
}
