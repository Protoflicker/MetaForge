package com.example.metaforge.domain.model

import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Unit tests for [DraftState]: the order of a ranked draft, and what happens when it is entered in another one. */
class DraftStateTest {

    private fun hero(id: Int) = Hero(id = id, name = "Hero $id", lane = HeroLane.JUNGLE)
    private fun own(place: Int) = Pick(isAlly = true, index = place - 1)
    private fun enemy(place: Int) = Pick(isAlly = false, index = place - 1)

    /** The picks are running. */
    private val open = DraftState(bansClosed = true)

    // ─── Bans ────────────────────────────────────────────────────────────────

    /** Fills whatever ban is asked for next. */
    private fun banOrder(perTeam: Int): List<Ban> = buildList {
        var state = DraftState(banCountPerSide = perTeam)
        while (state.isBanPhase) {
            val place = state.nextBan()!!
            add(place)
            state = state.put(place, hero(size))
        }
        assertEquals(perTeam * 2, state.bans.size)
    }

    private fun bans(isAlly: Boolean, vararg index: Int) = index.map { Ban(isAlly, it) }

    @Test
    fun `bans come in two rounds in every rank`() {
        assertEquals(bans(true, 0) + bans(false, 0) + bans(true, 1, 2) + bans(false, 1, 2), banOrder(3))
        assertEquals(bans(true, 0, 1) + bans(false, 0, 1) + bans(true, 2, 3) + bans(false, 2, 3), banOrder(4))
        assertEquals(bans(true, 0, 1, 2) + bans(false, 0, 1, 2) + bans(true, 3, 4) + bans(false, 3, 4), banOrder(5))
        assertEquals(listOf(false, true), bans(true, 2, 3).map(DraftState()::isSecondRound))
    }

    @Test
    fun `a ban that was left out is asked for at the end`() {
        var state = DraftState().put(Ban(false, 1), hero(1))
        assertEquals(Ban(false, 2), state.nextBan())
        repeat(5) { state = state.put(state.nextBan()!!, hero(10 + it)) }
        assertEquals(Ban(true, 0), state.nextBan())
    }

    @Test
    fun `both teams can ban the same hero`() {
        val state = DraftState().put(Ban(true, 0), hero(1)).put(Ban(false, 0), hero(1))
        assertEquals(1 to 1, state.allyBans[0]?.id to state.enemyBans[0]?.id)
        assertEquals(listOf(1), state.bans.map { it.id })
        assertEquals(state, state.put(Ban(true, 1), hero(1)), "but none of them twice")
    }

    @Test
    fun `a ban can be changed and cleared`() {
        val state = DraftState().put(Ban(true, 0), hero(1)).put(Ban(true, 1), hero(2)).put(Ban(true, 2), hero(3))
        assertEquals(listOf(1, 9, 3), state.put(Ban(true, 1), hero(9)).bans.map { it.id })
        assertEquals(listOf(1, 3), state.clear(Ban(true, 1)).bans.map { it.id })
        assertEquals(Ban(false, 0), state.clear(Ban(true, 1)).nextBan(), "the others stay where they are")
    }

    @Test
    fun `bans a lower rank does not have don't count and come back with the higher one`() {
        val eight = (1..8).fold(DraftState()) { state, id -> state.put(state.nextBan()!!, hero(id)) }
        val epic = eight.copy(banCountPerSide = 3)
        assertFalse(epic.isBanPhase)
        assertEquals(6, epic.bans.size)
        assertFalse(7 in epic.taken())
        assertEquals(8, epic.copy(banCountPerSide = 5).bans.size)
        assertEquals(epic, epic.put(Ban(true, 3), hero(50)), "there is no such place")
    }

    @Test
    fun `a pick ends the bans`() {
        val state = DraftState().put(Ban(true, 0), hero(1)).put(own(1), hero(2))
        assertFalse(state.isBanPhase)
        assertEquals(listOf(enemy(1), enemy(2)), state.turn())
    }

    // ─── The order of the picks ──────────────────────────────────────────────

    /** Fills whatever is asked for next and writes down the places. */
    private fun order(start: DraftState): List<Pick> = buildList {
        var state = start
        while (state.turn().isNotEmpty()) {
            val place = state.turn().first()
            add(place)
            state = state.put(place, hero(size))
        }
        assertTrue(state.isComplete)
    }

    @Test
    fun `teams pick one then two each and one at the end`() {
        assertEquals(
            listOf(own(1), enemy(1), enemy(2), own(2), own(3), enemy(3), enemy(4), own(4), own(5), enemy(5)), order(open)
        )
        assertEquals(
            listOf(enemy(1), own(1), own(2), enemy(2), enemy(3), own(3), own(4), enemy(4), enemy(5), own(5)), order(open.copy(isUserFirstPick = false))
        )
    }

    @Test
    fun `nothing is asked while there are bans`() {
        assertEquals(emptyList(), DraftState().turn())
        assertFalse(DraftState().isComplete)
    }

    @Test
    fun `the draft goes on from the last pick and comes back to the gaps`() {
        // The own second pick was entered before anything else.
        val state = open.put(own(2), hero(1))
        assertEquals(listOf(own(3)), state.turn())

        var next = state
        val rest = buildList { while (next.turn().isNotEmpty()) { val place = next.turn().first(); add(place); next = next.put(place, hero(10 + size)) } }
        assertEquals(listOf(own(3), enemy(3), enemy(4), own(4), own(5), enemy(5), own(1), enemy(1), enemy(2)), rest)
    }

    // ─── Skipping ────────────────────────────────────────────────────────────

    @Test
    fun `places that were passed over are not asked for again and can still be filled`() {
        var state = open.put(own(1), hero(1))
        state = state.pass(state.turn())
        assertEquals(listOf(own(2), own(3)), state.turn())
        assertEquals(setOf(enemy(1), enemy(2)), state.passed)

        while (state.turn().isNotEmpty()) state = state.put(state.turn().first(), hero(state.picked.size + 1))
        assertTrue(state.isComplete, "eight picks are enough when two were passed over")

        state = state.put(enemy(1), hero(50))
        assertEquals(50, state.heroAt(enemy(1))?.id)
        assertEquals(setOf(enemy(2)), state.passed)
    }

    @Test
    fun `an empty board is never a finished draft`() {
        assertFalse(open.pass(open.waves().flatten()).isComplete)
    }

    // ─── Changing ────────────────────────────────────────────────────────────

    @Test
    fun `a hero is on the board only once`() {
        val state = DraftState().put(Ban(true, 0), hero(1)).put(own(1), hero(2))
        assertEquals(state, state.put(enemy(1), hero(1)), "a banned hero can't be picked")
        assertEquals(state, state.put(enemy(1), hero(2)), "a picked hero can't be picked again")
        assertEquals(setOf(1, 2), state.taken())
        assertEquals(setOf(1), state.taken(own(1)), "its own place can have it back")
    }

    @Test
    fun `a pick can be changed and cleared`() {
        val state = open.put(own(1), hero(1)).put(enemy(1), hero(2))
        assertEquals(7, state.put(enemy(1), hero(7)).heroAt(enemy(1))?.id)
        val cleared = state.clear(own(1))
        assertNull(cleared.heroAt(own(1)))
        assertEquals(cleared, cleared.clear(own(1)))
    }
}
