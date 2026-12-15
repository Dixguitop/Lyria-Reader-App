package com.lyria.reader.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import com.lyria.reader.ui.home.preloadHome
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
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
import com.lyria.reader.data.SessionState
import com.lyria.reader.ui.common.LocalContainer
import com.lyria.reader.ui.detail.DetailScreen
import com.lyria.reader.ui.home.HomeScreen
import com.lyria.reader.ui.info.InfoScreen
import com.lyria.reader.ui.intro.IntroScreen
import com.lyria.reader.ui.library.LibraryScreen
import com.lyria.reader.ui.navigation.Routes
import com.lyria.reader.ui.navigation.SideDrawer
import com.lyria.reader.ui.navigation.TopLevel
import com.lyria.reader.ui.onboarding.OnboardingScreen
import com.lyria.reader.ui.profile.ProfileScreen
import com.lyria.reader.ui.reader.ReaderScreen
import com.lyria.reader.ui.screens.NotReadyScreen
import com.lyria.reader.ui.search.SearchScreen
import com.lyria.reader.ui.settings.SettingsScreen
import com.lyria.reader.ui.settings.PersonalizationScreen
import com.lyria.reader.ui.common.SocialFab
import com.lyria.reader.ui.common.SocialSheet
import com.lyria.reader.R

