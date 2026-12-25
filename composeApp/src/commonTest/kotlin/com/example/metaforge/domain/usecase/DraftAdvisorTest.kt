package com.example.metaforge.domain.usecase

import com.example.metaforge.data.local.toHero
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroLane.EXP_LANE
import com.example.metaforge.domain.model.HeroLane.GOLD_LANE
import com.example.metaforge.domain.model.HeroLane.JUNGLE
import com.example.metaforge.domain.model.HeroLane.MID_LANE
import com.example.metaforge.domain.model.HeroLane.ROAM
import com.example.metaforge.domain.model.HeroMatchupEntry
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroTier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Unit tests for [DraftAdvisor]: whom it names, and the words it finds for it. The figures here are made up. */
class DraftAdvisorTest {

    private fun hero(
        id: Int, name: String, tier: HeroTier, role: String, vararg lanes: HeroLane, win: Double? = 0.5, ban: Double = 0.01,
        beats: Map<Int, Double?> = emptyMap(), losesTo: List<Int> = emptyList(), worksWith: List<Int> = emptyList()
    ) = HeroMetaEntry(
        id = id, name = name, heroClass = role, lanes = lanes.toList(), speciality = emptyList(), portraitUrl = "", tier = tier,
        overallScore = 100f - id, winRate = win?.toFloat(), pickRate = 0.01f, banRate = win?.let { ban.toFloat() },
        strongAgainst = beats.map { (other, gain) -> HeroMatchupEntry(other, "", HeroTier.B, gain?.toFloat()) },
        weakAgainst = losesTo.map { HeroMatchupEntry(it, "", HeroTier.B) }, synergies = worksWith.map { HeroMatchupEntry(it, "", HeroTier.B) }
    )

    /** Strongest first, like the app's own list. */
    private val heroes = listOf(
        hero(1, "Fanny", HeroTier.SS, "Assassin", JUNGLE, win = 0.52, ban = 0.64),
        hero(2, "Khufra", HeroTier.S, "Tank", ROAM, win = 0.50, ban = 0.05, beats = mapOf(1 to 0.04)),
        hero(3, "Bruno", HeroTier.S, "Marksman", GOLD_LANE, win = 0.53, ban = 0.30),
        hero(4, "Kagura", HeroTier.A, "Mage", MID_LANE, win = 0.49, beats = mapOf(3 to null)),
        hero(5, "Karrie", HeroTier.A, "Marksman", GOLD_LANE, win = 0.51, ban = 0.25, worksWith = listOf(2)),
        hero(6, "Terizla", HeroTier.A, "Fighter", EXP_LANE, win = 0.51),
        hero(7, "Miya", HeroTier.B, "Marksman", GOLD_LANE, win = 0.47, losesTo = listOf(1)),
        hero(8, "Layla", HeroTier.B, "Marksman", GOLD_LANE, win = 0.48),
        hero(9, "Lapu-Lapu", HeroTier.B, "Fighter", EXP_LANE, MID_LANE, JUNGLE, win = 0.50),
        hero(10, "Estes", HeroTier.C, "Support", ROAM, win = 0.45),
        hero(11, "Dori", HeroTier.D, "Marksman", GOLD_LANE, win = null)
    )
    private val advisor = DraftAdvisor(heroes, "Mythic")
    private fun hero(name: String) = heroes.first { it.name == name }.toHero()

    private fun board(own: List<String> = emptyList(), enemy: List<String> = emptyList(), bans: List<String> = emptyList()): DraftState {
        var state = DraftState(bansClosed = true)
        bans.forEachIndexed { i, name -> state = state.put(Ban(true, i), hero(name)) }
        own.forEachIndexed { i, name -> state = state.put(Pick(true, i), hero(name)) }
        enemy.forEachIndexed { i, name -> state = state.put(Pick(false, i), hero(name)) }
        return state
    }

    /** The first [count] heroes for the own team's next place, with what the app says about each. */
    private fun best(board: DraftState, lane: HeroLane? = null, count: Int = 3, place: Pick = Pick(true, board.allyCount)): List<Suggestion> =
        advisor.picks(board, place, setOfNotNull(lane)).take(count).map { advisor.about(it, board, place, setOfNotNull(lane)) }

    private fun about(name: String, board: DraftState, lane: HeroLane? = null) =
        advisor.about(heroes.first { it.name == name }, board, Pick(true, board.allyCount), setOfNotNull(lane))

    private fun List<Suggestion>.words() = map { it.hero.name to it.reason }

    // ─── Bans ────────────────────────────────────────────────────────────────

    @Test
    fun `the strongest free heroes are named for a ban`() {
        val own = Ban(true, 0)
        assertEquals(
            listOf("Fanny" to "Banned in 64% of Mythic matches", "Khufra" to "Wins 50% of its Mythic matches", "Bruno" to "Banned in 30% of Mythic matches"),
            advisor.bans(DraftState(), own).take(3).map { advisor.about(it, DraftState(), own) }.words()
        )
        val board = board(bans = listOf("Fanny", "Khufra"))
        assertEquals(listOf("Bruno", "Kagura", "Karrie"), advisor.bans(board, Ban(true, 2)).take(3).map { it.name })
        assertTrue(advisor.bans(board, own).none { !it.isRated })
    }

