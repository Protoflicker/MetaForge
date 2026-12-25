package com.example.metaforge

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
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
import org.junit.Assert.assertEquals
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
        override suspend fun startDraft(plan: DraftPlan) { draft.value = Draft(plan, isStarted = true).following() }
        override suspend fun changePlan(change: (DraftPlan) -> DraftPlan) { draft.value = draft.value.let { it.copy(plan = change(it.plan)) }.following() }
        override suspend fun step(change: (DraftState) -> DraftState) {
            before += draft.value
            draft.value = draft.value.let { it.copy(state = change(it.state), canUndo = true) }
        }
        override suspend fun undo() { before.removeLastOrNull()?.let { draft.value = it } }
        private fun Draft.following() = copy(state = state.copy(isUserFirstPick = plan.isFirstPick, banCountPerSide = plan.banCount))
    }

    /** Strongest first. Fanny loses to Khufra. */
    private val names = listOf("Fanny", "Khufra", "Bruno", "Kagura", "Terizla", "Karrie", "Miya", "Layla", "Estes", "Ling", "Xavier", "Yve", "Zhask")
    private val lanes = listOf("Jungle", "Roam", "Gold Lane", "Mid Lane", "Exp Lane", "Gold Lane", "Gold Lane", "Gold Lane", "Roam", "Jungle", "Mid Lane", "Mid Lane", "Mid Lane")

    /** How often the way to a new draft was taken. */
    private var asked = 0

    private fun openDraft() {
        val heroes = names.mapIndexed { i, name ->
            val counters = if (name == "Fanny") """{"heroid":2,"heroname":"Khufra"}""" else ""
            """{"hero_name":"$name","mlid":"${i + 1}","portrait":"","laning":["${lanes[i]}"],"class":"${if (name == "Khufra") "Tank" else "Mage"}","speciality":[],"counters":[$counters],"synergies":[]}"""
        }
        val service = HeroMetaService(
            jsonLoader = { """{"data":[${heroes.joinToString(",")}]}""" },
            rankDataLoader = { names.indices.associate { i -> i + 1 to HeroRankData(i + 1, names[i], 0.60 - i * 0.01, 0.02, 0.5 - i * 0.04) } }
        )
        val viewModel = DraftViewModel(MemoryDrafts(), service)
        rule.setContent {
            MetaForgeTheme(isDark = true) { DraftScreen(onNavigateBack = {}, onNavigateToHeroInfo = {}, onNewDraft = { asked++ }, viewModel = viewModel) }
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("First Ban Phase").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun press(label: String) { rule.onNodeWithContentDescription(label).performClick(); rule.waitForIdle() }
    private fun button(word: String) { rule.onNodeWithText(word).performClick(); rule.waitForIdle() }
    private fun isThere(label: String) { rule.onNodeWithContentDescription(label).assertIsDisplayed() }

    /** Types the name, takes the hero and confirms it. It may be recommended or not. */
    private fun enter(name: String, confirm: String = "Confirm") {
        press("Find a hero")
        rule.onNode(hasSetTextAction()).performTextInput(name.lowercase())
        rule.onAllNodes(hasContentDescription(name) or hasContentDescription("$name, recommended"))[0].performClick()
        rule.waitForIdle()
        button(confirm)
    }

    // ─── The first look ──────────────────────────────────────────────────────

    @Test
    fun the_screen_begins_like_the_game() {
        openDraft()
        rule.onNodeWithText("Your ban 1 of 5").assertIsDisplayed()
        listOf("Best", "All", "EXP", "Gold", "Mid", "Roam", "Jungle").forEach { rule.onNodeWithText(it).assertIsDisplayed() }
        isThere("Your ban 1: next")
        isThere("Enemy ban 1: empty")
        isThere("Your team 1: empty")
        isThere("Enemy 5: empty")
        isThere("Fanny, recommended")
        rule.onNodeWithText("Ban").assertIsNotEnabled()
        rule.onNodeWithContentDescription("Undo").assertIsNotEnabled()
    }

    // ─── Tap and confirm ─────────────────────────────────────────────────────

    @Test
    fun a_hero_is_shown_first_and_banned_with_the_button() {
        openDraft()
        press("Fanny, recommended")
        isThere("Your ban 1: Fanny, not confirmed")
        rule.onNodeWithText("Banned in 50% of Mythic matches").assertIsDisplayed()
        button("Ban")
        isThere("Your ban 1: Fanny")
        isThere("Your ban 2: next")
        press("Undo")
        isThere("Your ban 1: next")
    }

    @Test
    fun a_second_tap_on_the_hero_confirms_it() {
        openDraft()
        repeat(2) { press("Fanny, recommended") }
        isThere("Your ban 1: Fanny")
    }

    @Test
    fun picks_can_begin_with_open_bans() {
        openDraft()
        button("To picks")
        rule.onNodeWithText("Ally Team Pick").assertIsDisplayed()
        press("Fanny, recommended")
        button("Confirm")
        isThere("Your team 1: Fanny")
        rule.onNodeWithText("Enemy Team Pick").assertIsDisplayed()
        rule.onNodeWithText("Likely").assertIsDisplayed()
    }

    @Test
    fun the_answer_to_the_enemy_says_why() {
        openDraft()
        press("Setup: Mythic, Solo, Blue, change")
        button("Red")
        button("Back to the draft")
        button("To picks")
        enter("Fanny")
        press("Khufra, recommended")
        rule.onNodeWithText("Strong against Fanny").assertIsDisplayed()
    }

    // ─── The setup ───────────────────────────────────────────────────────────

    @Test
    fun the_setup_can_be_corrected_during_the_draft() {
        openDraft()
        enter("Fanny", "Ban")
        press("Setup: Mythic, Solo, Blue, change")
        listOf("Rank", "Playing as", "Your team", "Your pick", "Your lane").forEach { rule.onNodeWithText(it).assertExists() }
        button("Epic")
        button("Red")
        press("Player 2, picks 3rd of 10")
        button("Roam")
        button("Back to the draft")
        isThere("Setup: Epic, Solo, Red, pick 2, Roam, change")
        isThere("Your team 2: empty, yours")
        isThere("Your ban 1: Fanny")
        rule.onNodeWithText("Enemy ban 1 of 3").assertIsDisplayed()
        rule.onNodeWithContentDescription("Your ban 4: empty").assertDoesNotExist()
        rule.onNodeWithText("2nd pick").assertIsDisplayed()
    }

    @Test
    fun friends_have_as_many_places_as_they_are() {
        openDraft()
        press("Setup: Mythic, Solo, Blue, change")
        button("Duo")
        press("Player 1, picks 1st of 10")
        rule.onNodeWithText("1 of 2").assertExists()
        press("Player 3, picks 5th of 10")
        button("Back to the draft")
        isThere("Setup: Mythic, Duo, Blue, picks 1 and 3, change")
        isThere("Your team 1: empty, yours")
        isThere("Your team 3: empty, yours")
    }

    // ─── In any order ────────────────────────────────────────────────────────

    @Test
    fun a_filled_place_can_be_changed_and_cleared() {
        openDraft()
        button("To picks")
        enter("Fanny")
        press("Your team 1: Fanny")
        enter("Khufra")
        press("Your team 1: Khufra")
        button("Clear")
        isThere("Your team 1: next")
    }

    @Test
    fun a_later_place_can_be_filled_first() {
        openDraft()
        press("Enemy 4: empty")
        enter("Bruno")
        isThere("Enemy 4: Bruno")
    }

    // ─── Finding a hero ──────────────────────────────────────────────────────

    @Test
    fun the_search_forgives_a_typing_mistake() {
        openDraft()
        press("Find a hero")
        rule.onNode(hasSetTextAction()).performTextInput("kagru")
        press("Kagura")
        isThere("Your ban 1: Kagura, not confirmed")
    }

    // ─── The end ─────────────────────────────────────────────────────────────

    @Test
    fun a_finished_draft_says_who_is_better_and_leads_to_the_next() {
        openDraft()
        button("To picks")
        names.take(10).forEach { enter(it) }
        rule.onNodeWithText("Your heroes").assertExists()
        button("New draft")
        assertEquals(1, asked)
    }
}