@Composable
fun LyriaRoot(container: AppContainer) {
    CompositionLocalProvider(LocalContainer provides container) {
        val introDismissed by container.introDismissed.collectAsStateWithLifecycle()
        val onboardingDone by container.settingsStore.onboardingDone
            .collectAsStateWithLifecycle(initialValue = null)

        LaunchedEffect(Unit) { container.authRepository.restore() }

        when {
            !introDismissed -> IntroScreen(container.introSession, preload = { preloadHome(container.catalogRepository) }, onFinish = container::dismissIntro)
            onboardingDone == null -> Box(Modifier.fillMaxSize())
            onboardingDone == false -> OnboardingScreen(container.settingsStore, onFinished = {})
            else -> MainScaffold()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScaffold() {
    val container = LocalContainer.current
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val showBar = TopLevel.entries.any { it.route == current }
    var drawerOpen by remember { mutableStateOf(false) }

    val session by container.authRepository.state.collectAsStateWithLifecycle()
    val user = (session as? SessionState.LoggedIn)?.user

    val pendingRoute by container.pendingRoute.collectAsStateWithLifecycle()
    LaunchedEffect(pendingRoute) {
        pendingRoute?.let { route ->
            container.requestRoute(null)
            if (route == Routes.DOWNLOADS) nav.navigate(route) { launchSingleTop = true }
        }
    }

    CompositionLocalProvider(
        com.lyria.reader.ui.common.LocalOpenDownloads provides { nav.navigate(Routes.DOWNLOADS) { launchSingleTop = true } },
    ) {
    Box(Modifier.fillMaxSize()) {
        // zIndex bajo: la capa de FABs (20) y el drawer (30) deben pintar encima.
        Box(Modifier.fillMaxSize().zIndex(0f)) {
        Scaffold(
            topBar = {
                if (showBar) {
                    TopAppBar(
                        title = {
                            Text(
                                "Lyria",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = { drawerOpen = true }) {
                                Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.menu))
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                }
            },
            bottomBar = {
                if (showBar) {
                    val scheme = MaterialTheme.colorScheme
                    NavigationBar(
                        // surface del preset (no el default Material de surfaceContainer sin mapear)
                        containerColor = scheme.surface,
                        contentColor = scheme.onSurface,
                        tonalElevation = 0.dp,
                    ) {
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
                                colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                    selectedIconColor = scheme.primary,
                                    selectedTextColor = scheme.primary,
                                    indicatorColor = scheme.primary.copy(alpha = 0.22f),
                                    unselectedIconColor = scheme.onSurfaceVariant,
                                    unselectedTextColor = scheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            val openWork: (String) -> Unit = { id -> nav.navigate(Routes.work(id)) }
            val openChapter: (String, String) -> Unit = { m, c -> nav.navigate(Routes.reader(m, c)) }
            // Lyria AI: navegación que el asistente puede pedir (ya validada por el servidor).
            val aiNav = remember(nav) {
                object : com.lyria.reader.ai.AiNav {
                    override fun openWork(id: String) { nav.navigate(Routes.work(id)) }
                    override fun openChapter(mangaId: String, chapterId: String) { nav.navigate(Routes.reader(mangaId, chapterId)) }
                    override fun section(section: String): Boolean {
                        val top = when (section) {
                            "home" -> TopLevel.Home; "search" -> TopLevel.Search; "library" -> TopLevel.Library; "profile" -> TopLevel.Profile
                            else -> null
                        }
                        when {
                            top != null -> nav.navigate(top.route) { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true }
                            section == "settings" -> nav.navigate(Routes.LYRIA_AI) { launchSingleTop = true }
                            section == "back" -> nav.popBackStack()
                            else -> return false
                        }
                        return true
                    }
                }
            }
            val aiPage = when {
                current == TopLevel.Home.route -> "home"; current == TopLevel.Search.route -> "search"
                current == TopLevel.Library.route -> "library"; current == TopLevel.Profile.route -> "profile"
                current?.startsWith("work/") == true -> "work"; current?.startsWith("reader/") == true -> "reader"
                else -> null
            }
            NavHost(
                nav, startDestination = TopLevel.Home.route, modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                enterTransition = { fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 10 } },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(260)) },
                popExitTransition = { fadeOut(tween(200)) + slideOutHorizontally(tween(200)) { it / 10 } },
            ) {
                composable(TopLevel.Home.route) { HomeScreen(openWork, openChapter) }
                composable(TopLevel.Search.route) { SearchScreen(openWork) }
                composable(TopLevel.Library.route) { LibraryScreen(openWork) }
                composable(TopLevel.Profile.route) {
                    ProfileScreen(onOpenSettings = { nav.navigate(Routes.SETTINGS) })
                }
                composable(Routes.DOWNLOADS) {
                    com.lyria.reader.ui.downloads.DownloadsScreen(
                        onBack = { nav.popBackStack() },
                        onOpenWork = { id -> nav.navigate(Routes.downloadsWork(id)) },
                    )
                }
                composable(Routes.DOWNLOADS_WORK, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                    com.lyria.reader.ui.downloads.WorkDownloadsScreen(
                        mangaId = entry.arguments?.getString("id").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onOpenWork = openWork,
                        onOpenChapter = openChapter,
                    )
                }
                composable(Routes.PERSONALIZATION) {
                    PersonalizationScreen(onBack = { nav.popBackStack() })
                }
                composable(Routes.LYRIA_AI) {
                    com.lyria.reader.ai.AiSettingsScreen(
                        onBack = { nav.popBackStack() },
                        onOpenChat = { nav.navigate(Routes.LYRIA_CHAT) { launchSingleTop = true } },
                    )
                }
                composable(Routes.LYRIA_CHAT) {
                    com.lyria.reader.ai.AiChatScreen(
                        nav = aiNav, page = aiPage,
                        onBack = { nav.popBackStack() },
                        onOpenSettings = { nav.navigate(Routes.LYRIA_AI) { launchSingleTop = true } },
                    )
                }
                composable(Routes.INFO) {
                    InfoScreen(onBack = { nav.popBackStack() })
                }
                composable(Routes.WORK, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                    DetailScreen(
                        workId = entry.arguments?.getString("id").orEmpty(),
                        onBack = { nav.popBackStack() },
                        onOpenChapter = openChapter,
                    )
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
                        onOpenChapter = { ch ->
                            nav.navigate(Routes.reader(mangaId, ch.id)) {
                                popUpTo(Routes.READER) { inclusive = true }
                            }
                        },
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        onBack = { nav.popBackStack() },
                        onNavigate = { route -> nav.navigate(route) { launchSingleTop = true } },
                    )
                }
            }
        }
        } // fin capa Scaffold (zIndex 0)

        val aiState by container.aiRepository.state.collectAsStateWithLifecycle()
        val aiConsent by container.settingsStore.aiConsent.collectAsStateWithLifecycle(initialValue = false)
        // Solo se ocultan en el chat/ajustes de Lyria y en el lector a pantalla completa (igual que la web).
        val fabHidden = current == Routes.LYRIA_CHAT || current == Routes.LYRIA_AI || (current?.startsWith("reader/") == true)
        // Alto EXTRA de la barra superior/inferior de la app; las barras del sistema las suma DraggableFab por su cuenta.
        val topInset = if (showBar) 64.dp else 0.dp
        val bottomInset = if (showBar) 80.dp else 0.dp
        var socialOpen by remember { mutableStateOf(false) }

        // Capa por encima del Scaffold/NavigationBar (elevación Material puede tapar hermanos sin zIndex).
        // SideDrawer va después con zIndex mayor para quedar por encima cuando está abierto.
        if (!fabHidden) {
            Box(Modifier.fillMaxSize().zIndex(20f)) {
                SocialFab(
                    settings = container.settingsStore,
                    topInset = topInset,
                    bottomInset = bottomInset,
                    onOpen = { socialOpen = true },
                )
                val ai = aiState
                // Sin ajustes del servidor (sin sesión) se usan los valores por defecto y el botón se ve igualmente;
                // con ajustes se respetan «Activar Lyria AI» y «Mostrar botón flotante» (como en la web).
                val aiFabShown = ai == null || (ai.settings.enabled && ai.settings.fabVisible)
                if (aiFabShown) {
                    com.lyria.reader.ai.AiFab(
                        settings = container.settingsStore,
                        sizeKey = ai?.settings?.characterSize ?: "md",
                        animated = ai?.settings?.animations ?: true,
                        topInset = topInset,
                        bottomInset = bottomInset,
                        onClick = {
                            when {
                                aiConsent -> nav.navigate(Routes.LYRIA_CHAT) { launchSingleTop = true }
                                else -> nav.navigate(Routes.LYRIA_AI) { launchSingleTop = true }
                            }
                        },
                    )
                }
            }
        }
        if (socialOpen) {
            SocialSheet(onDismiss = { socialOpen = false })
        }

        Box(Modifier.zIndex(30f)) {
            SideDrawer(
                open = drawerOpen,
                user = user,
                onClose = { drawerOpen = false },
                onOpenProfile = {
                    nav.navigate(TopLevel.Profile.route) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onNavigate = { route ->
                    nav.navigate(route) {
                        launchSingleTop = true
                    }
                },
            )
        }
    }
    }
}
