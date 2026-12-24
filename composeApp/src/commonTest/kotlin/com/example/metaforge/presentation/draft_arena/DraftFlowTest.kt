package com.example.metaforge.presentation.draft_arena

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.draftRepository
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.presentation.screens.draft_arena.DraftUiState
import com.example.metaforge.presentation.screens.draft_arena.DraftViewModel
import com.example.metaforge.presentation.screens.draft_arena.Turn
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
import kotlin.test.assertNotEquals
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
    private var clock = 0L

    /** The app, opened on the same phone. A second passes between two taps. */
    private fun open(pause: Long = 1000): DraftViewModel {
        val service = HeroMetaService(jsonLoader = { problem?.let { throw it }; metaJson(*heroes.toTypedArray()) }, rankDataLoader = { figures })
        return DraftViewModel(draftRepository(store), service) { clock += pause; clock }
    }

    private val DraftViewModel.ready get() = assertIs<DraftUiState.Ready>(uiState.value)
    private fun DraftViewModel.tap(vararg ids: Int) = ids.forEach { choose(ready.heroes.getValue(it), suggestion = false) }
    private fun DraftViewModel.toPicks() { while (ready.way == Way.TO_PICKS) goOn() }
    private val DraftUiState.Ready.allies get() = board.allySlots.map { it?.id }
    private val DraftUiState.Ready.enemies get() = board.enemySlots.map { it?.id }

    @BeforeTest
    fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }

    @AfterTest
    fun tearDown() { Dispatchers.resetMain() }

    // ─── Whole drafts ────────────────────────────────────────────────────────

    @Test
    fun `a whole draft in every rank with one tap per hero and all the way back`() = runTest {
        for (rank in DraftPlan.Ranks) for (isFirst in listOf(true, false)) {
            val draft = open().apply { startOver(); changePlan { it.withRank(rank).copy(isFirstPick = isFirst) } }
            val start = draft.ready
            val bans = DraftPlan.bansIn(rank) * 2
            val said = mutableListOf(start.title)
            repeat(bans + 10) { i ->
                draft.tap(i + 1)
                said += draft.ready.title
            }

            val picks = listOf("Your team picks", "Enemy picks 2", "Enemy picks", "Your team picks 2", "Your team picks").let { blue ->
                val red = blue.map { if ("Enemy" in it) it.replace("Enemy picks", "Your team picks") else it.replace("Your team picks", "Enemy picks") }
                if (isFirst) blue + blue.drop(1).take(2) + blue.drop(3).take(2) + red.first() else red + red.drop(1).take(2) + red.drop(3).take(2) + blue.first()
            }
            assertEquals(listOf("Bans") + (1 until bans).map { "Bans: $it of $bans" } + picks, said.dropLast(1), "$rank, own team first: $isFirst")
            assertEquals(Turn.OVER to Way.NEW_DRAFT, draft.ready.turn to draft.ready.way)
            assertNull(draft.ready.target)
            assertEquals(3, draft.ready.result?.reasons?.size)

            repeat(bans + 10) {
                assertTrue(draft.ready.canUndo)
                draft.undo()
                said.removeLast()
                assertEquals(said.last(), draft.ready.title)
            }
            assertEquals(start.copy(canUndo = false), draft.ready)
        }
    }

    @Test
    fun `the first suggestions are there without a question`() = runTest {
        val draft = open().ready
        assertEquals(listOf("Hero 1", "Hero 2", "Hero 3"), draft.suggestions.map { it.hero.name })
        assertEquals("Bans" to "Tap every hero that gets banned, by either team.", draft.title to draft.hint)
        assertEquals(DraftPlan("Mythic"), draft.plan)
    }

    @Test
    fun `the screen says what to do at every step`() = runTest {
        val draft = open()
        fun hint() = draft.ready.hint
        draft.tap(1)
        assertEquals("Tap the next banned hero. No more bans? Tap “To picks”.", hint())
        draft.toPicks()
        assertEquals("Tap the hero they take. Enemy picks first? Tap “Enemy”.", hint())
        draft.tap(2)
        assertEquals("Tap the 2 heroes they take.", hint())
        draft.tap(3)
        assertEquals("Tap the hero they take.", hint())
        draft.tap(4)
        assertEquals("Is it you? Take one of these three. If not, tap their hero.", hint())
        draft.sayPlace(3)
        assertEquals("Your pick" to "Take one of these three. Team-mate first? Tap their place.", draft.ready.title to hint())
        draft.tap(5)
        assertEquals("Team-mate picks" to "Tap the hero they take.", draft.ready.title to hint())
        draft.goOn()
        draft.tap(6, 7, 8)
        draft.goOn()
        draft.touch(Pick(true, 0))
        assertEquals("Change Hero 2" to "Tap the right hero, or “Clear” to take Hero 2 out.", draft.ready.title to hint())
        draft.letGo()
        draft.goOn()
        assertEquals("Something wrong? Tap a place to change it.", hint())
    }

    // ─── Whose pick it is ────────────────────────────────────────────────────

    @Test
    fun `taking a suggestion says which place is the player's`() = runTest {
        val draft = open().apply { toPicks(); tap(1, 5, 6) }
        assertEquals(Turn.MAYBE_OWN, draft.ready.turn)
        draft.choose(draft.ready.suggestions.first().hero, suggestion = true)
        assertEquals(setOf(2), draft.ready.plan.picks)
        assertEquals(Turn.TEAM, draft.ready.turn, "the other open place is a team-mate's now")

        draft.undo()
        assertEquals(emptySet(), draft.ready.plan.picks)
        assertEquals(Turn.MAYBE_OWN, draft.ready.turn)
    }

    @Test
    fun `a hero from the list can be anybody's`() = runTest {
        val draft = open().apply { toPicks(); tap(1) }
        assertEquals(emptySet(), draft.ready.plan.picks)
    }

    @Test
    fun `the own place comes before a team-mate's`() = runTest {
        val draft = open().apply { sayPlace(3); toPicks(); tap(1, 2, 3) }
        assertEquals(Turn.OWN to Pick(true, 2), draft.ready.turn to draft.ready.target)
        assertEquals(3, draft.ready.suggestions.size)
        draft.tap(4)
        assertEquals(Turn.TEAM to Pick(true, 1), draft.ready.turn to draft.ready.target)
        assertTrue(draft.ready.suggestions.isEmpty(), "the list has the room when somebody else picks")
    }

    @Test
    fun `five friends get suggestions for every place`() = runTest {
        val draft = open().apply { changePlan { it.withParty(5) }; toPicks() }
        assertEquals("Your team picks" to Turn.OWN, draft.ready.title to draft.ready.turn)
        draft.tap(1, 2, 3)
        assertEquals("Your team picks 2", draft.ready.title)
        assertEquals(3, draft.ready.suggestions.size)
    }

    @Test
    fun `the enemy begins when the player says so`() = runTest {
        val draft = open().apply { toPicks(); touchTeam(isAlly = false) }
        assertFalse(draft.ready.plan.isFirstPick)
        assertEquals(Turn.ENEMY to Pick(false, 0), draft.ready.turn to draft.ready.target)
        draft.touchTeam(isAlly = true)
        assertTrue(draft.ready.plan.isFirstPick)
    }

    // ─── In any order ────────────────────────────────────────────────────────

    @Test
    fun `any place can be filled at any time`() = runTest {
        val draft = open().apply { toPicks(); touch(Pick(false, 3)) }
        assertEquals("Enemy picks" to "Tap the hero for the lit place.", draft.ready.title to draft.ready.hint)
        draft.tap(9)
        assertEquals(listOf(null, null, null, 9, null), draft.ready.enemies)
        // The draft goes on from there. What was left out before it is asked for at the end.
        assertEquals(Pick(false, 2), draft.ready.target)
        draft.tap(1, 2, 3, 4)
        assertEquals(Pick(true, 0), draft.ready.target)
        assertEquals("This was left out before. Tap the hero, or “Skip”.", draft.apply { changePlan { it.withPlace(5) } }.ready.hint)
        draft.tap(5, 6, 7, 8, 10)
        assertEquals(Turn.OVER, draft.ready.turn)
        assertEquals(10, draft.ready.board.picked.size)
    }

    @Test
    fun `the other team can come first`() = runTest {
        val draft = open().apply { toPicks(); tap(1); touchTeam(isAlly = true) }
        assertEquals(Pick(true, 1), draft.ready.target)
        draft.tap(2)
        assertEquals(listOf(1, 2, null, null, null), draft.ready.allies)
    }

    @Test
    fun `the same place again lets go of it`() = runTest {
        val draft = open().apply { toPicks(); touch(Pick(false, 4)) }
        assertTrue(draft.ready.canLetGo)
        draft.touch(Pick(false, 4))
        assertEquals(Pick(true, 0) to false, draft.ready.target to draft.ready.canLetGo)
    }

    // ─── Skipping ────────────────────────────────────────────────────────────

    @Test
    fun `bans can be skipped and looked at again`() = runTest {
        val draft = open().apply { tap(1, 2, 3); goOn() }
        assertFalse(draft.ready.showsBans)
        draft.openBans()
        assertEquals(true to Ban(3), draft.ready.showsBans to draft.ready.target)
        draft.tap(4)
        assertEquals(4 to true, draft.ready.board.bans.size to draft.ready.showsBans)
        assertEquals("To picks", draft.ready.way.label)
        draft.goOn()
        assertEquals(Pick(true, 0), draft.ready.target)
    }

    @Test
    fun `a turn can be skipped and filled in later`() = runTest {
        val draft = open().apply { toPicks(); tap(1); goOn() }
        assertEquals(Pick(true, 1), draft.ready.target)
        draft.touch(Pick(false, 1))
        draft.tap(2)
        assertEquals(listOf(null, 2, null, null, null), draft.ready.enemies)
        repeat(2) { draft.undo() }
        assertEquals(Pick(false, 0), draft.ready.target, "the skip itself is taken back")
    }

    // ─── Changing ────────────────────────────────────────────────────────────

    @Test
    fun `a filled place is changed with one hero`() = runTest {
        val draft = open().apply { toPicks(); tap(1, 2); touch(Pick(true, 0)) }
        assertEquals("Hero 1" to Way.CLEAR, draft.ready.changing?.name to draft.ready.way)
        assertFalse(1 in draft.ready.taken, "the place can keep its hero")
        draft.tap(7)
        assertEquals(7, draft.ready.allies.first())
        assertEquals(Pick(false, 1), draft.ready.target, "and the draft goes on where it was")
        draft.undo()
        assertEquals(1, draft.ready.allies.first())
    }

    @Test
    fun `a filled place is emptied with one tap`() = runTest {
        val draft = open().apply { tap(1, 2, 3); touch(Ban(1)); goOn() }
        assertEquals(listOf(1, 3), draft.ready.board.bans.map { it.id })
        draft.toPicks()
        draft.tap(4)
        draft.touch(Pick(true, 0))
        draft.goOn()
        assertNull(draft.ready.board.allySlots[0])
        draft.undo()
        assertEquals(4, draft.ready.allies.first())
    }

    @Test
    fun `heroes that are gone can not be taken`() = runTest {
        val draft = open().apply { tap(1, 1); toPicks(); tap(1, 2) }
        assertEquals(setOf(1, 2), draft.ready.taken)
        assertEquals(1, draft.ready.board.bans.size)
        assertEquals(2, draft.ready.allies.first())
        assertTrue(draft.ready.listed.any { it.id == 1 }, "they stay in the list, so that nothing in it moves")
    }

    @Test
    fun `two taps in a blink are one`() = runTest {
        val draft = open(pause = 50).apply { tap(1, 2) }
        assertEquals(listOf(1), draft.ready.board.bans.map { it.id })
    }

    // ─── Finding a hero ──────────────────────────────────────────────────────

    @Test
    fun `the enemy's two picks are one go, the own team's are not`() = runTest {
        val draft = open().apply { toPicks() }
        val moments = (1..4).map { draft.tap(it); draft.ready.moment }
        assertEquals(moments[0], moments[1], "a search stays open for the second one")
        assertNotEquals(moments[2], moments[3], "the second one may be the player's and needs the suggestions")
    }

    @Test
    fun `the search is over once the hero is found`() = runTest {
        val draft = open().apply { search("hero 21") }
        assertEquals("Hero 21", draft.ready.listed.first().name, "names that are one letter away follow after it")
        draft.tap(21)
        assertEquals("" to 24, draft.ready.query to draft.ready.listed.size)
    }

    @Test
    fun `a lane chosen on the own turn is remembered`() = runTest {
        val draft = open().apply { sayPlace(1); toPicks(); chooseLane(HeroLane.MID_LANE) }
        assertEquals(setOf(HeroLane.MID_LANE), draft.ready.plan.lanes)
        assertTrue(draft.ready.suggestions.all { HeroLane.MID_LANE in it.hero.lanes })
        draft.tap(5)
        assertEquals(emptySet(), draft.ready.lanes, "the enemy's heroes come from every lane")
        assertEquals(setOf(HeroLane.MID_LANE), open().apply { startOver(); sayPlace(1); toPicks() }.ready.lanes)
    }

    @Test
    fun `a lane chosen for somebody else holds for one hero`() = runTest {
        val draft = open().apply { sayPlace(5); toPicks(); chooseLane(HeroLane.ROAM) }
        assertTrue(draft.ready.listed.isNotEmpty() && draft.ready.listed.all { HeroLane.ROAM in it.lanes })
        assertEquals(emptySet(), draft.ready.plan.lanes)
        draft.tap(7)
        assertEquals(24, draft.ready.listed.size)
    }

    // ─── Leaving, returning, starting again ──────────────────────────────────

    @Test
    fun `leaving the app loses nothing`() = runTest {
        open().apply { changePlan { it.withRank("Epic").withPlace(2) }; tap(1, 2); toPicks(); tap(3); goOn() }
        val back = open()
        assertEquals("Your pick", back.ready.title)
        assertEquals(DraftPlan("Epic", picks = setOf(2)), back.ready.plan)
        assertEquals(listOf(1, 2), back.ready.board.bans.map { it.id })
        repeat(5) { back.undo() }
        assertEquals("Bans" to false, back.ready.title to back.ready.canUndo)
    }

    @Test
    fun `a new draft starts with the same settings`() = runTest {
        val draft = open().apply { changePlan { it.withRank("Epic").withParty(2).withLane(HeroLane.ROAM) }; toPicks(); tap(*(1..10).toList().toIntArray()) }
        assertEquals(Way.NEW_DRAFT, draft.ready.way)
        draft.goOn()
        assertTrue(draft.ready.board.isEmpty)
        assertEquals(DraftPlan("Epic", partySize = 2, lanes = setOf(HeroLane.ROAM)), draft.ready.plan)
    }

    @Test
    fun `changing the rank keeps the board`() = runTest {
        val draft = open().apply { tap(1, 2, 3); changePlan { it.withRank("Epic") } }
        assertEquals("Bans: 3 of 6", draft.ready.title)
    }

    @Test
    fun `heroes that can not be loaded are asked for again`() = runTest {
        problem = IllegalStateException("The hero list is damaged.")
        val draft = open()
        assertEquals("The hero list is damaged.", assertIs<DraftUiState.Error>(draft.uiState.value).message)
        problem = null
        draft.retry()
        assertEquals("Bans", draft.ready.title)
    }
}
