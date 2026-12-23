package com.example.metaforge.presentation.screens.draft_setup

import com.example.metaforge.domain.model.HeroLane

data class DraftSetupUiState(
    val rank: String = "Mythic",
    val partySize: Int = 1,
    val isFirstPick: Boolean = true,
    // Default empty — user must consciously pick to avoid landing on a draft
    // they didn't intend. START stays disabled until both sets equal partySize
    // (Squad is exempt — sets stay empty).
    val pickPositions: Set<Int> = emptySet(),
    val preferredLanes: Set<HeroLane> = emptySet()
) {
    val banCountPerSide: Int = when (rank) {
        "Epic" -> 3
        "Legend" -> 4
        else -> 5
    }
    val isSquad: Boolean = partySize >= 5

    private val missingPicks = if (isSquad) 0 else partySize - pickPositions.size
    private val missingLanes = if (isSquad) 0 else partySize - preferredLanes.size
    val canStart: Boolean = missingPicks <= 0 && missingLanes <= 0

    /** Playing alone, another choice replaces the first one, so there is always room. */
    val canAddPick: Boolean = partySize == 1 || missingPicks > 0
    val canAddLane: Boolean = partySize == 1 || missingLanes > 0

    /** What keeps the draft from starting, null when nothing does. */
    val missing: String? = when {
        canStart -> null
        missingPicks > 0 && partySize == 1 -> "choose your pick"
        missingPicks > 0 -> "$missingPicks more ${if (missingPicks == 1) "pick" else "picks"}"
        partySize == 1 -> "choose your lane"
        else -> "$missingLanes more ${if (missingLanes == 1) "lane" else "lanes"}"
    }
}
