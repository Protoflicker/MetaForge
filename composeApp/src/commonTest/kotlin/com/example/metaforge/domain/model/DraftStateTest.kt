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

    @Test
    fun `bans go on until both teams have theirs`() {
        listOf(3, 4, 5).forEach { perTeam ->
            var state = DraftState(banCountPerSide = perTeam)
            repeat(perTeam * 2) { i ->
                assertTrue(state.isBanPhase, "ban ${i + 1} of ${perTeam * 2}")
                state = state.put(Ban(state.bans.size), hero(i + 1))
            }
            assertFalse(state.isBanPhase)
            assertEquals(state, state.put(Ban(state.bans.size), hero(99)), "there is no room for one more")
        }
    }

    @Test
    fun `a ban can be changed and cleared`() {
        val state = DraftState().put(Ban(0), hero(1)).put(Ban(1), hero(2)).put(Ban(2), hero(3))
        assertEquals(listOf(1, 9, 3), state.put(Ban(1), hero(9)).bans.map { it.id })
        assertEquals(listOf(1, 3), state.clear(Ban(1)).bans.map { it.id })
    }

    @Test
    fun `fewer bans per team drop nobody`() {
        val eight = (1..8).fold(DraftState()) { state, id -> state.put(Ban(state.bans.size), hero(id)) }
        assertTrue(eight.isBanPhase)
        val epic = eight.copy(banCountPerSide = 3)
        assertFalse(epic.isBanPhase)
        assertEquals(8, epic.bans.size)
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
        assertEquals(listOf(1, 4, 10), listOf(own(1), own(2), enemy(5)).map(open::order))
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
        assertFalse(state.isTurnLate())

        var next = state
        val rest = buildList { while (next.turn().isNotEmpty()) { val place = next.turn().first(); add(place to next.isTurnLate()); next = next.put(place, hero(10 + size)) } }
        assertEquals(listOf(own(3), enemy(3), enemy(4), own(4), own(5), enemy(5), own(1), enemy(1), enemy(2)), rest.map { it.first })
        assertEquals(listOf(own(1), enemy(1), enemy(2)), rest.filter { it.second }.map { it.first }, "these were left out before")
    }

    @Test
    fun `the other team can pick at any time`() {
        val state = open.put(own(1), hero(1))
        assertEquals(enemy(1), state.turn().first())
        assertEquals(own(2), state.nextOf(isAlly = true))
        assertEquals(enemy(1), state.nextOf(isAlly = false))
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
        assertEquals(enemy(1), state.nextOf(isAlly = false))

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
        val state = DraftState().put(Ban(0), hero(1)).copy(bansClosed = true).put(own(1), hero(2))
        assertEquals(state, state.put(enemy(1), hero(1)), "a banned hero can't be picked")
        assertEquals(state, state.put(enemy(1), hero(2)), "a picked hero can't be picked again")
        assertEquals(setOf(1, 2), state.taken())
        assertEquals(setOf(1), state.taken(changing = own(1)), "its own place can have it back")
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
