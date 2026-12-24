package com.example.metaforge.presentation.hero_encyclopedia

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.model.TimePeriod
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.presentation.screens.hero_encyclopedia.HeroSort
import com.example.metaforge.presentation.screens.hero_encyclopedia.TierListUiState
import com.example.metaforge.presentation.screens.hero_encyclopedia.TierListViewModel
import com.example.metaforge.rates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Unit tests for [TierListViewModel]: orders, lanes and switching between ranks. */
@OptIn(ExperimentalCoroutinesApi::class)
class TierListViewModelTest {

    private val prefs = DraftPreferences(MemoryDataStore())
    private var problem: Exception? = null
    private val service = HeroMetaService(
        jsonLoader = {
            problem?.let { throw it }
            metaJson(metaHero(1, "Miya"), metaHero(2, "Ling", lane = "Jungle"), metaHero(3, "Atlas", lane = "Roam"), metaHero(4, "Dori", lane = "Roam"))
        },
        rankDataLoader = { scope ->
            if (scope.rank == RankTier.GLORY) throw IllegalStateException("Can't reach the statistics service.")
            // Ling is banned most, Miya wins most, Atlas is picked most, nobody has figures for Dori.
            mapOf(rates(1, win = 0.55, pick = 0.01), rates(2, win = 0.50, pick = 0.02, ban = 0.9), rates(3, win = 0.48, pick = 0.05, ban = 0.1))
        }
    )

    private val TierListViewModel.ready get() = assertIs<TierListUiState.Ready>(uiState.value)
    private val TierListViewModel.names get() = ready.filteredHeroes.map { it.name }

    @BeforeTest
    fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }

    @AfterTest
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `every order counts what it is named after`() = runTest {
        val list = TierListViewModel(service, prefs)
        assertEquals(listOf("Ling", "Atlas", "Miya", "Dori"), list.names)
        assertEquals("Miya", list.apply { sortBy(HeroSort.WIN_RATE) }.names.first())
        assertEquals("Ling", list.apply { sortBy(HeroSort.BAN_RATE) }.names.first())
        assertEquals("Atlas", list.apply { sortBy(HeroSort.PICK_RATE) }.names.first())
        assertFalse("Dori" in list.names, "a hero without figures has no place in a ranking")
    }

    @Test
    fun `lane and order work together`() = runTest {
        val list = TierListViewModel(service, prefs).apply { filterByLane(HeroLane.ROAM) }
        assertEquals(listOf("Atlas", "Dori"), list.names)
        assertEquals(listOf("Atlas"), list.apply { sortBy(HeroSort.WIN_RATE) }.names)
        assertEquals(3, list.apply { filterByLane(HeroLane.ROAM) }.names.size, "the same lane again shows everyone")
    }

    @Test
    fun `the search looks in every lane and leaves the list alone`() = runTest {
        val list = TierListViewModel(service, prefs).apply { filterByLane(HeroLane.ROAM); search("lign") }
        assertEquals(listOf("Ling"), list.ready.found.map { it.name })
        assertEquals(listOf("Atlas", "Dori"), list.names)
        assertEquals(emptyList(), list.apply { search(" ") }.ready.found)
    }

    @Test
    fun `another rank and period are remembered`() = runTest {
        val wanted = StatsScope(RankTier.LEGEND, TimePeriod.LAST_30_DAYS)
        val list = TierListViewModel(service, prefs).apply { showScope(wanted) }
        assertEquals(wanted, list.ready.scope)
        assertFalse(list.ready.isUpdating)
        assertEquals(wanted, prefs.getStatsScope().first())
    }

    @Test
    fun `a rank that can not be loaded keeps the list and says why`() = runTest {
        val list = TierListViewModel(service, prefs).apply { showScope(StatsScope(RankTier.GLORY)) }
        assertEquals(4, list.names.size)
        assertEquals(RankTier.MYTHIC, list.ready.scope.rank)
        assertEquals("Can't reach the statistics service.", list.ready.notice)

        // Back to the rank on screen: the message has done its job.
        list.showScope(StatsScope(RankTier.MYTHIC))
        assertNull(list.ready.notice)
    }

    @Test
    fun `trying again after a failure loads the list`() = runTest {
        problem = IllegalStateException("The hero list is damaged")
        val list = TierListViewModel(service, prefs)
        assertEquals("The hero list is damaged", assertIs<TierListUiState.Error>(list.uiState.value).message)
        problem = null
        list.retry()
        assertEquals(4, list.names.size)
    }
}
