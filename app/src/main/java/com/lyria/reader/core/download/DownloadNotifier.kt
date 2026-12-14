package com.lyria.reader.core.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.lyria.reader.MainActivity
import com.lyria.reader.R

/** Lo que muestra la notificación de progreso. Se construye en el motor; aquí solo se dibuja. */
data class NotifSnapshot(
    val title: String,
    val text: String,
    /** null = indeterminado. */
    val percent: Int?,
    val lines: List<String> = emptyList(),
)

class DownloadNotifier(private val context: Context) {
    private val manager get() = NotificationManagerCompat.from(context)

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_PROGRESS, context.getString(R.string.dl_channel_progress), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_RESULT, context.getString(R.string.dl_channel_result), NotificationManager.IMPORTANCE_DEFAULT),
        )
    }

    private fun openApp(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_ROUTE, "downloads")
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun action(action: String, label: Int, code: Int): NotificationCompat.Action {
        val intent = Intent(context, DownloadActionReceiver::class.java).setAction(action).setPackage(context.packageName)
        val pi = PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Action.Builder(0, context.getString(label), pi).build()
    }

    /** Notificación del servicio en primer plano (no descartable mientras haya descargas). */
    fun progressNotification(s: NotifSnapshot): Notification {
        val b = NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(s.title)
            .setContentText(s.text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(openApp())
            .addAction(action(ACTION_PAUSE_ALL, R.string.dl_action_pause_all, 1))
            .addAction(action(ACTION_CANCEL_ALL, R.string.dl_action_cancel_all, 2))
        if (s.percent != null) b.setProgress(100, s.percent.coerceIn(0, 100), false) else b.setProgress(0, 0, true)
        if (s.lines.size > 1) {
            val style = NotificationCompat.InboxStyle().setBigContentTitle(s.title)
            s.lines.take(5).forEach { style.addLine(it) }
            b.setStyle(style)
        }
        return b.build()
    }

    fun update(s: NotifSnapshot) {
        if (!manager.areNotificationsEnabled()) return
        runCatching { notify(ID_PROGRESS, progressNotification(s)) }
    }

    /** Al terminar la cola con descargas en pausa: ofrece reanudar. */
    fun showPaused(count: Int) {
        manager.cancel(ID_RESULT)
        val n = NotificationCompat.Builder(context, CHANNEL_RESULT)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.dl_notif_paused_title))
            .setContentText(context.getString(R.string.dl_notif_paused_text, count))
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .addAction(action(ACTION_RESUME_ALL, R.string.dl_action_resume_all, 3))
            .build()
        runCatching { notify(ID_RESULT, n) }
    }

    fun showFinished(completed: Int, failed: Int) {
        val text = if (failed == 0) context.resources.getQuantityString(R.plurals.dl_notif_done_text, completed, completed)
        else context.getString(R.string.dl_notif_done_with_errors, completed, failed)
        val n = NotificationCompat.Builder(context, CHANNEL_RESULT)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(context.getString(R.string.dl_notif_done_title))
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
        runCatching { notify(ID_RESULT, n) }
    }

    fun clearResults() { manager.cancel(ID_RESULT) }

    @android.annotation.SuppressLint("MissingPermission")
    private fun notify(id: Int, n: Notification) {
        if (manager.areNotificationsEnabled()) manager.notify(id, n)
    }

    companion object {
        const val CHANNEL_PROGRESS = "downloads_progress"
        const val CHANNEL_RESULT = "downloads_result"
        const val ID_PROGRESS = 4101
        const val ID_RESULT = 4102
        const val ACTION_PAUSE_ALL = "com.lyria.reader.action.DOWNLOADS_PAUSE_ALL"
        const val ACTION_CANCEL_ALL = "com.lyria.reader.action.DOWNLOADS_CANCEL_ALL"
        const val ACTION_RESUME_ALL = "com.lyria.reader.action.DOWNLOADS_RESUME_ALL"
    }
}
