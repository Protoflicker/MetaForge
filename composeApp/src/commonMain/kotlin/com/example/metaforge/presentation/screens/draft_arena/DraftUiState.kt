package com.example.metaforge.presentation.screens.draft_arena

import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry

data class HeroSuggestion(
    val hero: HeroMetaEntry,
    val totalScore: Int,
    val tierScore: Int,
    val counterBonus: Int,
    val weaknessPenalty: Int,
    val synergyBonus: Int,
    val reasons: List<String>,
    val warnings: List<String>,
    /** The enemy picks it beats. */
    val beats: List<Hero> = emptyList(),
    /** The enemy picks it loses to. */
    val losesTo: List<Hero> = emptyList(),
    /** The own picks it works well with. */
    val worksWith: List<Hero> = emptyList()
)

/**
 * A labelled bucket of pick suggestions. One group per preferred lane in
 * Solo/Duo/Trio mode, one per missing-lane ally slot in Squad mode.
 */
data class PickSuggestionGroup(
    val label: String,
    val lane: HeroLane?,
    val suggestions: List<HeroSuggestion>,
    /** Ally slot this group's recommendations fill when clicked. Null = no active target. */
    val targetSlotIndex: Int? = null
)

/** One place on the board. */
data class DraftSlot(val isBan: Boolean, val isAlly: Boolean, val index: Int)

fun DraftState.heroAt(slot: DraftSlot): Hero? = when {
    slot.isBan && slot.isAlly -> allyBans
    slot.isBan -> enemyBans
    slot.isAlly -> allySlots
    else -> enemySlots
}.getOrNull(slot.index)

/** How one of the own five stands against the enemy's five once the draft is over. */
data class Verdict(val hero: HeroMetaEntry, val beats: List<Hero>, val losesTo: List<Hero>)

sealed interface DraftUiState {
    data object Loading : DraftUiState
    data class Ready(
        val draftState: DraftState,
        val isUserTurn: Boolean = false,
        val banSuggestions: List<HeroSuggestion> = emptyList(),
        val pickSuggestionGroups: List<PickSuggestionGroup> = emptyList(),
        val turnMessage: String = "",
        val currentPickPositions: Set<Int> = emptySet(),
        val currentLanes: Set<HeroLane> = emptySet(),
        val partySize: Int = 1,
        /** Where the next hero goes, null when the draft is complete. */
        val target: DraftSlot? = null,
        /** A filled place that was tapped. */
        val selected: DraftSlot? = null,
        val showsAllHeroes: Boolean = false,
        val canUndo: Boolean = false,
        /** Every hero by id, for tiers and portraits on the board. */
        val heroes: Map<Int, HeroMetaEntry> = emptyMap(),
        /** Only when the draft is complete. */
        val verdicts: List<Verdict> = emptyList()
    ) : DraftUiState {
        val isSquad: Boolean get() = partySize >= 5
        /** The own places in the team, 0..4. */
        val ownSlots: Set<Int> get() = if (isSquad) (0..4).toSet() else currentPickPositions.map { it - 1 }.toSet()
        val hasSuggestions: Boolean get() = banSuggestions.isNotEmpty() || pickSuggestionGroups.any { it.targetSlotIndex != null }
    }
    data class Error(val message: String) : DraftUiState
}
