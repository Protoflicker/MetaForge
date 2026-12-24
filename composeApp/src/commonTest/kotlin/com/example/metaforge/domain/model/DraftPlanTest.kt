package com.example.metaforge.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

/** Unit tests for [DraftPlan]: the ranks and what a new draft takes over from the last one. */
class DraftPlanTest {

    @Test
    fun `every rank has its number of bans`() {
        assertEquals(listOf("Epic" to 3, "Legend" to 4, "Mythic" to 5), DraftPlan.Ranks.map { it to DraftPlan().withRank(it).banCount })
    }

    @Test
    fun `the next draft keeps rank and lane and deals the seats again`() {
        val plan = DraftPlan("Legend", seat = 3, isFirstPick = false, lane = HeroLane.ROAM)
        assertEquals(DraftPlan("Legend", lane = HeroLane.ROAM), plan.again())
        assertEquals(4, plan.again().banCount)
    }
}
