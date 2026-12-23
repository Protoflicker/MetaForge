package com.example.metaforge.presentation.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.presentation.screens.counterpick.CounterPickScreen
import com.example.metaforge.presentation.screens.draft_arena.DraftScreen
import com.example.metaforge.presentation.screens.draft_setup.DraftSetupScreen
import com.example.metaforge.presentation.screens.hero_encyclopedia.HeroInfoScreen
import com.example.metaforge.presentation.screens.hero_encyclopedia.HeroListScreen
import com.example.metaforge.presentation.screens.home.HomeScreen
import com.example.metaforge.presentation.screens.settings.SettingsScreen
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

object Routes {
    const val HOME         = "home"
    const val DRAFT_SETUP  = "draft_setup"
    // picks and lanes are dash-separated (e.g. "1-3", "GOLD_LANE-JUNGLE").
    // Use "none" sentinel for Squad (no per-slot preference).
    const val DRAFT_ARENA  = "draft_arena/{rank}/{party}/{picks}/{isFirst}/{lanes}/{banCount}"
    const val COUNTER_PICK = "counter_pick"
    // tier: the tier the list opens at, "none" for its top
    const val HERO_LIST    = "hero_list/{tier}"
    const val HERO_INFO    = "hero_info/{heroId}"
    const val SETTINGS     = "settings"

    fun draftArena(plan: DraftPlan): String = DRAFT_ARENA
        .replace("{rank}", plan.rank)
        .replace("{party}", plan.partySize.toString())
        .replace("{picks}", plan.picks.sorted().joinToString("-").ifEmpty { "none" })
        .replace("{isFirst}", plan.isFirstPick.toString())
        .replace("{lanes}", plan.lanes.joinToString("-") { it.name }.ifEmpty { "none" })
        .replace("{banCount}", plan.banCount.toString())

    fun heroList(tier: HeroTier?): String = HERO_LIST.replace("{tier}", tier?.name ?: "none")
    fun heroInfo(heroId: Int): String = HERO_INFO.replace("{heroId}", heroId.toString())
}

@Composable
fun AppNavHost(navController: NavHostController) {
    val drafts: DraftRepository = koinInject()
    val scope = rememberCoroutineScope()

    // A second tap while a screen is still coming or going must not open it twice or leave two at once.
    fun NavBackStackEntry.go(route: String, leaveThis: Boolean = false) {
        if (lifecycle.currentState != Lifecycle.State.RESUMED) return
        navController.navigate(route) {
            if (leaveThis) destination.route?.let { popUpTo(it) { inclusive = true } }
        }
    }
    fun NavBackStackEntry.back() {
        if (lifecycle.currentState == Lifecycle.State.RESUMED) navController.popBackStack()
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = { fadeIn(tween(170)) + slideInHorizontally(tween(210)) { it / 12 } },
        exitTransition = { fadeOut(tween(110)) },
        popEnterTransition = { fadeIn(tween(170)) },
        popExitTransition = { fadeOut(tween(110)) + slideOutHorizontally(tween(210)) { it / 12 } }
    ) {
        composable(Routes.HOME) { entry ->
            HomeScreen(
                onNavigateToDraftSetup = { entry.go(Routes.DRAFT_SETUP) },
                onNavigateToHeroList   = { tier -> entry.go(Routes.heroList(tier)) },
                onNavigateToSettings   = { entry.go(Routes.SETTINGS) },
                onNavigateToHeroInfo   = { heroId -> entry.go(Routes.heroInfo(heroId)) },
                onResumeDraft          = { draft -> entry.go(Routes.draftArena(draft.plan)) }
            )
        }

        composable(Routes.SETTINGS) { entry ->
            SettingsScreen(onNavigateBack = { entry.back() })
        }

        composable(Routes.DRAFT_SETUP) { entry ->
            DraftSetupScreen(
                onNavigateBack = { entry.back() },
                onStartDraft   = { rank, party, picks, isFirst, lanes, banCount ->
                    val plan = DraftPlan(rank, party, picks.toSet(), isFirst, lanes.toSet(), banCount)
                    scope.launch {
                        drafts.startDraft(plan)
                        // Back from a draft leads home, where it can be picked up again, and not to a
                        // setup that would start it over.
                        entry.go(Routes.draftArena(plan), leaveThis = true)
                    }
                }
            )
        }

        composable(Routes.DRAFT_ARENA) { entry ->
            DraftScreen(
                rank      = entry.arguments?.getString("rank")    ?: "Mythic",
                party     = entry.arguments?.getString("party")?.toIntOrNull()  ?: 1,
                picksArg  = entry.arguments?.getString("picks")   ?: "1",
                isFirst   = entry.arguments?.getString("isFirst")?.toBoolean()  ?: true,
                lanesArg  = entry.arguments?.getString("lanes")   ?: "GOLD_LANE",
                banCount  = entry.arguments?.getString("banCount")?.toIntOrNull() ?: 5,
                onNavigateBack = { entry.back() },
                onNavigateToHeroInfo = { heroId -> entry.go(Routes.heroInfo(heroId)) }
            )
        }

        composable(Routes.COUNTER_PICK) { entry ->
            CounterPickScreen(onNavigateBack = { entry.back() })
        }

        composable(Routes.HERO_LIST) { entry ->
            HeroListScreen(
                onNavigateToHeroInfo = { heroId -> entry.go(Routes.heroInfo(heroId)) },
                onNavigateBack = { entry.back() },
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
