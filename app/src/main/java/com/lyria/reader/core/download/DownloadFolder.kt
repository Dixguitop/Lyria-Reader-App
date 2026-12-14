package com.lyria.reader.core.download

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.lyria.reader.core.datastore.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Estado y selección de la carpeta de descargas (permisos persistentes del SAF). */
class DownloadFolder(private val context: Context, private val settings: SettingsStore) {

    /** Comprueba que haya carpeta, que el permiso persistente siga vigente y que se pueda escribir. */
    suspend fun status(): FolderStatus = withContext(Dispatchers.IO) {
        val stored = settings.downloadTreeUri.first() ?: return@withContext FolderStatus.Problem(FolderProblem.NoFolder)
        val uri = Uri.parse(stored)
        val granted = context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission && it.isWritePermission
        }
        if (!granted) return@withContext FolderStatus.Problem(FolderProblem.PermissionLost)
        val doc = runCatching { DocumentFile.fromTreeUri(context, uri) }.getOrNull()
        when {
            doc == null || !doc.exists() || !doc.isDirectory -> FolderStatus.Problem(FolderProblem.Unavailable)
            !doc.canWrite() -> FolderStatus.Problem(FolderProblem.PermissionLost)
            else -> FolderStatus.Ready(stored, doc.name.orEmpty())
        }
    }

    /**
     * Conserva el permiso y comprueba que se pueda escribir. Devuelve true y guarda la carpeta si todo va bien.
     * No libera permisos de carpetas anteriores: las descargas que contienen siguen siendo legibles.
     */
    suspend fun select(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val ok = try {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
            DocumentFile.fromTreeUri(context, uri)?.canWrite() == true
        } catch (e: SecurityException) {
            false
        }
        if (ok) settings.setDownloadTreeUri(uri.toString())
        ok
    }

    fun displayName(treeUri: String): String? =
        runCatching { DocumentFile.fromTreeUri(context, Uri.parse(treeUri))?.name }.getOrNull()
}
