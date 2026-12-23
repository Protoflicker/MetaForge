package com.example.metaforge.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Every data source spells the lanes its own way. */
class HeroLaneTest {

    @Test
    fun `all spellings in use are understood`() {
        assertEquals(HeroLane.EXP_LANE, HeroLane.fromText("Exp Lane"))
        assertEquals(HeroLane.GOLD_LANE, HeroLane.fromText("gold lane"))
        assertEquals(HeroLane.MID_LANE, HeroLane.fromText("Mid"))
        assertEquals(HeroLane.JUNGLE, HeroLane.fromText("Jungler"))
        assertEquals(HeroLane.ROAM, HeroLane.fromText("Roaming"))
    }

    @Test
    fun `text that names no lane is none`() {
        assertNull(HeroLane.fromText(""))
        assertNull(HeroLane.fromText("Marksman"))
    }
}
