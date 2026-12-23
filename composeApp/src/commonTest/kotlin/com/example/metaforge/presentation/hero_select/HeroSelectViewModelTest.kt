package com.example.metaforge.presentation.hero_select

import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.metaHero
import com.example.metaforge.metaJson
import com.example.metaforge.presentation.screens.hero_select.HeroSelectUiState
import com.example.metaforge.presentation.screens.hero_select.HeroSelectViewModel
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
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Unit tests for [HeroSelectViewModel]: finding a hero while the clock of a draft is running. */
@OptIn(ExperimentalCoroutinesApi::class)
class HeroSelectViewModelTest {

    private class FakeDraftRepository : DraftRepository {
        val state = MutableStateFlow(DraftState())
        override fun getDraftState(): Flow<DraftState> = state
        override fun getAllHeroes(): Flow<List<Hero>> = flowOf(emptyList())
        override suspend fun syncHeroes() {}
        override suspend fun pickHero(slotIndex: Int, isAlly: Boolean, hero: Hero?) {}
        override suspend fun banHero(slotIndex: Int, isAlly: Boolean, hero: Hero?) {}
        override suspend fun clearDraft() {}
        override suspend fun setFirstPick(isFirstPick: Boolean) {}
        override suspend fun setBanCountPerSide(count: Int) {}
    }

    private val repository = FakeDraftRepository()
    private val service = HeroMetaService(
        jsonLoader = {
            metaJson(
                metaHero(1, "Carmilla", lane = "Roam"), metaHero(2, "Miya"), metaHero(3, "Yi Sun-shin", lane = "Jungle"),
                metaHero(4, "Chang'e", lane = "Mid Lane"), metaHero(5, "Mino", lane = "Roam")
            )
        },
        // Carmilla is the strongest, so only the search can put her behind Miya.
        rankDataLoader = { (1..5).associate { rates(it, win = 0.60 - it * 0.02) } }
    )

    private fun picker() = HeroSelectViewModel(repository, service).apply { load(RankTier.MYTHIC) }
    private val HeroSelectViewModel.ready get() = assertIs<HeroSelectUiState.Ready>(uiState.value)
    private val HeroSelectViewModel.names get() = ready.filteredHeroes.map { it.name }

    @BeforeTest
    fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }

    @AfterTest
    fun tearDown() { Dispatchers.resetMain() }

    // ─── Search ──────────────────────────────────────────────────────────────

    @Test
    fun `names that begin with the text come first`() = runTest {
        val picker = picker().apply { onSearchQueryChange("mi") }
        assertEquals(listOf("Miya", "Mino", "Carmilla"), picker.names)
    }

    @Test
    fun `spaces and marks in names need no typing`() = runTest {
        assertEquals(listOf("Yi Sun-shin"), picker().apply { onSearchQueryChange("SunShin") }.names)
        assertEquals(listOf("Chang'e"), picker().apply { onSearchQueryChange("change") }.names)
    }

    @Test
    fun `search looks beyond the chosen lane`() = runTest {
        val picker = picker().apply { filterByLane(HeroLane.ROAM); onSearchQueryChange("yi") }
        assertEquals(listOf("Yi Sun-shin"), picker.names)
        picker.onSearchQueryChange("")
        assertEquals(listOf("Carmilla", "Mino"), picker.names, "the lane counts again without a search")
    }

    // ─── Lanes ───────────────────────────────────────────────────────────────

    @Test
    fun `the same lane again shows everyone`() = runTest {
        val picker = picker().apply { filterByLane(HeroLane.JUNGLE) }
        assertEquals(1, picker.names.size)
        picker.filterByLane(HeroLane.JUNGLE)
        assertEquals(5, picker.names.size)
    }

    // ─── Who is still available ──────────────────────────────────────────────

    @Test
    fun `a banned hero can only be banned again by the other team`() = runTest {
        val picker = picker()
        repository.state.value = DraftState().banAlly(0, Hero(id = 2, name = "Miya", lane = HeroLane.GOLD_LANE))
        val ready = picker.ready
        assertTrue(ready.isOut(heroId = 2, isAlly = true, isBan = true))
        assertFalse(ready.isOut(heroId = 2, isAlly = false, isBan = true))
        assertTrue(ready.isOut(heroId = 2, isAlly = false, isBan = false))
    }

    @Test
    fun `a picked hero is gone for everyone`() = runTest {
        val picker = picker()
        repository.state.value = DraftState().pickEnemy(0, Hero(id = 2, name = "Miya", lane = HeroLane.GOLD_LANE))
        listOf(true, false).forEach { isAlly -> listOf(true, false).forEach { isBan -> assertTrue(picker.ready.isOut(2, isAlly, isBan)) } }
        assertFalse(picker.ready.isOut(3, isAlly = true, isBan = false))
    }
}
