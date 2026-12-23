package com.example.metaforge.presentation.home

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.presentation.screens.home.HomeUiState
import com.example.metaforge.presentation.screens.home.HomeViewModel
import com.example.metaforge.presentation.screens.home.RunningDraft
import com.example.metaforge.rates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

/** Unit tests for [HomeViewModel]: the heroes on the map, the date of the figures and the draft in progress. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private class FakeDraftRepository : DraftRepository {
        val state = MutableStateFlow(DraftState())
        val plan = MutableStateFlow<DraftPlan?>(null)
        override fun getDraftState(): Flow<DraftState> = state
        override fun getPlan(): Flow<DraftPlan?> = plan
        override fun getAllHeroes(): Flow<List<Hero>> = flowOf(emptyList())
        override suspend fun syncHeroes() {}
        override suspend fun pickHero(slotIndex: Int, isAlly: Boolean, hero: Hero?) {}
        override suspend fun banHero(slotIndex: Int, isAlly: Boolean, hero: Hero?) {}
        override suspend fun clearDraft() {}
        override suspend fun setFirstPick(isFirstPick: Boolean) {}
        override suspend fun setBanCountPerSide(count: Int) {}
    }

    private val drafts = FakeDraftRepository()
    private val prefs = DraftPreferences(MemoryDataStore())
    private val service = HeroMetaService(
        jsonLoader = { metaJson(metaHero(1, "Miya"), metaHero(2, "Bruno"), metaHero(3, "Atlas", lane = "Roam"), metaHero(4, "Dori", lane = "Mid Lane")) },
        rankDataLoader = { mapOf(rates(1, win = 0.50, pick = 0.03), rates(2, win = 0.56), rates(3, win = 0.49, ban = 0.8)) }
    )

    private fun home() = HomeViewModel(service, drafts, prefs, HeroSnapshotSource { """{"at":1000}""" })
    private val HomeViewModel.ready get() = assertIs<HomeUiState.Ready>(uiState.value)

    @BeforeTest
    fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }

    @AfterTest
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `strongest hero of every lane stands on the map`() = runTest {
        val home = home().ready
        // Nobody measured Dori, so the middle lane stays empty.
        assertEquals(mapOf(HeroLane.GOLD_LANE to "Bruno", HeroLane.ROAM to "Atlas"), home.bestByLane.mapValues { it.value.name })
        assertEquals(listOf("Atlas", "Bruno", "Miya"), listOf(home.mostBanned, home.mostWins, home.mostPicked).map { it?.name })
    }

    @Test
    fun `figures that came with the app carry their own date`() = runTest {
        val home = home()
        assertEquals(1000L, home.ready.updatedAt)
        prefs.saveLastFetchedAt(2000L)
        assertEquals(2000L, home.ready.updatedAt)
    }

    @Test
    fun `a draft in progress can be continued and an empty one is not offered`() = runTest {
        val home = home()
        drafts.plan.value = DraftPlan(rank = "Epic")
        assertNull(home.ready.draft)

        val ling = Hero(id = 84, name = "Ling", lane = HeroLane.JUNGLE)
        drafts.state.value = DraftState().pickAlly(0, ling)
        assertEquals(RunningDraft(DraftPlan(rank = "Epic"), picked = 1, isComplete = false), home.ready.draft)

        drafts.state.value = DraftState()
        assertNull(home.ready.draft)
    }
}
