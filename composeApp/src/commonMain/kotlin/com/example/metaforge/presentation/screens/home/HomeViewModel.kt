package com.example.metaforge.presentation.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.repository.DraftRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    private val heroMetaService: HeroMetaService,
    private val draftRepository: DraftRepository,
    private val prefs: DraftPreferences,
    private val snapshot: HeroSnapshotSource
) : ViewModel() {
    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val attempt = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            combine(prefs.getStatsScope(), heroMetaService.version, prefs.getLastFetchedAt(), attempt) { scope, _, at, _ -> scope to at }
                .collectLatest { (scope, at) -> load(scope, at) }
        }
        viewModelScope.launch {
            draftRepository.getDraft().collect { (plan, state, _, isStarted) ->
                val draft = if (isStarted) LastDraft(plan, state.bans.size, state.picked.size, state.isComplete) else null
                _uiState.update { it.copy(draft = draft) }
            }
        }
    }

    fun retry() {
        _uiState.update { it.copy(figures = Figures.Loading) }
        attempt.update { it + 1 }
    }

    private suspend fun load(scope: StatsScope, updatedAt: Long?) {
        try {
            val heroes = heroMetaService.getAllHeroes(scope)
            val rated = heroes.filter { it.isRated }
            val figures = Figures.Ready(
                scope = scope,
                bestByLane = bestByLane(rated),
                mostBanned = rated.maxByOrNull { it.banRate ?: 0f },
                mostWins = rated.maxByOrNull { it.winRate ?: 0f },
                mostPicked = rated.maxByOrNull { it.pickRate ?: 0f },
                updatedAt = updatedAt ?: snapshot.load().at
            )
            _uiState.update { it.copy(figures = figures) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.update { if (it.figures is Figures.Ready) it else it.copy(figures = Figures.Error(e.message ?: "The heroes could not be loaded.")) }
        }
    }

    /** [heroes] are sorted strongest first. */
    private fun bestByLane(heroes: List<HeroMetaEntry>): Map<HeroLane, HeroMetaEntry> =
        HeroLane.entries.mapNotNull { lane -> heroes.firstOrNull { it.lanes.firstOrNull() == lane }?.let { lane to it } }.toMap()
}
