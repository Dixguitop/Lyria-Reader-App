package com.lyria.reader.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.vector.ImageVector
import com.lyria.reader.R

enum class TopLevel(
    val route: String,
    @StringRes val label: Int,
    val icon: ImageVector,
    /** Fase del plan en la que se implementa de verdad. */
    val phase: String,
) {
    Home("home", R.string.nav_home, Icons.Filled.Home, "3"),
    Search("search", R.string.nav_search, Icons.Filled.Search, "3"),
    Library("library", R.string.nav_library, Icons.Filled.Favorite, "3"),
    Downloads("downloads", R.string.nav_downloads, Icons.Filled.KeyboardArrowDown, "5"),
    Profile("profile", R.string.nav_profile, Icons.Filled.Person, "3"),
}

object Routes {
    const val WORK = "work/{id}"
    const val READER = "reader/{mangaId}/{chapterId}"
    const val SETTINGS = "settings"
    fun work(id: String) = "work/" + android.net.Uri.encode(id)
    fun reader(mangaId: String, chapterId: String) = "reader/" + android.net.Uri.encode(mangaId) + "/" + android.net.Uri.encode(chapterId)
}
