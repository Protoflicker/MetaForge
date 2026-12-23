package com.example.metaforge.presentation.screens.hero_select

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.repository.DraftRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Finds a hero by lane or name while a draft is running. */
class HeroSelectViewModel(
    private val draftRepository: DraftRepository,
    private val heroMetaService: HeroMetaService
) : ViewModel() {

    private data class Filter(val lane: HeroLane? = null, val query: String = "")

    private val filter = MutableStateFlow(Filter())
    private val _uiState = MutableStateFlow<HeroSelectUiState>(HeroSelectUiState.Loading)
    val uiState: StateFlow<HeroSelectUiState> = _uiState.asStateFlow()

    private var loading: Job? = null
    private var scope: StatsScope? = null

    /** @param rank the rank whose tiers the portraits show */
    fun load(rank: RankTier) {
        val wanted = StatsScope(rank)
        if (scope == wanted && _uiState.value !is HeroSelectUiState.Error) return
        scope = wanted
        loading?.cancel()
        loading = viewModelScope.launch {
            try {
                combine(draftRepository.getDraftState(), filter, heroMetaService.version) { draft, filter, _ -> draft to filter }
                    .collect { (draft, filter) -> _uiState.value = ready(heroMetaService.getAllHeroes(wanted), draft, filter) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = HeroSelectUiState.Error(e.message ?: "Failed to load heroes")
            }
        }
    }

    private fun ready(heroes: List<HeroMetaEntry>, draft: DraftState, filter: Filter) = HeroSelectUiState.Ready(
        allHeroes = heroes,
        filteredHeroes = applyFilters(heroes, filter.lane, filter.query),
        pickedIds = draft.getAllPickedHeroes().ids(),
        allyBannedIds = draft.allyBans.take(draft.banCountPerSide).filterNotNull().ids(),
        enemyBannedIds = draft.enemyBans.take(draft.banCountPerSide).filterNotNull().ids(),
        selectedLane = filter.lane,
        searchQuery = filter.query
    )

    private fun List<Hero>.ids() = map { it.id }.toSet()

    /** Shows one lane; the same lane again shows all heroes. */
    fun filterByLane(lane: HeroLane?) = filter.update { it.copy(lane = if (it.lane == lane) null else lane) }

    fun onSearchQueryChange(query: String) = filter.update { it.copy(query = query) }

    /** Looks for a name everywhere, not only in the chosen lane. */
    private fun applyFilters(heroes: List<HeroMetaEntry>, lane: HeroLane?, query: String): List<HeroMetaEntry> {
        val wanted = query.plain()
        return when {
            // "mi" means Miya before it means Carmilla.
            wanted.isNotEmpty() -> heroes.filter { wanted in it.name.plain() }.sortedByDescending { it.name.plain().startsWith(wanted) }
            lane != null -> heroes.filter { lane in it.lanes }
            else -> heroes
        }
    }

    /** "Yi Sun-shin" is found by "sunshin" and "Chang'e" by "change". */
    private fun String.plain() = lowercase().filter { it.isLetterOrDigit() }
}
