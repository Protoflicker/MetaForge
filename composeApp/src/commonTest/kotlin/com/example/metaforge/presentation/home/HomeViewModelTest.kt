package com.example.metaforge.presentation.home

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.draftRepository
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.presentation.screens.home.Figures
import com.example.metaforge.presentation.screens.home.HomeViewModel
import com.example.metaforge.presentation.screens.home.LastDraft
import com.example.metaforge.rates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlin.test.assertTrue

/** Unit tests for [HomeViewModel]: the heroes on the map, the date of the figures and the draft in progress. */
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val drafts = draftRepository()
    private var problem: Exception? = null
    private val prefs = DraftPreferences(MemoryDataStore())
    private val service = HeroMetaService(
        jsonLoader = { problem?.let { throw it }; metaJson(metaHero(1, "Miya"), metaHero(2, "Bruno"), metaHero(3, "Atlas", lane = "Roam"), metaHero(4, "Dori", lane = "Mid Lane")) },
        rankDataLoader = { mapOf(rates(1, win = 0.50, pick = 0.03), rates(2, win = 0.56), rates(3, win = 0.49, ban = 0.8)) }
    )

    private fun home() = HomeViewModel(service, drafts, prefs, HeroSnapshotSource { """{"at":1000}""" })
    private val HomeViewModel.ready get() = assertIs<Figures.Ready>(uiState.value.figures)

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
        assertNull(home.uiState.value.draft, "nobody drafted on this phone yet")

        drafts.startDraft(DraftPlan())
        assertEquals(LastDraft(DraftPlan(), banned = 0, picked = 0, isComplete = false), home.uiState.value.draft)
        assertFalse(home.uiState.value.draft!!.isRunning)

        val ling = Hero(id = 84, name = "Ling", lane = HeroLane.JUNGLE)
        drafts.step { it.put(DraftPlace.Ban(true, 0), ling) }
        assertTrue(home.uiState.value.draft!!.isRunning)
    }

    @Test
    fun `a finished draft makes room for the next one`() = runTest {
        val home = home()
        drafts.startDraft(DraftPlan())
        drafts.step { it.copy(bansClosed = true).put(DraftPlace.Pick(true, 0), Hero(id = 84, name = "Ling", lane = HeroLane.JUNGLE)) }
        drafts.step { state -> state.pass(state.waves().flatten()) }
        assertEquals(LastDraft(DraftPlan(), banned = 0, picked = 1, isComplete = true), home.uiState.value.draft)
        assertFalse(home.uiState.value.draft!!.isRunning)
    }

    @Test
    fun `the way into a draft is there when the heroes can not be loaded`() = runTest {
        problem = IllegalStateException("The heroes are gone.")
        drafts.startDraft(DraftPlan())
        val home = home()
        assertEquals("The heroes are gone.", assertIs<Figures.Error>(home.uiState.value.figures).message)
        assertEquals("Mythic", home.uiState.value.draft?.plan?.rank)

        problem = null
        home.retry()
        assertEquals("Atlas", home.ready.mostBanned?.name)
    }
}
