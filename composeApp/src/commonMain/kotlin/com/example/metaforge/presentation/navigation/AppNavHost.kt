package com.example.metaforge.presentation.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.metaforge.core.util.BackHandler
import com.example.metaforge.core.util.LocalNavigationBelow
import com.example.metaforge.core.util.hasKeys
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.presentation.components.isOnItsSide
import com.example.metaforge.presentation.screens.counterpick.CounterPickScreen
import com.example.metaforge.presentation.screens.draft_arena.DraftScreen
import com.example.metaforge.presentation.screens.hero_encyclopedia.HeroInfoScreen
import com.example.metaforge.presentation.screens.hero_encyclopedia.HeroListScreen
import com.example.metaforge.presentation.screens.home.HomeScreen
import com.example.metaforge.presentation.screens.settings.SettingsScreen
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

object Routes {
    const val HOME         = "home"
    const val DRAFT        = "draft"
    const val COUNTER_PICK = "counter_pick"
    // tier: the tier the list opens at, "none" for its top
    const val HERO_LIST    = "hero_list/{tier}"
    const val HERO_INFO    = "hero_info/{heroId}"
    const val SETTINGS     = "settings"

    fun heroList(tier: HeroTier?): String = HERO_LIST.replace("{tier}", tier?.name ?: "none")
    fun heroInfo(heroId: Int): String = HERO_INFO.replace("{heroId}", heroId.toString())

    fun partOf(route: String?): AppPart? = when (route) {
        HOME -> AppPart.HOME
        DRAFT -> AppPart.DRAFT
        HERO_LIST, HERO_INFO -> AppPart.HEROES
        SETTINGS -> AppPart.SETTINGS
        else -> null
    }
}

/** The screens, and the way to the four parts of the app beside or below them. */
@Composable
fun AppNavHost(navController: NavHostController) {
    val entry by navController.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val part = Routes.partOf(route)

    fun go(to: AppPart) {
        if (navController.currentBackStackEntry?.lifecycle?.currentState != Lifecycle.State.RESUMED) return
        when (to) {
            AppPart.HOME -> navController.popBackStack(Routes.HOME, inclusive = false)
            AppPart.DRAFT -> navController.navigate(Routes.DRAFT) { launchSingleTop = true }
            AppPart.HEROES -> if (route != Routes.HERO_LIST) navController.navigate(Routes.heroList(null)) { popUpTo(Routes.HOME); launchSingleTop = true }
            AppPart.SETTINGS -> navController.navigate(Routes.SETTINGS) { popUpTo(Routes.HOME); launchSingleTop = true }
        }
    }

    // The draft has the whole screen and leads home in its header. A keyboard needs the room too.
    val isTyping = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val hasBar = route != null && route != Routes.DRAFT && !isTyping
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (isOnItsSide) Row {
            if (hasBar) NavigationRail(part, ::go)
            Screens(navController, Modifier.weight(1f))
        } else Column {
            CompositionLocalProvider(LocalNavigationBelow provides hasBar) {
                Screens(navController, Modifier.weight(1f).then(if (hasBar) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier))
            }
            if (hasBar) NavigationBar(part, ::go)
        }
    }
}

@Composable
private fun Screens(navController: NavHostController, modifier: Modifier) {
    val drafts: DraftRepository = koinInject()
    val scope = rememberCoroutineScope()

    // Esc and the mouse button for back on a computer. A phone tells the navigation itself.
    val entry by navController.currentBackStackEntryAsState()
    BackHandler(hasKeys && entry != null && navController.previousBackStackEntry != null) { navController.popBackStack() }
    // A second tap while a screen is still coming or going must not open it twice or leave two at once.
    fun NavBackStackEntry.go(route: String) {
        if (lifecycle.currentState == Lifecycle.State.RESUMED) navController.navigate(route) { launchSingleTop = route == Routes.DRAFT }
    }
    fun NavBackStackEntry.back() {
        if (lifecycle.currentState == Lifecycle.State.RESUMED) navController.popBackStack()
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier,
        enterTransition = { fadeIn(tween(170)) + slideInHorizontally(tween(210)) { it / 12 } },
        exitTransition = { fadeOut(tween(110)) },
        popEnterTransition = { fadeIn(tween(170)) },
        popExitTransition = { fadeOut(tween(110)) + slideOutHorizontally(tween(210)) { it / 12 } }
    ) {
        composable(Routes.HOME) { entry ->
            HomeScreen(
                onNewDraft           = { scope.launch { drafts.startDraft(); entry.go(Routes.DRAFT) } },
                onOpenDraft          = { entry.go(Routes.DRAFT) },
                onNavigateToHeroList = { tier -> entry.go(Routes.heroList(tier)) },
                onNavigateToHeroInfo = { heroId -> entry.go(Routes.heroInfo(heroId)) }
            )
        }

        composable(Routes.DRAFT) { entry ->
            DraftScreen(
                onNavigateBack = { entry.back() },
                onNavigateToHeroInfo = { heroId -> entry.go(Routes.heroInfo(heroId)) }
            )
        }

        composable(Routes.SETTINGS) { SettingsScreen() }

        composable(Routes.COUNTER_PICK) { entry ->
            CounterPickScreen(onNavigateBack = { entry.back() })
        }

        composable(Routes.HERO_LIST) { entry ->
            HeroListScreen(
                onNavigateToHeroInfo = { heroId -> entry.go(Routes.heroInfo(heroId)) },
                startTier = entry.arguments?.getString("tier")?.let { name -> HeroTier.entries.firstOrNull { it.name == name } }
            )
        }

        composable(Routes.HERO_INFO) { entry ->
            val heroId = entry.arguments?.getString("heroId")?.toIntOrNull() ?: 0
            HeroInfoScreen(
                heroId = heroId,
                onNavigateBack = { entry.back() },
                onNavigateToHeroInfo = { other -> entry.go(Routes.heroInfo(other)) }
            )
        }
    }
}
