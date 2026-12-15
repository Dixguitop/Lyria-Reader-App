package com.lyria.reader.ai

import com.lyria.reader.core.AppContainer
import com.lyria.reader.core.common.ApiResult

/** Navegación de la app que Lyria AI puede pedir. El servidor ya validó permisos y existencia; aquí solo se ejecuta. */
interface AiNav {
    fun openWork(id: String)
    fun openChapter(mangaId: String, chapterId: String)
    /** home | search | library | profile | settings | back. Devuelve false si la sección no existe en Android. */
    fun section(section: String): Boolean
}

val AI_SECTION_LABEL = mapOf(
    "home" to "Inicio", "catalog" to "Catálogo", "search" to "Búsqueda", "library" to "Biblioteca", "favorites" to "Favoritos",
    "history" to "Historial", "calendar" to "Calendario", "profile" to "Perfil", "settings" to "Ajustes de Lyria AI", "back" to "Volver",
)

fun describeAction(a: AiAction): String = when (a.type) {
    "navigate" -> "Ir a ${AI_SECTION_LABEL[a.section] ?: a.section}" + (a.query?.let { " («$it»)" } ?: "")
    "open_work" -> "Abrir «${a.title}»"
    "open_chapter" -> "Abrir el capítulo ${a.chapter} de «${a.title}»"
    "set_favorite" -> (if (a.favorite == true) "Añadir a favoritos" else "Quitar de favoritos") + ": «${a.title}»"
    "set_reading_status" -> if (a.status == "none") "Quitar «${a.title}» de tus listas" else "Marcar «${a.title}» como «${a.status}»"
    else -> "Acción"
}

class AiActionExecutor(private val container: AppContainer, private val nav: AiNav) {
    /** Devuelve null si salió bien, o el mensaje que se mostrará al usuario. */
    suspend fun run(a: AiAction): String? {
        when (a.type) {
            "navigate" -> {
                val s = a.section.orEmpty()
                if (s == "search" || s == "catalog") container.pendingSearchQuery.value = a.query
                val target = when (s) { "catalog" -> "search"; "favorites", "history" -> "library"; else -> s }
                return if (nav.section(target)) null else "«${AI_SECTION_LABEL[s] ?: s}» no existe en la app de Android."
            }
            "open_work" -> { nav.openWork(a.workId ?: return "Falta la obra."); return null }
            "open_chapter" -> {
                val id = a.workId ?: return "Falta la obra."
                val work = (container.catalogRepository.work(id) as? ApiResult.Success)?.data ?: return "No se pudo cargar la obra."
                val wanted = a.chapter.orEmpty()
                val ch = work.chapters.firstOrNull { it.number == wanted }
                    ?: work.chapters.firstOrNull { wanted.toDoubleOrNull() != null && it.number.toDoubleOrNull() == wanted.toDoubleOrNull() }
                    ?: return "El capítulo $wanted no está disponible."
                nav.openChapter(id, ch.id); return null
            }
            "set_favorite", "set_reading_status" -> {
                val id = a.workId ?: return "Falta la obra."
                val work = (container.catalogRepository.work(id) as? ApiResult.Success)?.data ?: return "No se pudo cargar la obra."
                val r = if (a.type == "set_favorite") container.libraryRepository.setFavorite(work, a.favorite == true)
                else container.libraryRepository.setStatus(work, a.status?.takeIf { it != "none" })
                return if (r is ApiResult.Success) null else "No se pudo actualizar tu biblioteca."
            }
        }
        return "Acción no soportada."
    }
}
