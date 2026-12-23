package com.example.metaforge.presentation.heroselect

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.core.connectivity.ConnectivityObserver
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.domain.model.HeroMatchups
import com.example.metaforge.domain.model.HeroPartners
import com.example.metaforge.domain.model.HeroProfile
import com.example.metaforge.domain.model.HeroRankData
import com.example.metaforge.domain.model.MeasuredGain
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.model.TrendPoint
import com.example.metaforge.domain.repository.HeroStatsRepository
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.presentation.screens.heroselect.HeroInfoViewModel
import com.example.metaforge.presentation.screens.heroselect.Relation
import com.example.metaforge.rates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Unit tests for [HeroInfoViewModel]: the page stands on the stored list and does without whatever can't be had. */
@OptIn(ExperimentalCoroutinesApi::class)
class HeroInfoViewModelTest {

    /** Answers after [delayMs], or not at all while [problem] is set. */
    private class FakeStats : HeroStatsRepository {
        var delayMs = 0L
        var problem: Exception? = null
        var ranks: (StatsScope) -> Map<Int, HeroRankData> = { mapOf(rates(1, win = 0.5)) }

        private suspend fun <T> answer(value: T): T { delay(delayMs); problem?.let { throw it }; return value }

        override suspend fun getRankData(scope: StatsScope) = ranks(scope)
        override suspend fun refresh(scope: StatsScope, maxAgeMs: Long) = false
        override suspend fun getMatchups(heroId: Int, scope: StatsScope) =
            answer(HeroMatchups(beats = listOf(MeasuredGain(3, 0.05)), losesTo = listOf(MeasuredGain(2, -0.04))))
        override suspend fun getPartners(heroId: Int, scope: StatsScope) = answer(HeroPartners(good = emptyList(), bad = emptyList()))
        override suspend fun getTrend(heroId: Int, scope: StatsScope) =
            answer(listOf(TrendPoint("2026-11-22", 0.5f, 0.01f, 0.1f), TrendPoint("2026-11-23", 0.51f, 0.01f, 0.1f)))
        override suspend fun getProfile(heroId: Int) = answer(HeroProfile("art.png", "Moonlight Archer"))
    }

    private val stats = FakeStats()
    private val prefs = DraftPreferences(MemoryDataStore())
    private val online = MutableStateFlow(true)
    private val service = HeroMetaService(
        jsonLoader = { metaJson(metaHero(1, "Miya", losesTo = listOf(3), worksWith = listOf(2)), metaHero(2, "Ling"), metaHero(3, "Atlas"), metaHero(4, "Dori")) },
        rankDataLoader = { scope -> if (scope.rank == RankTier.GLORY) throw IllegalStateException("No figures for Glory") else stats.ranks(scope) }
    )

    private fun page(heroId: Int = 1) =
        HeroInfoViewModel(service, stats, prefs, object : ConnectivityObserver { override val isConnected = online }).apply { load(heroId) }

    private fun List<Relation>.names() = map { it.hero.name to it.gain }

    @BeforeTest
    fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }

    @AfterTest
    fun tearDown() { Dispatchers.resetMain() }

    // ─── The page itself ─────────────────────────────────────────────────────

    @Test
    fun `hero shows before the service has answered`() = runTest {
        stats.delayMs = 60_000
        stats.ranks = { mapOf(rates(2, win = 0.6), rates(1, win = 0.5)) }
        val state = page().uiState.value
        assertEquals("Miya", state.hero?.name)
        // Heroes without figures don't count for the place.
        assertEquals(1 to 2, state.place to state.total)
        assertTrue(state.isTrendLoading && state.profile == null)
    }

    @Test
    fun `everything the service knows is added`() = runTest {
        val page = page()
        advanceUntilIdle()
        val state = page.uiState.value
        assertEquals("Moonlight Archer", state.profile?.story)
        assertEquals(2, state.trend.size)
        assertEquals(RankTier.entries - RankTier.MYTHIC, state.otherRanks.keys.sorted())
        assertEquals(listOf("Atlas" to 0.05f), state.relations?.beats?.names())
    }

    @Test
    fun `page stands without the service`() = runTest {
        stats.problem = IllegalStateException("down")
        online.value = false
        val page = page()
        advanceUntilIdle()
        val state = page.uiState.value
        assertEquals("Miya", state.hero?.name)
        assertFalse(state.isTrendLoading || state.isOnline)
        assertTrue(state.trend.isEmpty())
        // What the hero list knows: Atlas is listed as a counter, nobody measured it.
        assertEquals(listOf("Atlas" to null), state.relations?.losesTo?.names())
    }

    @Test
    fun `an unknown hero is said to be unknown`() = runTest {
        val state = page(heroId = 999).uiState.value
        assertNull(state.hero)
        assertEquals("This hero is not in the list.", state.message)
    }

    // ─── Match-ups ───────────────────────────────────────────────────────────

    @Test
    fun `listed match-ups fill in while the measured ones take their time`() = runTest {
        stats.delayMs = 10_000
        val page = page()
        assertNull(page.uiState.value.relations, "nothing is shown that is replaced a moment later")
        advanceTimeBy(3_000)
        assertEquals(listOf("Atlas" to null), page.uiState.value.relations?.losesTo?.names())
        advanceTimeBy(10_000)
        assertEquals(listOf("Ling" to -0.04f), page.uiState.value.relations?.losesTo?.names())
    }

    @Test
    fun `team-mates nobody measured come from the hero list`() = runTest {
        val page = page()
        advanceUntilIdle()
        assertEquals(listOf("Ling" to null), page.uiState.value.relations?.worksWith?.names())
    }

    // ─── Other ranks ─────────────────────────────────────────────────────────

    @Test
    fun `another rank is remembered for the other screens`() = runTest {
        val page = page()
        page.showRank(RankTier.EPIC)
        advanceUntilIdle()
        assertEquals(RankTier.EPIC, page.uiState.value.scope.rank)
        assertEquals(RankTier.EPIC, prefs.getStatsScope().first().rank)
    }

    @Test
    fun `a rank without figures says so and changes nothing`() = runTest {
        val page = page()
        page.showRank(RankTier.GLORY)
        advanceUntilIdle()
        assertEquals("No figures for Glory", page.uiState.value.notice)
        assertEquals(RankTier.MYTHIC, page.uiState.value.scope.rank)
        assertEquals(RankTier.MYTHIC, prefs.getStatsScope().first().rank)
    }
}
