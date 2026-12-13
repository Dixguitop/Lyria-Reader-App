package com.lyria.reader.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.lyria.reader.core.AppContainer
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.detail.DetailScreen
import com.lyria.reader.ui.home.HomeScreen
import com.lyria.reader.ui.intro.IntroScreen
import com.lyria.reader.ui.library.LibraryScreen
import com.lyria.reader.ui.navigation.Routes
import com.lyria.reader.ui.navigation.TopLevel
import com.lyria.reader.ui.onboarding.OnboardingScreen
import com.lyria.reader.ui.profile.ProfileScreen
import com.lyria.reader.ui.reader.ReaderScreen
import com.lyria.reader.ui.screens.NotReadyScreen
import com.lyria.reader.ui.search.SearchScreen
import com.lyria.reader.ui.settings.SettingsScreen

@Composable
fun LyriaRoot(container: AppContainer) {
    CompositionLocalProvider(LocalContainer provides container) {
        val introDismissed by container.introDismissed.collectAsStateWithLifecycle()
        // null mientras se lee DataStore: evita parpadear el onboarding a quien ya lo completó.
        val onboardingDone by container.settingsStore.onboardingDone
            .collectAsStateWithLifecycle(initialValue = null)

        // Restaura la sesión (si hay token) una vez por proceso.
        LaunchedEffect(Unit) { container.authRepository.restore() }

        when {
            !introDismissed -> IntroScreen(container.introSession, onFinish = container::dismissIntro)
            onboardingDone == null -> Box(Modifier.fillMaxSize())
            onboardingDone == false -> OnboardingScreen(container.settingsStore, onFinished = {})
            else -> MainScaffold()
        }
    }
}

@Composable
private fun MainScaffold() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val showBar = TopLevel.entries.any { it.route == current }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    TopLevel.entries.forEach { item ->
                        NavigationBarItem(
                            selected = current == item.route,
                            onClick = {
                                nav.navigate(item.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = stringResource(item.label)) },
                            label = { Text(stringResource(item.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val openWork: (String) -> Unit = { id -> nav.navigate(Routes.work(id)) }
        val openChapter: (String, String) -> Unit = { m, c -> nav.navigate(Routes.reader(m, c)) }
        NavHost(nav, startDestination = TopLevel.Home.route, modifier = Modifier.padding(padding)) {
            composable(TopLevel.Home.route) { HomeScreen(openWork, openChapter) }
            composable(TopLevel.Search.route) { SearchScreen(openWork) }
            composable(TopLevel.Library.route) { LibraryScreen(openWork) }
            composable(TopLevel.Downloads.route) {
                NotReadyScreen(stringResource(TopLevel.Downloads.label), TopLevel.Downloads.phase)
            }
            composable(TopLevel.Profile.route) { ProfileScreen(onOpenSettings = { nav.navigate(Routes.SETTINGS) }) }
            composable(Routes.WORK, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                DetailScreen(workId = entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() }, onOpenChapter = openChapter)
            }
            composable(
                Routes.READER,
                arguments = listOf(
                    navArgument("mangaId") { type = NavType.StringType },
                    navArgument("chapterId") { type = NavType.StringType },
                ),
            ) { entry ->
                val mangaId = entry.arguments?.getString("mangaId").orEmpty()
                ReaderScreen(
                    mangaId = mangaId,
                    chapterId = entry.arguments?.getString("chapterId").orEmpty(),
                    onBack = { nav.popBackStack() },
                    // Cambiar de capítulo sustituye al actual en la pila (Atrás vuelve a la ficha, no al capítulo anterior).
                    onOpenChapter = { ch ->
                        nav.navigate(Routes.reader(mangaId, ch.id)) { popUpTo(Routes.READER) { inclusive = true } }
                    },
                )
            }
            composable(Routes.SETTINGS) { SettingsScreen(onBack = { nav.popBackStack() }) }
        }
    }
}
