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
    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val attempt = MutableStateFlow(0)
    private var draft: RunningDraft? = null

    init {
        viewModelScope.launch {
            combine(prefs.getStatsScope(), heroMetaService.version, prefs.getLastFetchedAt(), attempt) { scope, _, at, _ -> scope to at }
                .collectLatest { (scope, at) -> load(scope, at) }
        }
        viewModelScope.launch {
            combine(draftRepository.getPlan(), draftRepository.getDraftState()) { plan, state ->
                if (plan == null || state.isEmpty) null else RunningDraft(plan, state.allyCount + state.enemyCount, state.isComplete)
            }.collect { running ->
                draft = running
                _uiState.update { if (it is HomeUiState.Ready) it.copy(draft = running) else it }
            }
        }
    }

    fun retry() = attempt.update { it + 1 }

    private suspend fun load(scope: StatsScope, updatedAt: Long?) {
        try {
            val heroes = heroMetaService.getAllHeroes(scope)
            val rated = heroes.filter { it.isRated }
            _uiState.value = HomeUiState.Ready(
                scope = scope,
                bestByLane = bestByLane(rated),
                mostBanned = rated.maxByOrNull { it.banRate ?: 0f },
                mostWins = rated.maxByOrNull { it.winRate ?: 0f },
                mostPicked = rated.maxByOrNull { it.pickRate ?: 0f },
                updatedAt = updatedAt ?: snapshot.load().at,
                draft = draft
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (_uiState.value !is HomeUiState.Ready) _uiState.value = HomeUiState.Error(e.message ?: "Failed to load the heroes")
        }
    }

    /** [heroes] are sorted strongest first. */
    private fun bestByLane(heroes: List<HeroMetaEntry>): Map<HeroLane, HeroMetaEntry> =
        HeroLane.entries.mapNotNull { lane -> heroes.firstOrNull { it.lanes.firstOrNull() == lane }?.let { lane to it } }.toMap()
}
