package com.example.metaforge.presentation.screens.draft_arena

import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.usecase.Better
import com.example.metaforge.domain.usecase.DraftResult
import com.example.metaforge.domain.usecase.Suggestion
import com.example.metaforge.ui.theme.MFColors
import com.example.metaforge.ui.theme.TeamColors

/** The tabs above the heroes. All but the first are the ones of the game, in its order. */
enum class HeroTab(val label: String, val lane: HeroLane? = null) {
    BEST("Best"), ALL("All"),
    EXP("EXP", HeroLane.EXP_LANE), GOLD("Gold", HeroLane.GOLD_LANE), MID("Mid", HeroLane.MID_LANE),
    ROAM("Roam", HeroLane.ROAM), JUNGLE("Jungle", HeroLane.JUNGLE)
}

/** What the small button beside the large one does. */
enum class Way(val label: String) { TO_PICKS("To picks"), SKIP("Skip"), CLEAR("Clear") }

sealed interface DraftUiState {
    data object Loading : DraftUiState
    data class Ready(
        val plan: DraftPlan,
        val board: DraftState,
        /** The card or ban the next hero goes to. Null when the draft is over. */
        val target: DraftPlace?,
        val tab: HeroTab = HeroTab.BEST,
        /** What the tab or the search shows. */
        val listed: List<HeroMetaEntry> = emptyList(),
        /** The heroes in [listed] that get a star. */
        val starred: Set<Int> = emptySet(),
        /** The hero that was tapped and not confirmed yet. */
        val preview: Suggestion? = null,
        val query: String = "",
        val taken: Set<Int> = emptySet(),
        val way: Way? = null,
        val canUndo: Boolean = false,
        /** The back gesture has something to let go of before it leaves the draft. */
        val canLetGo: Boolean = false,
        val heroes: Map<Int, HeroMetaEntry> = emptyMap(),
        /** Only when the draft is over and both teams have a hero. */
        val result: DraftResult? = null
    ) : DraftUiState {
        val isOver: Boolean get() = target == null

        /** The places whose turn it is: the one the next hero goes to, and the team-mate's who picks at the same time. */
        val lit: Set<DraftPlace> get() = when (target) {
            null -> emptySet()
            is Ban -> setOf(target)
            is Pick -> board.turn().let { if (target in it) it.toSet() else setOf(target) }
        }

        fun colors(isAlly: Boolean): TeamColors = MFColors.team(isBlue = plan.isFirstPick == isAlly)

        /** The words the game has at the top. */
        val phase: String get() = when (target) {
            is Ban -> if (board.isSecondRound(target)) "Second Ban Phase" else "First Ban Phase"
            is Pick -> if (target.isAlly) "Ally Team Pick" else "Enemy Team Pick"
            null -> when (result?.better) {
                Better.YOURS -> "Your draft looks better"
                Better.THEIRS -> "Their draft looks better"
                Better.EVEN -> "An even draft"
                null -> "Draft over"
            }
        }

        /** Whose hero comes next, where the game has its clock. */
        val whose: String get() = when (target) {
            is Ban -> "${if (target.isAlly) "Your" else "Enemy"} ban ${target.index + 1} of ${board.banCountPerSide}"
            is Pick -> when {
                !target.isAlly -> "Enemy ${target.index + 1}"
                plan.isOwn(target) -> "Your pick"
                else -> "Player ${target.index + 1}"
            }
            null -> ""
        }

        /** The first tab says what it holds: for the enemy it can only be a guess. */
        fun label(tab: HeroTab): String = if (tab == HeroTab.BEST && target?.isAlly == false) "Likely" else tab.label
    }
    data class Error(val message: String) : DraftUiState
}
