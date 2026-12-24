package com.example.metaforge.presentation.screens.hero_encyclopedia

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.metaforge.core.util.searchByName
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.StatsScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** @param words what the order and its numbers mean */
enum class HeroSort(val label: String, val words: String) {
    TIER("Strength", "Strongest first. Wins, bans and picks count together."),
    WIN_RATE("Wins", "How many of its matches a hero wins."),
    BAN_RATE("Banned", "In how many matches a hero is banned."),
    PICK_RATE("Picked", "How many of all picks are this hero.")
}

sealed interface TierListUiState {
    data object Loading : TierListUiState
    data class Ready(
        /** Strongest first, heroes without figures at the end. */
        val heroes: List<HeroMetaEntry>,
        val scope: StatsScope = StatsScope(),
        val selectedLane: HeroLane? = null,
        val sort: HeroSort = HeroSort.TIER,
        /** Figures of another rank or period are on their way. */
        val isUpdating: Boolean = false,
        /** Why the last switch did not work, null when it did. */
        val notice: String? = null,
        val query: String = ""
    ) : TierListUiState {
        /** What the search finds, in every lane. */
        val found: List<HeroMetaEntry> by lazy { if (query.isBlank()) emptyList() else heroes.sortedBy { it.name }.searchByName(query) { it.name } }

        val filteredHeroes: List<HeroMetaEntry> = heroes
            .filter { selectedLane == null || selectedLane in it.lanes }
            .let { list ->
                when (sort) {
                    HeroSort.TIER -> list
                    HeroSort.WIN_RATE -> list.filter { it.isRated }.sortedByDescending { it.winRate }
                    HeroSort.BAN_RATE -> list.filter { it.isRated }.sortedByDescending { it.banRate }
                    HeroSort.PICK_RATE -> list.filter { it.isRated }.sortedByDescending { it.pickRate }
                }
            }
    }
    data class Error(val message: String) : TierListUiState
}

class TierListViewModel(
    private val heroMetaService: HeroMetaService,
    private val prefs: DraftPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow<TierListUiState>(TierListUiState.Loading)
    val uiState: StateFlow<TierListUiState> = _uiState.asStateFlow()

    private val attempt = MutableStateFlow(0)
    private var switching: Job? = null

    init {
        viewModelScope.launch {
            combine(prefs.getStatsScope(), heroMetaService.version, attempt) { scope, _, _ -> scope }.collectLatest(::load)
        }
        viewModelScope.launch { quietly { heroMetaService.refresh(prefs.getStatsScope().first()) } }
    }

    private suspend fun load(scope: StatsScope) {
        try {
            val heroes = heroMetaService.getAllHeroes(scope)
            _uiState.update { (it as? TierListUiState.Ready)?.copy(heroes = heroes, scope = scope) ?: TierListUiState.Ready(heroes, scope) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (_uiState.value !is TierListUiState.Ready) _uiState.value = TierListUiState.Error(e.message ?: "The heroes could not be loaded.")
        }
    }

    fun retry() {
        _uiState.value = TierListUiState.Loading
        attempt.update { it + 1 }
    }

    /** Shows one lane; the same lane again shows all of them. */
    fun filterByLane(lane: HeroLane?) = change { it.copy(selectedLane = if (it.selectedLane == lane) null else lane) }

    fun search(query: String) = change { it.copy(query = query) }

    fun sortBy(sort: HeroSort) = change { it.copy(sort = sort) }

    /**
     * Switches to another rank or period. The figures on screen stay until the new ones are there,
     * and when they can't be had nothing changes but [TierListUiState.Ready.notice].
     */
    fun showScope(scope: StatsScope) {
        val shown = (_uiState.value as? TierListUiState.Ready)?.scope ?: return
        switching?.cancel()
        if (scope == shown) return change { it.copy(isUpdating = false, notice = null) }
        switching = viewModelScope.launch {
            change { it.copy(isUpdating = true, notice = null) }
            try {
                heroMetaService.getAllHeroes(scope)
                prefs.saveStatsScope(scope)
                quietly { heroMetaService.refresh(scope) }
                change { it.copy(isUpdating = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                change { it.copy(isUpdating = false, notice = e.message ?: "These figures could not be loaded.") }
            }
        }
    }

    private fun change(step: (TierListUiState.Ready) -> TierListUiState.Ready) =
        _uiState.update { if (it is TierListUiState.Ready) step(it) else it }

    /** For newer figures one would like to have but can do without. */
    private suspend fun quietly(step: suspend () -> Unit) {
        try { step() } catch (e: CancellationException) { throw e } catch (_: Exception) { }
    }
}
