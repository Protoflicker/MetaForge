package com.example.metaforge.presentation.screens.home

import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.StatsScope

/** @param draft what is on the board, so that the main button works before any figures are there */
data class HomeUiState(val draft: LastDraft? = null, val figures: Figures = Figures.Loading)

/** The draft on this phone and the set-up a new one would begin with. */
data class LastDraft(val plan: DraftPlan, val banned: Int, val picked: Int, val isComplete: Boolean) {
    val isRunning: Boolean get() = !isComplete && banned + picked > 0
}

sealed interface Figures {
    data object Loading : Figures
    data class Ready(
        val scope: StatsScope,
        /** The strongest hero whose main lane this is. */
        val bestByLane: Map<HeroLane, HeroMetaEntry>,
        val mostBanned: HeroMetaEntry?,
        val mostWins: HeroMetaEntry?,
        val mostPicked: HeroMetaEntry?,
        /** Epoch millis of the figures on screen. */
        val updatedAt: Long?
    ) : Figures
    data class Error(val message: String) : Figures
}