    @Test
    fun `the enemy probably bans what everybody bans and picks what everybody picks`() {
        val board = board(bans = listOf("Fanny"))
        assertEquals(listOf("Fanny", "Bruno", "Karrie"), advisor.bans(board, Ban(false, 0)).take(3).map { it.name }, "it does not see the own bans")
        assertTrue(advisor.expected(board, Pick(false, 0)).none { it.name == "Fanny" || !it.isRated })
    }

    // ─── Picks ───────────────────────────────────────────────────────────────

    @Test
    fun `an answer to the enemy comes first`() {
        val best = best(board(enemy = listOf("Fanny"))).first()
        assertEquals("Khufra" to "Strong against Fanny", best.hero.name to best.reason)
        assertNull(best.warning)
    }

    @Test
    fun `a weakness is said too`() {
        val board = board(enemy = listOf("Fanny", "Kagura"))
        assertEquals("Weak against Kagura", about("Bruno", board).warning)
        assertEquals(setOf("Bruno", "Karrie", "Layla"), best(board, GOLD_LANE).map { it.hero.name }.toSet(), "Miya loses to Fanny")
    }

    @Test
    fun `an enemy hero is looked at from the other side`() {
        val board = board(own = listOf("Miya", "Khufra"))
        val fanny = advisor.about(heroes.first(), board, Pick(false, 0))
        assertEquals("Strong against your Miya" to "Weak against your Khufra", fanny.reason to fanny.warning)
    }

    @Test
    fun `what the team lacks is a reason`() {
        assertEquals("Khufra" to "Your team has no tank yet", best(board(own = listOf("Fanny", "Kagura")), ROAM).words().first())
        assertEquals("Strong against Bruno", best(board(listOf("Fanny", "Khufra"), listOf("Bruno")), MID_LANE).first().reason)
    }

    @Test
    fun `partners are named`() {
        assertEquals("Works well with Khufra", about("Karrie", board(own = listOf("Khufra")), GOLD_LANE).reason)
    }

    @Test
    fun `heroes of the lane come before all others`() {
        val names = advisor.picks(board(), Pick(true, 0), setOf(GOLD_LANE)).map { it.name }
        assertEquals(setOf("Bruno", "Karrie", "Miya", "Layla", "Dori"), names.take(5).toSet())
        assertEquals(heroes.size, names.size, "nobody is hidden")
    }

    @Test
    fun `without a lane the open ones of the team count`() {
        val names = best(board(own = listOf("Fanny", "Khufra", "Bruno"))).map { it.hero.name }
        assertEquals(setOf("Kagura", "Terizla", "Lapu-Lapu"), names.toSet(), "only Exp and Mid have nobody")
    }

    @Test
    fun `changing a pick looks at the team without it`() {
        val board = board(own = listOf("Bruno"), enemy = listOf("Fanny"))
        assertEquals("Bruno", best(board, GOLD_LANE, place = Pick(true, 0)).first().hero.name)
        assertEquals("Karrie", best(board, GOLD_LANE).first().hero.name)
    }

    // ─── The end ─────────────────────────────────────────────────────────────

    private val strong = listOf("Fanny", "Khufra", "Bruno", "Kagura", "Terizla")
    private val weak = listOf("Karrie", "Miya", "Layla", "Lapu-Lapu", "Estes")

    @Test
    fun `the better draft is named with its reasons`() {
        val result = assertNotNull(advisor.result(board(own = strong, enemy = weak)))
        assertEquals(Better.YOURS, result.better)
        assertEquals(
            listOf(
                "One of your heroes is strong against theirs, none of theirs against yours.",
                "In Mythic your heroes win 51.0% of their matches, theirs 48.2%.",
                "The enemy has no tank and no mage, and nobody for Jungle or Mid."
            ),
            result.reasons
        )
        assertNull(result.threat)
        assertEquals(listOf("Fanny" to listOf("Miya")), result.own.filter { it.beats.isNotEmpty() }.map { v -> v.hero.name to v.beats.map { it.name } })
    }

    @Test
    fun `the enemy to watch out for is named`() {
        val result = assertNotNull(advisor.result(board(own = weak, enemy = strong)))
        assertEquals(Better.THEIRS, result.better)
        assertEquals("Fanny" to listOf("Miya"), result.threat?.let { t -> t.hero.name to t.against.map { it.name } })
        assertTrue(result.reasons.first().startsWith("One of their heroes is strong against yours"))
    }

    @Test
    fun `close drafts are even and gaps are admitted`() {
        val result = assertNotNull(advisor.result(board(own = listOf("Karrie"), enemy = listOf("Terizla"))))
        assertEquals(Better.EVEN, result.better)
        assertEquals("No hero here is known to be strong against another.", result.reasons.first())
        assertEquals("Eight picks are missing, so this is a rough view.", result.reasons.last())
        assertNull(advisor.result(board(own = strong)), "one team alone can't be compared")
    }

    @Test
    fun `a hero without figures is no reason to guess`() {
        val result = assertNotNull(advisor.result(board(own = listOf("Dori"), enemy = listOf("Bruno"))))
        assertTrue(result.reasons.none { "Mythic" in it })
    }
}
