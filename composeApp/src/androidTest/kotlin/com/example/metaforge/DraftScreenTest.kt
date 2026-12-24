package com.example.metaforge

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroRankData
import com.example.metaforge.domain.repository.Draft
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.presentation.screens.draft_arena.DraftScreen
import com.example.metaforge.presentation.screens.draft_arena.DraftViewModel
import com.example.metaforge.presentation.theme.MetaForgeTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * UI tests for [DraftScreen]: a player enters a draft and reads what to do next.
 *
 * The screen gets its own [DraftViewModel] with a draft in memory and thirteen heroes, so neither Koin
 * nor the internet is needed. Heroes are found by their name, places on the board by what a screen reader says.
 */
@RunWith(AndroidJUnit4::class)
class DraftScreenTest {

    @get:Rule
    val rule = createComposeRule()

    /** Like the app's own repository, without anything that is saved. */
    private class MemoryDrafts : DraftRepository {
        private val draft = MutableStateFlow(Draft())
        private val before = ArrayDeque<Draft>()
        override fun getDraft(): Flow<Draft> = draft
        override fun getAllHeroes(): Flow<List<Hero>> = flowOf(emptyList())
        override suspend fun syncHeroes() {}
        override suspend fun startDraft() { draft.value = Draft(draft.value.plan.again(), isStarted = true).following() }
        override suspend fun changePlan(change: (DraftPlan) -> DraftPlan) { draft.value = draft.value.let { it.copy(plan = change(it.plan)) }.following() }
        override suspend fun step(plan: (DraftPlan) -> DraftPlan, change: (DraftState) -> DraftState) {
            before += draft.value
            draft.value = draft.value.let { it.copy(plan = plan(it.plan), state = change(it.state), canUndo = true) }
        }
        override suspend fun undo() { before.removeLastOrNull()?.let { draft.value = it } }
        private fun Draft.following() = copy(state = state.copy(isUserFirstPick = plan.isFirstPick, banCountPerSide = plan.banCount))
    }

    /** Strongest first. Fanny loses to Khufra. */
    private val names = listOf("Fanny", "Khufra", "Bruno", "Kagura", "Terizla", "Karrie", "Miya", "Layla", "Estes", "Ling", "Xavier", "Yve", "Zhask")
    private val lanes = listOf("Jungle", "Roam", "Gold Lane", "Mid Lane", "Exp Lane", "Gold Lane", "Gold Lane", "Gold Lane", "Roam", "Jungle", "Mid Lane", "Mid Lane", "Mid Lane")

