package com.example.metaforge.data.repository

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.remote.api.StatisticsUnavailable
import com.example.metaforge.domain.model.MeasuredGain
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.serviceAnswering
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Unit tests for [HeroStatsRepositoryImpl]. The snapshot that ships with the app says 40 %,
 * the service says whatever [answer] holds: the figure alone tells where it came from.
 */
class HeroStatsRepositoryTest {

    private val mythic = StatsScope(RankTier.MYTHIC)
    private val glory = StatsScope(RankTier.GLORY)

    private val prefs = DraftPreferences(MemoryDataStore())
    private val asked = mutableListOf<String>()
    private var answer = rankList(0.55)
    private val stats = HeroStatsRepositoryImpl(
        serviceAnswering(asked) { respond(answer) }, prefs,
        HeroSnapshotSource { """{"at":1,"ranks":{"mythic:7":{"at":1,"rows":[{"id":1,"win":0.4,"pick":0.01,"ban":0.0}]}}}""" }
    )

    private fun rankList(win: Double) =
        """{"data":{"records":[{"data":{"main_heroid":1,"main_hero_win_rate":$win,"main_hero_appearance_rate":0.02,"main_hero_ban_rate":0.3}}]}}"""

    private suspend fun winRate(scope: StatsScope) = stats.getRankData(scope).getValue(1).winRate

    // ─── Where figures come from ─────────────────────────────────────────────

    @Test
    fun `first start shows what came with the app and asks nobody`() = runTest {
        assertEquals(0.4, winRate(mythic))
        assertTrue(asked.isEmpty())
    }

    @Test
    fun `stored figures win over the ones that came with the app`() = runTest {
        assertTrue(stats.refresh(mythic))
        assertEquals(0.55, winRate(mythic))
        assertEquals(1, asked.size)
    }

    @Test
    fun `a rank that did not come with the app is fetched and kept`() = runTest {
        assertEquals(0.55, winRate(glory))
        assertEquals(0.55, winRate(glory))
        assertEquals(1, asked.size, "the second look must come from the stored copy")
    }

    // ─── Refreshing ──────────────────────────────────────────────────────────

    @Test
    fun `young figures are not asked for again`() = runTest {
        stats.refresh(mythic)
        assertFalse(stats.refresh(mythic, maxAgeMs = 60_000))
        assertEquals(1, asked.size)
    }

    @Test
    fun `an empty answer never replaces good figures`() = runTest {
        stats.refresh(mythic)
        answer = """{"data":{"records":[]}}"""

        assertFailsWith<StatisticsUnavailable> { stats.refresh(mythic) }

        assertEquals(0.55, winRate(mythic))
    }

    @Test
    fun `a damaged copy counts as none`() = runTest {
        prefs.saveRankTable(mythic, "{not json")
        assertEquals(0.4, winRate(mythic))
    }

    // ─── Single heroes ───────────────────────────────────────────────────────

    @Test
    fun `match-ups come strongest first on both sides and are asked for once`() = runTest {
        answer = """{"data":{"records":[{"data":{"main_heroid":1,
            "sub_hero":[{"heroid":7,"increase_win_rate":0.05},{"heroid":8,"increase_win_rate":0.03}],
            "sub_hero_last":[{"heroid":4,"increase_win_rate":-0.02},{"heroid":5,"increase_win_rate":-0.06},{"heroid":6}]}}]}}"""

        val matchups = stats.getMatchups(1, mythic)
        stats.getMatchups(1, mythic)

        assertEquals(listOf(MeasuredGain(7, 0.05), MeasuredGain(8, 0.03)), matchups.beats)
        assertEquals(listOf(MeasuredGain(5, -0.06), MeasuredGain(4, -0.02)), matchups.losesTo)
        assertEquals(1, asked.size)
    }

    @Test
    fun `days of a curve are put in order`() = runTest {
        answer = """{"data":{"records":[{"data":{"win_rate":[
            {"date":"2026-11-23","win_rate":0.52,"app_rate":0.01,"ban_rate":0.2},
            {"date":"2026-11-22","win_rate":0.51,"app_rate":0.01,"ban_rate":0.1},
            {"date":"2026-11-24"}]}}]}}"""
        val days = stats.getTrend(1, mythic)
        assertEquals(listOf("2026-11-22", "2026-11-23"), days.map { it.date })
        assertEquals(0.1f, days.first().banRate)
    }
}
