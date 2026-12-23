package com.example.metaforge.presentation.draft_arena

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.NoDatabase
import com.example.metaforge.clientAnswering
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.MetaForgeDatabaseWrapper
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.remote.HeroMetaFetcher
import com.example.metaforge.data.remote.api.MLBBApiService
import com.example.metaforge.data.repository.DraftRepositoryImpl
import com.example.metaforge.data.repository.HeroStatsRepositoryImpl
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.presentation.screens.draft_arena.DraftSlot
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.DraftViewModel
import com.example.metaforge.rates
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Whole drafts through [DraftViewModel] and the real repository: where the next hero goes,
 * and that every step can be taken back. [DraftViewModelTest] covers the suggestions.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DraftFlowTest {

    /** Hero 1 is the strongest, hero 12 the weakest. Hero 2 beats hero 1. */
    private val heroes = (1..12).map { metaHero(it, "Hero $it", losesTo = if (it == 1) listOf(2) else emptyList()) }
    private val figures = (1..12).associate { rates(it, win = 0.60 - it * 0.01) }

    @BeforeTest
    fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }

    @AfterTest
    fun tearDown() { Dispatchers.resetMain() }

    private fun draft(partySize: Int = 1, picks: Set<Int> = setOf(1), isFirst: Boolean = true): DraftViewModel {
        val store = MemoryDataStore()
        val prefs = DraftPreferences(store)
        val client = clientAnswering { respondError(HttpStatusCode.NotFound) }
        val api = MLBBApiService(client)
        val snapshot = HeroSnapshotSource { "{}" }
        val repository = DraftRepositoryImpl(
            prefs, MetaForgeDatabaseWrapper(NoDatabase), api, HeroStatsRepositoryImpl(api, prefs, snapshot),
            HeroMetaFetcher(client, store, snapshot), snapshot
        )
        val service = HeroMetaService(jsonLoader = { metaJson(*heroes.toTypedArray()) }, rankDataLoader = { figures })
        return DraftViewModel(repository, service).apply { setupDraft(partySize, picks, isFirst, setOf(HeroLane.GOLD_LANE), banCount = 3) }
    }

    private val DraftViewModel.ready get() = assertIs<DraftUiState.Ready>(uiState.value)
    private val DraftViewModel.board get() = ready.draftState
    private fun DraftViewModel.choose(vararg ids: Int) = ids.forEach { choose(ready.heroes.getValue(it)) }
    private fun DraftState.ids() = listOf(allyBans, enemyBans, allySlots, enemySlots).map { side -> side.mapNotNull { it?.id } }

    // ─── Where the next hero goes ────────────────────────────────────────────

    @Test
    fun `own bans fill up first and the enemy's follow`() = runTest {
        val draft = draft()
        draft.choose(1, 2, 3)
        assertEquals(DraftSlot(isBan = true, isAlly = false, index = 0), draft.ready.target)
        // Both teams may ban the same hero.
        draft.choose(1, 4, 5)
        assertEquals(listOf(1, 2, 3) to listOf(1, 4, 5), draft.board.ids().let { it[0] to it[1] })
        assertTrue(draft.board.isBanPhaseComplete)
    }

    @Test
    fun `picks follow the order of a ranked draft`() = runTest {
        val draft = draft(picks = setOf(3))
        draft.closeBans()
        val order = (1..10).map { id -> draft.ready.target.let { "${if (it!!.isAlly) "own" else "enemy"} ${it.index + 1}" }.also { draft.choose(id) } }
        // The own place comes before the team-mate's when both are open.
        assertEquals(listOf("own 1", "enemy 1", "enemy 2", "own 3", "own 2", "enemy 3", "enemy 4", "own 4", "own 5", "enemy 5"), order)
        assertTrue(draft.board.isComplete)
        assertNull(draft.ready.target)
    }

    @Test
    fun `a place the player points at comes first`() = runTest {
        val draft = draft()
        draft.touch(DraftSlot(isBan = true, isAlly = false, index = 2))
        draft.choose(7)
        assertEquals(7, draft.board.enemyBans[2]?.id)
        // More enemy bans follow until the player points elsewhere.
        assertEquals(DraftSlot(isBan = true, isAlly = false, index = 0), draft.ready.target)
    }

    @Test
    fun `a hero that is gone is not taken twice`() = runTest {
        val draft = draft()
        draft.choose(1, 1)
        assertEquals(listOf(1), draft.board.ids()[0], "one team can't ban a hero twice")
        draft.closeBans()
        draft.choose(1)
        assertTrue(draft.board.ids()[2].isEmpty(), "a banned hero can't be picked")
    }

    // ─── Bans that ran out ───────────────────────────────────────────────────

    @Test
    fun `picks can begin although bans are open and the way back stays open`() = runTest {
        val draft = draft()
        draft.choose(1)
        draft.closeBans()
        assertEquals(DraftSlot(isBan = false, isAlly = true, index = 0), draft.ready.target)

        draft.touch(DraftSlot(isBan = true, isAlly = true, index = 1))
        assertFalse(draft.board.isBanPhaseComplete)
        assertEquals(DraftSlot(isBan = true, isAlly = true, index = 1), draft.ready.target)
    }

    // ─── Taking things back ──────────────────────────────────────────────────

    @Test
    fun `undo walks back through every kind of step`() = runTest {
        val draft = draft()
        val start = draft.board
        draft.choose(1, 2)
        draft.closeBans()
        draft.choose(3)
        draft.touch(DraftSlot(isBan = false, isAlly = true, index = 0))
        draft.removeSelected()
        assertTrue(draft.board.ids()[2].isEmpty())

        draft.undo()
        assertEquals(3, draft.board.allySlots[0]?.id, "the removed hero is back")
        draft.undo()
        assertNull(draft.board.allySlots[0])
        draft.undo()
        assertFalse(draft.board.bansClosed)
        repeat(2) { draft.undo() }
        assertEquals(start, draft.board)
        assertFalse(draft.ready.canUndo)
    }

    @Test
    fun `a removed hero leaves its place open for the next one`() = runTest {
        val draft = draft()
        draft.choose(1, 2, 3)
        draft.removeHero(slotIndex = 1, isAlly = true, isBan = true)
        draft.choose(9)
        assertEquals(listOf(1, 9, 3), draft.board.ids()[0])
    }

    @Test
    fun `starting over leaves nothing to undo`() = runTest {
        val draft = draft()
        draft.choose(1, 2)
        draft.resetDraft()
        assertTrue(draft.board.isEmpty)
        assertFalse(draft.ready.canUndo)
    }

    // ─── What the lists show ─────────────────────────────────────────────────

    @Test
    fun `suggestions show for the own turn and all heroes for the others`() = runTest {
        val draft = draft(picks = setOf(1))
        assertFalse(draft.ready.showsAllHeroes, "own bans come with suggestions")
        draft.closeBans()
        assertFalse(draft.ready.showsAllHeroes, "own pick comes with suggestions")
        draft.choose(3)
        assertTrue(draft.ready.showsAllHeroes, "nobody needs advice for the enemy's pick")
    }

    @Test
    fun `a list chosen by hand holds until the turn changes`() = runTest {
        val draft = draft()
        draft.showAllHeroes(true)
        draft.choose(1)
        assertTrue(draft.ready.showsAllHeroes, "still the own bans")
        draft.closeBans()
        assertFalse(draft.ready.showsAllHeroes)
    }

    @Test
    fun `suggestions name the enemies a hero beats`() = runTest {
        val draft = draft(isFirst = false)
        draft.closeBans()
        draft.choose(1)
        val best = draft.ready.pickSuggestionGroups.single().suggestions.first()
        assertEquals("Hero 2", best.hero.name)
        assertEquals(listOf("Hero 1"), best.beats.map { it.name })
    }

    @Test
    fun `a finished draft says who beats whom`() = runTest {
        val draft = draft(isFirst = false)
        draft.closeBans()
        draft.choose(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)
        assertEquals(5, draft.ready.verdicts.size)
        assertEquals(listOf("Hero 2" to listOf("Hero 1")), draft.ready.verdicts.filter { it.beats.isNotEmpty() }.map { v -> v.hero.name to v.beats.map { it.name } })
    }
}
