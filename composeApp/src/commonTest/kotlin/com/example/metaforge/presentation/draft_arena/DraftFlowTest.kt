package com.example.metaforge.presentation.draft_arena

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.Party
import com.example.metaforge.draftRepository
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.DraftViewModel
import com.example.metaforge.presentation.screens.draft_arena.HeroTab
import com.example.metaforge.presentation.screens.draft_arena.Way
import com.example.metaforge.rates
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
 * Whole drafts through [DraftViewModel] and the real repository, the way a player enters them:
 * what the screen says at every step, where the next hero goes, and that every step can be taken back.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class DraftFlowTest {

    /** Hero 1 is the strongest, hero 24 the weakest. Hero 2 beats hero 1. Two heroes in a row share a lane. */
    private val lanes = listOf("Exp Lane", "Jungle", "Mid Lane", "Roam", "Gold Lane")
    private val heroes = (1..24).map { metaHero(it, "Hero $it", lane = lanes[(it - 1) / 2 % 5], losesTo = if (it == 1) listOf(2) else emptyList()) }
    private val figures = (1..24).associate { rates(it, win = 0.60 - it * 0.01) }

    private val store = MemoryDataStore()
    private var problem: Exception? = null

    /** The app, opened on the same phone. */
    private fun open() = DraftViewModel(
        draftRepository(store), HeroMetaService(jsonLoader = { problem?.let { throw it }; metaJson(*heroes.toTypedArray()) }, rankDataLoader = { figures })
    )

    private val DraftViewModel.ready get() = assertIs<DraftUiState.Ready>(uiState.value)
    private fun DraftViewModel.hero(id: Int) = ready.heroes.getValue(id)
    /** Taps every hero and confirms it. */
    private fun DraftViewModel.enter(vararg ids: Int) = ids.forEach { tap(hero(it)); confirm() }
    private fun DraftViewModel.say(change: (DraftPlan) -> DraftPlan) = changePlan(change)
    private suspend fun fresh() = draftRepository(store).startDraft(DraftPlan()).let { open() }
    private fun DraftViewModel.toPicks() { while (ready.way == Way.TO_PICKS) goOn() }
    private val DraftUiState.Ready.allies get() = board.allySlots.map { it?.id }
    private val DraftUiState.Ready.enemies get() = board.enemySlots.map { it?.id }

    @BeforeTest
    fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }

    @AfterTest
    fun tearDown() { Dispatchers.resetMain() }

    // ─── Whole drafts ────────────────────────────────────────────────────────

    @Test
    fun `a whole draft in every rank and all the way back`() = runTest {
        for (rank in DraftPlan.Ranks) for (isFirst in listOf(true, false)) {
            val draft = fresh().apply { say { it.withRank(rank).copy(isFirstPick = isFirst) } }
            val start = draft.ready
            val perTeam = DraftPlan.bansIn(rank)
            val said = mutableListOf(start.phase to start.whose)
            repeat(perTeam * 2 + 10) { i ->
                draft.enter(i + 1)
                said += draft.ready.phase to draft.ready.whose
            }

            val first = when (rank) { "Epic" -> 1; "Legend" -> 2; else -> 3 }
            val bans = listOf(1..first to "First Ban Phase", first + 1..perTeam to "Second Ban Phase").flatMap { (round, phase) ->
                listOf("Your", "Enemy").flatMap { team -> round.map { phase to "$team ban $it of $perTeam" } }
            }
            val one = "Ally Team Pick" to "Player"
            val two = "Enemy Team Pick" to "Enemy"
            val (blue, red) = if (isFirst) one to two else two to one
            val picks = listOf(blue to 1, red to 1, red to 2, blue to 2, blue to 3, red to 3, red to 4, blue to 4, blue to 5, red to 5).map { (team, i) -> team.first to "${team.second} $i" }
            assertEquals(bans + picks, said.dropLast(1), "$rank, own team first: $isFirst")
            assertTrue(draft.ready.isOver)
            assertNull(draft.ready.way)
            assertEquals(3, draft.ready.result?.reasons?.size)

            repeat(perTeam * 2 + 10) {
                assertTrue(draft.ready.canUndo)
                draft.undo()
                said.removeAt(said.lastIndex)
                assertEquals(said.last(), draft.ready.phase to draft.ready.whose)
            }
            assertEquals(start.copy(canUndo = false), draft.ready)
        }
    }

    // ─── Tap and confirm ─────────────────────────────────────────────────────

    @Test
    fun `a tap shows the hero and the button puts it in`() = runTest {
        val draft = open().apply { tap(hero(1)) }
        assertEquals("Hero 1", draft.ready.preview?.hero?.name)
        assertTrue(draft.ready.board.isEmpty)
        draft.tap(draft.hero(3))
        assertEquals("Hero 3", draft.ready.preview?.hero?.name, "another one takes its place")
        draft.confirm()
        assertEquals(3, draft.ready.board.allyBans[0]?.id)
        assertNull(draft.ready.preview)
        assertEquals(Ban(true, 1), draft.ready.target)
    }

    @Test
    fun `a second tap on the same hero confirms it too`() = runTest {
        val draft = open().apply { tap(hero(5)); tap(hero(5)) }
        assertEquals(listOf(5), draft.ready.board.bans.map { it.id })
    }

    @Test
    fun `the button does nothing without a hero`() = runTest {
        val draft = open().apply { enter(1); confirm(); confirm() }
        assertEquals(1, draft.ready.board.bans.size)
    }

    @Test
    fun `heroes that are gone can not be taken`() = runTest {
        val draft = open().apply { enter(1); tap(hero(1)) }
        assertNull(draft.ready.preview)
        draft.toPicks()
        draft.tap(draft.hero(1))
        assertNull(draft.ready.preview)
        assertTrue(1 in draft.ready.taken)
        draft.show(HeroTab.ALL)
        assertTrue(draft.ready.listed.any { it.id == 1 }, "they stay in the list, so that nothing in it moves")
    }

    @Test
    fun `the enemy can ban what the own team banned`() = runTest {
        val draft = open().apply { enter(1, 2, 3); enter(1) }
        assertEquals(1 to 1, draft.ready.board.allyBans[0]?.id to draft.ready.board.enemyBans[0]?.id)
    }

    // ─── What is recommended ─────────────────────────────────────────────────

    @Test
    fun `the first tab begins with three stars and no question`() = runTest {
        val draft = open().ready
        assertEquals(HeroTab.BEST, draft.tab)
        assertEquals(setOf(1, 2, 3), draft.starred)
        assertEquals(listOf(1, 2, 3), draft.listed.take(3).map { it.id })
        assertEquals(DraftPlan("Mythic"), draft.plan)
    }

    @Test
    fun `for the enemy it is a guess and has no stars`() = runTest {
        val draft = open().apply { toPicks(); enter(1) }
        assertEquals("Likely", draft.ready.label(HeroTab.BEST))
        assertEquals(emptySet(), draft.ready.starred)
        assertTrue(draft.ready.listed.isNotEmpty())
    }

    @Test
    fun `the preview has its reason`() = runTest {
        val draft = open().apply { toPicks(); say { it.copy(isFirstPick = false) }; enter(1); tap(hero(2)) }
        assertEquals("Strong against Hero 1", draft.ready.preview?.reason)
        assertEquals(2, draft.ready.listed.first().id)
    }

    @Test
    fun `the own lane counts for the own card only`() = runTest {
        val draft = open().apply { toPicks(); say { it.withSeat(1).withLane(HeroLane.ROAM) } }
        assertTrue(draft.ready.listed.take(5).none { HeroLane.ROAM in it.lanes }, "team-mates leave it to the player")
        draft.enter(1, 5, 6)
        assertEquals("Your pick" to Pick(true, 1), draft.ready.whose to draft.ready.target)
        assertTrue(draft.ready.listed.take(3).all { HeroLane.ROAM in it.lanes })
    }

    @Test
    fun `the own pick comes before a team-mate's and both are lit`() = runTest {
        val draft = open().apply { say { it.withSeat(2) }; toPicks(); enter(1, 2, 3) }
        assertEquals(Pick(true, 2), draft.ready.target)
        assertEquals(setOf(Pick(true, 1), Pick(true, 2)), draft.ready.lit)
        draft.enter(4)
        assertEquals("Player 2", draft.ready.whose)
        draft.say { it.withSeat(2) }
        assertEquals(emptySet(), draft.ready.plan.seats)
    }

    @Test
    fun `friends have several places and share their lanes`() = runTest {
        val draft = open().apply { say { it.withParty(Party.DUO).withSeat(1).withSeat(2).withLane(HeroLane.ROAM).withLane(HeroLane.MID_LANE) }; toPicks(); enter(1, 3, 4) }
        assertEquals(setOf(HeroLane.ROAM, HeroLane.MID_LANE), draft.ready.listed.take(6).flatMap { it.lanes }.toSet())
        draft.enter(7)
        assertEquals("Your pick" to Pick(true, 2), draft.ready.whose to draft.ready.target)
        assertTrue(draft.ready.listed.take(3).all { it.lanes == listOf(HeroLane.MID_LANE) }, "hero 7 roams, so the middle is left")
    }

    @Test
    fun `a squad fills every lane once and no card stands out`() = runTest {
        val draft = open().apply { say { it.withParty(Party.SQUAD) }; toPicks() }
        assertEquals("Player 1", draft.ready.whose)
        draft.enter(1, 3, 4)
        assertTrue(draft.ready.listed.take(6).none { HeroLane.EXP_LANE in it.lanes })
    }

    // ─── In any order ────────────────────────────────────────────────────────

    @Test
    fun `any place can be filled at any time`() = runTest {
        val draft = open().apply { toPicks(); touch(Pick(false, 3)) }
        assertEquals("Enemy 4", draft.ready.whose)
        assertEquals(setOf(Pick(false, 3)), draft.ready.lit)
        draft.enter(9)
        assertEquals(listOf(null, null, null, 9, null), draft.ready.enemies)
        // The draft goes on from there. What was left out before it is asked for at the end.
        assertEquals(Pick(false, 2), draft.ready.target)
        draft.enter(1, 2, 3, 4)
        assertEquals(Pick(true, 0), draft.ready.target)
        draft.enter(5, 6, 7, 8, 10)
        assertTrue(draft.ready.isOver)
        assertEquals(10, draft.ready.board.picked.size)
    }

    @Test
    fun `the hero in preview goes along to another place`() = runTest {
        val draft = open().apply { toPicks(); tap(hero(4)); touch(Pick(false, 0)); confirm() }
        assertEquals(4, draft.ready.enemies[0])
        assertNull(draft.ready.allies[0])
    }

    @Test
    fun `a pick on a card ends the bans`() = runTest {
        val draft = open().apply { enter(1); touch(Pick(true, 0)); enter(2) }
        assertEquals("Enemy Team Pick", draft.ready.phase)
        draft.undo()
        assertEquals("First Ban Phase", draft.ready.phase)
    }

    @Test
    fun `back lets go of the hero, then of the place`() = runTest {
        val draft = open().apply { toPicks(); touch(Pick(false, 4)); tap(hero(1)); letGo() }
        assertNull(draft.ready.preview)
        assertEquals(Pick(false, 4) to true, draft.ready.target to draft.ready.canLetGo)
        draft.letGo()
        assertEquals(Pick(true, 0) to false, draft.ready.target to draft.ready.canLetGo)
        draft.touch(Pick(false, 4)); draft.touch(Pick(false, 4))
        assertEquals(Pick(true, 0), draft.ready.target, "the same place again does so too")
    }

    // ─── Skipping and changing ───────────────────────────────────────────────

    @Test
    fun `bans can be skipped and filled in later`() = runTest {
        val draft = open().apply { enter(1, 2, 3); goOn() }
        assertEquals(Pick(true, 0) to Way.SKIP, draft.ready.target to draft.ready.way)
        draft.touch(Ban(false, 2))
        assertNull(draft.ready.way)
        draft.enter(4)
        assertEquals(4, draft.ready.board.enemyBans[2]?.id)
        assertEquals(Pick(true, 0), draft.ready.target)
    }

    @Test
    fun `a pick can be skipped and filled in later`() = runTest {
        val draft = open().apply { toPicks(); enter(1); goOn() }
        assertEquals(Pick(false, 1), draft.ready.target)
        draft.goOn()
        assertEquals(Pick(true, 1), draft.ready.target)
        draft.touch(Pick(false, 1))
        draft.enter(2)
        assertEquals(listOf(null, 2, null, null, null), draft.ready.enemies)
        repeat(3) { draft.undo() }
        assertEquals(Pick(false, 0), draft.ready.target, "the skips are taken back")
    }

    @Test
    fun `a filled place is changed and cleared`() = runTest {
        val draft = open().apply { toPicks(); enter(1, 2); touch(Pick(true, 0)) }
        assertEquals(Way.CLEAR, draft.ready.way)
        assertFalse(1 in draft.ready.taken, "the place can keep its hero")
        draft.enter(7)
        assertEquals(7, draft.ready.allies.first())
        assertEquals(Pick(false, 1), draft.ready.target, "and the draft goes on where it was")
        draft.touch(Pick(true, 0)); draft.goOn()
        assertNull(draft.ready.allies.first())
        repeat(2) { draft.undo() }
        assertEquals(1, draft.ready.allies.first())
    }

    // ─── Finding a hero ──────────────────────────────────────────────────────

    @Test
    fun `the tabs show a lane and stay open for the next hero`() = runTest {
        val draft = open().apply { show(HeroTab.ROAM) }
        assertTrue(draft.ready.listed.isNotEmpty() && draft.ready.listed.all { HeroLane.ROAM in it.lanes })
        draft.enter(7)
        assertEquals(HeroTab.ROAM, draft.ready.tab)
        draft.show(HeroTab.ALL)
        assertEquals((1..24).toList(), draft.ready.listed.map { it.id })
    }

    @Test
    fun `the search is over once the hero is confirmed`() = runTest {
        val draft = open().apply { search("hero 21") }
        assertEquals("Hero 21", draft.ready.listed.first().name, "names that are one letter away follow after it")
        draft.enter(21)
        assertEquals("", draft.ready.query)
    }

    // ─── Leaving, returning, starting again ──────────────────────────────────

    @Test
    fun `leaving the app loses nothing`() = runTest {
        open().apply { say { it.withRank("Epic").withSeat(1).withLane(HeroLane.MID_LANE) }; enter(1, 2); toPicks(); enter(3); goOn() }
        val back = open()
        assertEquals(DraftPlan("Epic", seats = setOf(1), lanes = setOf(HeroLane.MID_LANE)), back.ready.plan)
        assertEquals(listOf(1, 2), back.ready.board.bans.map { it.id })
        repeat(5) { back.undo() }
        assertEquals("First Ban Phase" to false, back.ready.phase to back.ready.canUndo)
    }

    @Test
    fun `changing the rank keeps the board`() = runTest {
        val draft = open().apply { enter(1); say { it.withRank("Epic") } }
        assertEquals("Enemy ban 1 of 3", draft.ready.whose)
        assertEquals(listOf(1), draft.ready.board.bans.map { it.id })
    }

    @Test
    fun `heroes that can not be loaded are asked for again`() = runTest {
        problem = IllegalStateException("The hero list is damaged.")
        val draft = open()
        assertEquals("The hero list is damaged.", assertIs<DraftUiState.Error>(draft.uiState.value).message)
        problem = null
        draft.retry()
        assertEquals("First Ban Phase", draft.ready.phase)
    }
}
