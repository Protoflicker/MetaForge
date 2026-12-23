package com.example.metaforge.data.local

import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroTier
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.rates
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Unit tests for [HeroMetaRepository]: one hero list out of the community JSON, the measured figures and the roster. */
class HeroMetaRepositoryTest {

    private val miya = metaHero(1, "Miya", losesTo = listOf(2))
    private val ling = metaHero(2, "Ling", lane = "Jungle")
    private val atlas = metaHero(3, "Atlas", lane = "Roam", worksWith = listOf(2))

    // ─── Who is in the list ──────────────────────────────────────────────────

    @Test
    fun `a hero only the statistics service knows is in the list`() {
        val dori = Hero(id = 134, name = "Dori", lane = HeroLane.ROAM, role = "Support", imageUrl = "https://x.com/dori.png")
        val list = HeroMetaRepository.parseAndBuild(metaJson(miya), mapOf(rates(134, win = 0.5)), listOf(dori))

        val found = list.single { it.name == "Dori" }
        assertEquals(listOf(HeroLane.ROAM), found.lanes)
        assertEquals("Support", found.heroClass)
        assertTrue(found.isRated)
    }

    @Test
    fun `lanes and names of the roster win over the older ones`() {
        val moved = Hero(id = 1, name = "Miya", lane = HeroLane.MID_LANE, role = "Marksman")
        val hero = HeroMetaRepository.parseAndBuild(metaJson(miya), roster = listOf(moved)).single()
        assertEquals(listOf(HeroLane.MID_LANE), hero.lanes)
    }

    @Test
    fun `heroes without figures are not rated and come last`() {
        val list = HeroMetaRepository.parseAndBuild(metaJson(miya, ling, atlas), mapOf(rates(3, win = 0.45), rates(2, win = 0.55)))

        assertEquals(listOf("Ling", "Atlas", "Miya"), list.map { it.name })
        assertFalse(list.last().isRated)
        assertNull(list.last().winRate, "nothing may be made up for a hero nobody measured")
    }

    @Test
    fun `placeholder entries of the JSON are no heroes`() {
        val list = HeroMetaRepository.parseAndBuild(metaJson(metaHero(0, "None"), miya))
        assertEquals(listOf("Miya"), list.map { it.name })
    }

    // ─── Tiers ───────────────────────────────────────────────────────────────

    @Test
    fun `tiers are cut by place in the list`() {
        val heroes = (1..20).map { metaHero(it, "Hero $it") }
        val figures = (1..20).associate { rates(it, win = 0.60 - it * 0.01) }

        val tiers = HeroMetaRepository.parseAndBuild(metaJson(*heroes.toTypedArray()), figures).groupingBy { it.tier }.eachCount()

        assertEquals(mapOf(HeroTier.SS to 1, HeroTier.S to 2, HeroTier.A to 4, HeroTier.B to 5, HeroTier.C to 5, HeroTier.D to 3), tiers)
    }

    @Test
    fun `bans weigh nearly as much as wins`() {
        val list = HeroMetaRepository.parseAndBuild(
            metaJson(miya, ling), mapOf(rates(1, win = 0.55, ban = 0.0), rates(2, win = 0.50, ban = 0.6))
        )
        assertEquals("Ling", list.first().name)
    }

    // ─── Match-ups ───────────────────────────────────────────────────────────

    @Test
    fun `measured match-ups come first and carry their gain`() {
        val list = HeroMetaRepository.parseAndBuild(
            metaJson(miya, ling, atlas), mapOf(rates(1, win = 0.5), rates(2, win = 0.5), rates(3, win = 0.5, best = mapOf(1 to 0.04)))
        ).associateBy { it.name }

        // Atlas was measured against Miya, Ling is only listed.
        assertEquals(listOf("Atlas" to -0.04f, "Ling" to null), list.getValue("Miya").weakAgainst.map { it.name to it.gain })
        assertEquals(listOf("Miya" to 0.04f), list.getValue("Atlas").strongAgainst.map { it.name to it.gain })
        assertEquals(listOf("Miya" to null), list.getValue("Ling").strongAgainst.map { it.name to it.gain })
    }

    @Test
    fun `a measurement overrules a list that says the opposite`() {
        // The list says Ling beats Miya, the measurement says Miya beats Ling.
        val list = HeroMetaRepository.parseAndBuild(
            metaJson(miya, ling), mapOf(rates(1, win = 0.5, best = mapOf(2 to 0.03)), rates(2, win = 0.5))
        ).associateBy { it.name }

        assertEquals(listOf("Ling"), list.getValue("Miya").strongAgainst.map { it.name })
        assertTrue(list.getValue("Miya").weakAgainst.isEmpty(), "Ling can't be on both sides")
        assertTrue(list.getValue("Ling").strongAgainst.isEmpty())
    }

    @Test
    fun `team-mates come from the community list`() {
        val hero = HeroMetaRepository.parseAndBuild(metaJson(atlas, ling)).single { it.name == "Atlas" }
        assertEquals(listOf("Ling"), hero.synergies.map { it.name })
    }

    // ─── The copy kept on the phone ──────────────────────────────────────────

    @Test
    fun `trimmed copy builds the same list`() {
        val full = metaJson(miya, ling, atlas).replace(""""speciality":[]""", """"speciality":["Burst"],"lore":"${"long story ".repeat(200)}"""")
        val trimmed = HeroMetaRepository.trim(full)

        assertTrue(trimmed.length < full.length / 5, "still ${trimmed.length} characters")
        assertEquals(HeroMetaRepository.parseAndBuild(full), HeroMetaRepository.parseAndBuild(trimmed))
    }

    @Test
    fun `an empty list never replaces a good copy`() {
        assertFailsWith<IllegalArgumentException> { HeroMetaRepository.trim("""{"data":[]}""") }
    }
}
