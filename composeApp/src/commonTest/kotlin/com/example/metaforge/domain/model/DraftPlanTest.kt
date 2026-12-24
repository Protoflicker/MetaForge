package com.example.metaforge.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Unit tests for [DraftPlan]: ranks, parties, and the places and lanes that go with them. */
class DraftPlanTest {

    @Test
    fun `every rank has its number of bans`() {
        assertEquals(listOf("Epic" to 3, "Legend" to 4, "Mythic" to 5), DraftPlan.Ranks.map { it to DraftPlan().withRank(it).banCount })
    }

    @Test
    fun `alone a new place or lane replaces the old one`() {
        val plan = DraftPlan().withPlace(2).withPlace(4).withLane(HeroLane.ROAM).withLane(HeroLane.GOLD_LANE)
        assertEquals(setOf(4) to setOf(HeroLane.GOLD_LANE), plan.picks to plan.lanes)
        assertEquals(setOf(3), plan.ownSlots)
        assertEquals(emptySet(), plan.withPlace(4).picks, "the same place again gives it back")
    }

    @Test
    fun `friends have as many places as they are`() {
        val duo = DraftPlan().withParty(2).withPlace(1)
        assertTrue(duo.isPlaceOpen, "one of the two is missing")
        assertEquals(setOf(1, 5), duo.withPlace(5).picks)
        assertFalse(duo.withPlace(5).isPlaceOpen)
        assertEquals(setOf(5, 3), duo.withPlace(5).withPlace(3).picks, "the oldest makes room")
    }

    @Test
    fun `a smaller party gives up what it has too many of`() {
        val trio = DraftPlan(partySize = 3, picks = setOf(1, 3, 5), lanes = setOf(HeroLane.ROAM, HeroLane.JUNGLE))
        assertEquals(setOf(1) to setOf(HeroLane.ROAM), trio.withParty(1).let { it.picks to it.lanes })
    }

    @Test
    fun `five friends own every place`() {
        val squad = DraftPlan(picks = setOf(2), lanes = setOf(HeroLane.ROAM)).withParty(5)
        assertTrue(squad.isSquad && !squad.isPlaceOpen)
        assertEquals((0..4).toSet(), squad.ownSlots)
        assertEquals(emptySet(), squad.lanes)
    }
}
