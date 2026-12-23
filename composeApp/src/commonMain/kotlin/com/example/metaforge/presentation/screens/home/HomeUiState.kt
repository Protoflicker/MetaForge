package com.example.metaforge.presentation.screens.home

import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.StatsScope

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Ready(
        val scope: StatsScope,
        /** The strongest hero whose main lane this is. */
        val bestByLane: Map<HeroLane, HeroMetaEntry>,
        val mostBanned: HeroMetaEntry?,
        val mostWins: HeroMetaEntry?,
        val mostPicked: HeroMetaEntry?,
        /** Epoch millis of the figures on screen. */
        val updatedAt: Long?,
        /** The draft in progress, null when there is none. */
        val draft: RunningDraft? = null
    ) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

data class RunningDraft(val plan: DraftPlan, val picked: Int, val isComplete: Boolean)
