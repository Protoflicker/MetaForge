package com.example.metaforge.domain.model

import com.example.metaforge.domain.model.DraftPlace.Pick
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Unit tests for [DraftPlan]: what can be said before a draft and what the next one takes over. */
class DraftPlanTest {

    @Test
    fun `every rank has its number of bans`() {
        assertEquals(listOf("Epic" to 3, "Legend" to 4, "Mythic" to 5), DraftPlan.Ranks.map { it to DraftPlan().withRank(it).banCount })
    }

    @Test
    fun `alone another place and another lane replace the first one`() {
        val plan = DraftPlan().withSeat(1).withSeat(4).withLane(HeroLane.MID_LANE).withLane(HeroLane.ROAM)
        assertEquals(setOf(4) to setOf(HeroLane.ROAM), plan.seats to plan.lanes)
        assertTrue(plan.isReady)
        assertFalse(plan.withSeat(4).isReady)
        assertEquals(emptySet(), plan.withLane(null).lanes)
    }

    @Test
    fun `friends have as many places as they are and the oldest one goes`() {
        val duo = DraftPlan(party = Party.DUO).withSeat(3).withSeat(0)
        assertTrue(duo.isReady)
        assertEquals(setOf(0, 2), duo.withSeat(2).seats)
        assertFalse(duo.withParty(Party.TRIO).isReady)
        assertEquals(setOf(0), duo.withParty(Party.SOLO).seats)
    }

    @Test
    fun `a squad has the whole team and nothing to choose`() {
        val squad = DraftPlan().withSeat(2).withLane(HeroLane.ROAM).withParty(Party.SQUAD)
        assertTrue(squad.isReady)
        assertEquals(squad, squad.withSeat(1).withLane(HeroLane.ROAM))
        assertFalse(squad.isOwn(Pick(true, 1)))
        assertTrue(squad.again().isReady)
        assertEquals(DraftPlan(), squad.withParty(Party.SOLO))
    }

    @Test
    fun `the next draft keeps rank, party and lanes and deals the places again`() {
        val plan = DraftPlan("Legend", Party.DUO, isFirstPick = false, seats = setOf(3, 1), lanes = setOf(HeroLane.ROAM))
        assertEquals(DraftPlan("Legend", Party.DUO, lanes = setOf(HeroLane.ROAM)), plan.again())
        assertEquals(4, plan.again().banCount)
    }

    @Test
    fun `every place knows its turn`() {
        assertEquals(listOf(1, 4, 5, 8, 9), (0..4).map { DraftState().turnOf(Pick(true, it)) })
        assertEquals(listOf(2, 3, 6, 7, 10), (0..4).map { DraftState(isUserFirstPick = false).turnOf(Pick(true, it)) })
    }
}
