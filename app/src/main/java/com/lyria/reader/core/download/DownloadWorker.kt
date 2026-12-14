package com.lyria.reader.core.download

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.lyria.reader.LyriaApp
import com.lyria.reader.R
import com.lyria.reader.core.datastore.SettingsStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Anfitrión de la cola de descargas: mantiene el proceso vivo con un servicio en primer plano (tipo dataSync) mientras el
 * motor trabaja. La cola real vive en Room; si el Worker se detiene (batería, red, reinicio, límite de tiempo de Android),
 * WorkManager lo vuelve a lanzar y las descargas continúan desde la última página completada.
 */
class DownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val container = (applicationContext as LyriaApp).container
        container.downloadNotifier.ensureChannels()
        val n = container.downloadNotifier.progressNotification(
            NotifSnapshot(applicationContext.getString(R.string.dl_notif_starting), "", null),
        )
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(DownloadNotifier.ID_PROGRESS, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(DownloadNotifier.ID_PROGRESS, n)
        }
    }

    override suspend fun doWork(): Result {
        val container = (applicationContext as LyriaApp).container
        container.downloadNotifier.ensureChannels()
        // Desde segundo plano Android 12+ puede negarlo; el trabajo sigue como Worker normal (con límite de tiempo).
        try { setForeground(getForegroundInfo()) } catch (_: IllegalStateException) { }
        val dao = container.database.downloadDao()
        do {
            container.downloadEngine.run()
            if (dao.queuedCount() > 0) delay(1_000)
        } while (dao.queuedCount() > 0)
        return Result.success()
    }
}

class DownloadScheduler(private val context: Context, private val settings: SettingsStore) {
    /**
     * Asegura que haya un Worker activo o pendiente. [replace] solo se usa si cambia la restricción de red
     * ("solo Wi-Fi"): reinicia el Worker; las descargas en curso continúan desde la última página completada.
     */
    suspend fun ensureRunning(replace: Boolean = false) {
        val wifiOnly = settings.downloadWifiOnly.first()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setConstraints(constraints)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST_IF_QUOTA_EXCEEDED)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(UNIQUE_NAME, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }

    companion object { const val UNIQUE_NAME = "lyria_downloads" }
}
