package com.example.metaforge.presentation.screens.draft_arena

import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.usecase.DraftResult
import com.example.metaforge.domain.usecase.Suggestion

/** Whose hero comes next, seen from the player. */
enum class Turn {
    BANS,
    /** The own pick. */
    OWN,
    /** The own team picks, and nobody said yet which place is the player's. */
    MAYBE_OWN,
    TEAM,
    ENEMY,
    OVER
}

/** What the button at the lower right does. It is always there, only its word changes. */
enum class Way(val label: String) { TO_PICKS("To picks"), SKIP("Skip"), CLEAR("Clear"), NEW_DRAFT("New draft") }

sealed interface DraftUiState {
    data object Loading : DraftUiState
    data class Ready(
        val plan: DraftPlan,
        val board: DraftState,
        val turn: Turn,
        /** Whose turn it is, and the one thing to do now. */
        val title: String,
        val hint: String,
        /** The place the next hero goes to, null when there is none. */
        val target: DraftPlace?,
        /** The board shows the bans and not the picks. */
        val showsBans: Boolean,
        val way: Way,
        /** The lanes that are lit; none stands for all of them. */
        val lanes: Set<HeroLane> = emptySet(),
        val suggestions: List<Suggestion> = emptyList(),
        /** What the own team still lacks. */
        val needs: String? = null,
        /** The heroes most likely to come now, to save a search. */
        val often: List<HeroMetaEntry> = emptyList(),
        /** What the lane or the search leaves of all heroes, from A to Z. */
        val listed: List<HeroMetaEntry> = emptyList(),
        val query: String = "",
        val taken: Set<Int> = emptySet(),
        val canUndo: Boolean = false,
        /** The back gesture has something to let go of before it leaves the draft. */
        val canLetGo: Boolean = false,
        val heroes: Map<Int, HeroMetaEntry> = emptyMap(),
        /** Only when the draft is over. */
        val result: DraftResult? = null
    ) : DraftUiState {
        /** The filled place that was tapped: the next hero replaces this one. */
        val changing: Hero? get() = target?.let(board::heroAt)
        /**
         * Changes with every turn and not within it. The list goes back to its top then, and a search is over.
         * The own team's picks count one by one: the next one may be the player's and begins with the suggestions.
         */
        val moment: String get() {
            val left = board.turn()
            val wave = if (showsBans) -1 else board.waves().indexOfFirst { it.containsAll(left) }
            return "$turn ${changing?.id} $wave ${if (turn == Turn.OWN || turn == Turn.MAYBE_OWN) left.size else ""}"
        }
    }
    data class Error(val message: String) : DraftUiState
}