    private fun openDraft() {
        val heroes = names.mapIndexed { i, name ->
            val counters = if (name == "Fanny") """{"heroid":2,"heroname":"Khufra"}""" else ""
            """{"hero_name":"$name","mlid":"${i + 1}","portrait":"","laning":["${lanes[i]}"],"class":"${if (name == "Khufra") "Tank" else "Mage"}","speciality":[],"counters":[$counters],"synergies":[]}"""
        }
        val service = HeroMetaService(
            jsonLoader = { """{"data":[${heroes.joinToString(",")}]}""" },
            rankDataLoader = { names.indices.associate { i -> i + 1 to HeroRankData(i + 1, names[i], 0.60 - i * 0.01, 0.02, 0.5 - i * 0.04) } }
        )
        // A second passes between two taps, however fast the test is.
        var clock = 0L
        val viewModel = DraftViewModel(MemoryDrafts(), service) { clock += 1000; clock }
        rule.setContent {
            MetaForgeTheme(isDark = true) { DraftScreen(onNavigateBack = {}, onNavigateToHeroInfo = {}, viewModel = viewModel) }
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Good bans for your team").fetchSemanticsNodes().isNotEmpty() }
    }

    /** The first card or portrait with this name. */
    private fun tap(name: String) { rule.onAllNodesWithText(name)[0].performClick(); rule.waitForIdle() }
    private fun press(label: String) { rule.onNodeWithContentDescription(label).performClick(); rule.waitForIdle() }

    // ─── The first look ──────────────────────────────────────────────────────

    @Test
    fun suggestions_are_there_without_a_question() {
        openDraft()
        rule.onNodeWithText("Tap every hero that gets banned, by either team.").assertIsDisplayed()
        rule.onNodeWithText("Good bans for your team").assertIsDisplayed()
        rule.onNodeWithText("Banned in 50% of Mythic matches").assertIsDisplayed()
        rule.onNodeWithContentDescription("Ban 1: next").assertIsDisplayed()
        rule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
    }

    // ─── One tap per hero ────────────────────────────────────────────────────

    @Test
    fun one_tap_bans_a_hero_and_undo_takes_it_back() {
        openDraft()
        tap("Fanny")
        rule.onNodeWithText("Bans: 1 of 10").assertIsDisplayed()
        rule.onNodeWithContentDescription("Ban 1: Fanny").assertIsDisplayed()
        rule.onNodeWithContentDescription("Undo").assertIsEnabled()
        press("Undo")
        rule.onNodeWithContentDescription("Ban 1: next").assertIsDisplayed()
    }

    @Test
    fun picks_can_begin_with_open_bans() {
        openDraft()
        tap("Fanny")
        rule.onNodeWithText("To picks").performClick()
        rule.onNodeWithText("Your team picks").assertIsDisplayed()
        rule.onNodeWithContentDescription("Your team 1: next").assertIsDisplayed()
        press("Show the bans, 1 entered")
        rule.onNodeWithContentDescription("Ban 1: Fanny").assertIsDisplayed()
    }

    @Test
    fun a_suggestion_takes_the_own_place() {
        openDraft()
        rule.onNodeWithText("To picks").performClick()
        tap("Fanny")
        rule.onNodeWithContentDescription("Your team 1: Fanny, you").assertIsDisplayed()
        rule.onNodeWithText("Enemy picks 2").assertIsDisplayed()
    }

    @Test
    fun the_answer_to_the_enemy_comes_first() {
        openDraft()
        rule.onNodeWithText("To picks").performClick()
        press("Enemy, tap when it picks now")
        tap("Fanny")
        press("My place is 1st")
        rule.onNodeWithText("Your pick").assertIsDisplayed()
        rule.onNodeWithText("Strong against Fanny").assertIsDisplayed()
    }

    // ─── In any order ────────────────────────────────────────────────────────

    @Test
    fun a_filled_place_can_be_changed_and_cleared() {
        openDraft()
        rule.onNodeWithText("To picks").performClick()
        tap("Fanny")
        press("Your team 1: Fanny, you")
        rule.onNodeWithText("Change Fanny").assertIsDisplayed()
        tap("Khufra")
        press("Your team 1: Khufra, you")
        rule.onNodeWithText("Clear").performClick()
        rule.onNodeWithContentDescription("Your team 1: next, you").assertIsDisplayed()
    }

    @Test
    fun a_later_place_can_be_filled_first() {
        openDraft()
        rule.onNodeWithText("To picks").performClick()
        press("Enemy 4: empty")
        rule.onNodeWithText("Tap the hero for the lit place.").assertIsDisplayed()
        tap("Bruno")
        rule.onNodeWithContentDescription("Enemy 4: Bruno").assertIsDisplayed()
    }

    // ─── Finding a hero ──────────────────────────────────────────────────────

    @Test
    fun the_search_forgives_a_typing_mistake() {
        openDraft()
        press("Find a hero")
        rule.onNode(hasSetTextAction()).performTextInput("kagru")
        rule.onAllNodesWithText("Kagura").assertCountEquals(1)
        tap("Kagura")
        // The field stays open for the next ban until it is closed.
        press("Stop searching")
        rule.onNodeWithContentDescription("Ban 1: Kagura").assertIsDisplayed()
    }

    // ─── The set-up ──────────────────────────────────────────────────────────

    @Test
    fun the_rank_changes_without_losing_the_bans() {
        openDraft()
        tap("Fanny")
        press("Rank: Mythic, change")
        rule.onNodeWithText("Epic").performClick()
        rule.onNodeWithText("Bans: 1 of 6").assertIsDisplayed()
        rule.onNodeWithContentDescription("Ban 1: Fanny").assertIsDisplayed()
    }

    @Test
    fun a_squad_is_not_asked_for_place_and_lane() {
        openDraft()
        press("Setup")
        rule.onNodeWithText("Your place in the team").assertExists()
        rule.onNodeWithText("Squad").performClick()
        rule.onNodeWithText("Your place in the team").assertDoesNotExist()
        rule.onNodeWithText("Your lane").assertDoesNotExist()
        rule.onNodeWithText("all five picks are yours").assertExists()
    }

    // ─── The end ─────────────────────────────────────────────────────────────

    @Test
    fun a_finished_draft_says_who_is_better_and_leads_to_the_next() {
        openDraft()
        rule.onNodeWithText("To picks").performClick()
        press("Enemy, tap when it picks now")
        names.take(10).forEach { name ->
            rule.onNode(hasSetTextAction()).performClick()
            rule.onNode(hasSetTextAction()).performTextInput(name.lowercase())
            tap(name)
        }
        rule.onNodeWithText("New draft").assertIsDisplayed()
        rule.onNodeWithText("Something wrong? Tap a place to change it.").assertIsDisplayed()
        rule.onNodeWithText("New draft").performClick()
        rule.onNodeWithContentDescription("Ban 1: next").assertIsDisplayed()
    }
}
