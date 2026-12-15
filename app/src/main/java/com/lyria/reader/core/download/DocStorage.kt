package com.lyria.reader.core.download

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import java.io.OutputStream

/**
 * Acceso a la carpeta de descargas elegida con el selector del sistema (Storage Access Framework).
 * Todo es bloqueante: llamar desde Dispatchers.IO. Nunca lanza para errores esperados (devuelve null/false).
 */
class DocStorage(private val context: Context) {
    private val resolver get() = context.contentResolver

    /** Carpeta "Lyria Downloads" dentro del árbol elegido (se crea si falta; si el usuario ya eligió una con ese nombre, se usa tal cual). */
    fun downloadsRoot(treeUri: String): DocumentFile? = runCatching {
        val tree = DocumentFile.fromTreeUri(context, Uri.parse(treeUri)) ?: return null
        if (!tree.exists() || !tree.isDirectory || !tree.canWrite()) return null
        if (tree.name.equals(ROOT_NAME, ignoreCase = true)) tree else ensureDir(tree, ROOT_NAME)
    }.getOrNull()

    fun ensureDir(parent: DocumentFile, name: String): DocumentFile? = runCatching {
        parent.findFile(name)?.takeIf { it.isDirectory } ?: parent.createDirectory(name)
    }.getOrNull()

    /** Crea un archivo nuevo; si ya existía uno con ese nombre, lo reemplaza (nunca deja "nombre (1).jpg"). */
    fun createFile(dir: DocumentFile, mime: String, name: String): DocumentFile? = runCatching {
        dir.findFile(name)?.delete()
        dir.createFile(mime, name)
    }.getOrNull()

    fun openOutput(uri: Uri): OutputStream? = runCatching { resolver.openOutputStream(uri, "wt") }.getOrNull()

    fun readText(uri: String): String? = runCatching {
        resolver.openInputStream(Uri.parse(uri))?.use { it.readBytes().toString(Charsets.UTF_8) }
    }.getOrNull()

    /** Escribe (reemplazando) un archivo de texto UTF-8 en [dir]. */
    fun writeText(dir: DocumentFile, name: String, text: String): Boolean = runCatching {
        val doc = createFile(dir, "application/json", name) ?: return false
        openOutput(doc.uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)); it.flush() } != null
    }.getOrDefault(false)

    fun exists(uri: String): Boolean = runCatching { DocumentFile.fromSingleUri(context, Uri.parse(uri))?.exists() == true }
        .getOrDefault(false)

    /** Elimina archivo o carpeta (recursivo en los proveedores habituales). */
    fun delete(uri: String): Boolean = runCatching { DocumentsContract.deleteDocument(resolver, Uri.parse(uri)) }
        .getOrDefault(false)

    /** Nombre → archivo de los hijos directos de una carpeta (una sola consulta). */
    fun listChildren(dirUri: String): Map<String, DocumentFile> = runCatching {
        val dir = DocumentFile.fromTreeUri(context, Uri.parse(dirUri)) ?: return emptyMap()
        dir.listFiles().mapNotNull { f -> f.name?.let { it to f } }.toMap()
    }.getOrDefault(emptyMap())

    fun isEmptyDir(dirUri: String): Boolean = runCatching {
        DocumentFile.fromTreeUri(context, Uri.parse(dirUri))?.listFiles()?.isEmpty() == true
    }.getOrDefault(false)

    fun dir(dirUri: String): DocumentFile? = runCatching { DocumentFile.fromTreeUri(context, Uri.parse(dirUri)) }.getOrNull()

    companion object { const val ROOT_NAME = "Lyria Downloads" }
}
