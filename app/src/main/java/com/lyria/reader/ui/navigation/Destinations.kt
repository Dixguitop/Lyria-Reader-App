package com.lyria.reader.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.vector.ImageVector
import com.lyria.reader.R

/**
 * Destinos de la barra inferior.
 * Descargas NO va aquí (regla de paridad con la web): se accede desde el menú lateral.
 * Web usa: home, search, calendar, library, profile.
 */
enum class TopLevel(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
) {
    Home("home", R.string.nav_home, Icons.Filled.Home),
    Search("search", R.string.nav_search, Icons.Filled.Search),
    Library("library", R.string.nav_library, Icons.Filled.Favorite),
    Profile("profile", R.string.nav_profile, Icons.Filled.Person),
}

object Routes {
    const val WORK = "work/{id}"
    const val READER = "reader/{mangaId}/{chapterId}"
    const val SETTINGS = "settings"
    const val DOWNLOADS = "downloads"
    const val DOWNLOADS_WORK = "downloads/{id}"
    const val PERSONALIZATION = "personalization"
    const val LYRIA_AI = "lyria_ai"
    const val LYRIA_CHAT = "lyria_chat"
    const val INFO = "info"

    fun downloadsWork(id: String) = "downloads/" + android.net.Uri.encode(id)
    fun work(id: String) = "work/" + android.net.Uri.encode(id)
    fun reader(mangaId: String, chapterId: String) =
        "reader/" + android.net.Uri.encode(mangaId) + "/" + android.net.Uri.encode(chapterId)
}
