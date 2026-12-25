package com.example.metaforge

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.metaforge.core.util.Backs
import com.example.metaforge.core.util.Stroke
import com.example.metaforge.core.util.Strokes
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

/** UI tests for the draft on a computer: a whole hand on the keyboard and none on the mouse. */
class DraftKeysTest {

    @get:Rule
    val rule = createComposeRule()

    /** On a phone the activity gives the screen its life cycle, here the test has to. */
    private class Running : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
    }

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
            CompositionLocalProvider(LocalLifecycleOwner provides remember { Running() }) { MetaForgeTheme(isDark = true) { DraftScreen(onNavigateBack = {}, onNavigateToHeroInfo = {}, onNewDraft = { asked++ }, viewModel = viewModel) } }
        }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("First Ban Phase").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun send(stroke: Stroke) { rule.runOnIdle { Strokes.send(stroke) }; rule.waitForIdle() }
    private fun type(text: String) = text.forEach { send(Stroke.Letter(it)) }
    private fun isThere(label: String) { rule.onNodeWithContentDescription(label).assertIsDisplayed() }

    @Test
    fun letters_search_and_enter_takes_and_confirms() {
        openDraft()
        type("kag")
        isThere("Kagura")
        rule.onNodeWithText("Ally Team Pick").assertDoesNotExist()
        send(Stroke.Enter)
        isThere("Your ban 1: Kagura, not confirmed")
        send(Stroke.Enter)
        isThere("Your ban 1: Kagura")
        send(Stroke.Undo)
        isThere("Your ban 1: next")
    }

    @Test
    fun letters_can_be_erased_until_the_search_is_over() {
        openDraft()
        type("ka")
        repeat(2) { send(Stroke.Erase) }
        rule.onNodeWithText("Best").assertIsDisplayed()
    }

    @Test
    fun arrows_walk_through_the_heroes_and_step_over_taken_ones() {
        openDraft()
        send(Stroke.Move(1, 0))
        isThere("Your ban 1: Fanny, not confirmed")
        send(Stroke.Move(1, 0))
        isThere("Your ban 1: Khufra, not confirmed")
        send(Stroke.Move(-1, 0)); send(Stroke.Enter)
        isThere("Your ban 1: Fanny")
        send(Stroke.Move(1, 0))
        isThere("Your ban 2: Khufra, not confirmed")
        send(Stroke.Move(-1, 0))
        isThere("Your ban 2: Khufra, not confirmed")
    }

    @Test
    fun escape_lets_go_of_one_thing_after_the_other() {
        openDraft()
        type("fan")
        rule.runOnIdle { Backs.press() }
        rule.onNodeWithText("Best").assertIsDisplayed()
        send(Stroke.Move(1, 0))
        rule.runOnIdle { Backs.press() }
        isThere("Your ban 1: next")
    }

    @Test
    fun a_whole_draft_without_the_mouse() {
        openDraft()
        repeat(10) { type(names[it].lowercase()); repeat(2) { send(Stroke.Enter) } }
        isThere("Enemy ban 5: Ling")
        rule.onNodeWithText("Ally Team Pick").assertIsDisplayed()
    }
}
