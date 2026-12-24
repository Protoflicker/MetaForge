package com.example.metaforge.presentation.screens.draft_arena

import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.usecase.Better
import com.example.metaforge.domain.usecase.DraftResult

/** Whose turn it is, and the one thing to do now. */
data class DraftWords(val title: String, val hint: String)

fun draftWords(plan: DraftPlan, state: DraftState, turn: Turn, target: DraftPlace?, showsBans: Boolean, result: DraftResult?): DraftWords {
    val changing = target?.let(state::heroAt)
    if (changing != null) return DraftWords("Change ${changing.name}", "Tap the right hero, or “Clear” to take ${changing.name} out.")

    // Two picks of one team are one turn; what is left of it counts.
    val places = state.turn()
    val isInTurn = target in places
    val open = if (isInTurn) places.size else 1
    val more = if (open > 1) " $open" else ""
    val isStart = !showsBans && state.picked.isEmpty()
    return when (turn) {
        Turn.BANS -> DraftWords(
            if (state.bans.isEmpty()) "Bans" else "Bans: ${state.bans.size} of ${state.banPlaces}",
            when {
                target == null -> "All of them are in. Tap one to change it."
                state.bans.isEmpty() -> "Tap every hero that gets banned, by either team."
                else -> "Tap the next banned hero. No more bans? Tap “To picks”."
            }
        )
        Turn.OWN -> {
            val others = places.count { it.index !in plan.ownSlots }
            DraftWords(
                if (plan.isSquad) "Your team picks$more" else "Your pick",
                when {
                    !isInTurn -> "Take one of these three, or any hero below."
                    isStart -> "Take one of these three. Enemy picks first? Tap “Enemy”."
                    others > 0 -> "Take one of these three. Team-mate first? Tap their place."
                    else -> "Take one of these three, or any hero below."
                }
            )
        }
        Turn.MAYBE_OWN -> DraftWords(
            "Your team picks$more",
            if (isStart) "Tap the hero they take. Enemy picks first? Tap “Enemy”."
            else "Is it you? Take one of these three. If not, tap their hero."
        )
        Turn.TEAM, Turn.ENEMY -> {
            val isEnemy = turn == Turn.ENEMY
            DraftWords(
                (if (isEnemy) "Enemy picks" else "Team-mate picks").let { if (open > 1 && !isEnemy) "Team-mates pick" else it } + more,
                when {
                    !isInTurn -> "Tap the hero for the lit place."
                    state.isTurnLate() -> "This was left out before. Tap the hero, or “Skip”."
                    isStart -> "Tap the hero they take. ${if (isEnemy) "Your team first? Tap “Your team”." else "Enemy first? Tap “Enemy”."}"
                    open > 1 -> "Tap the $open heroes they take."
                    else -> "Tap the hero they take."
                }
            )
        }
        Turn.OVER -> DraftWords(
            when (result?.better) {
                Better.YOURS -> "Your draft looks better"
                Better.THEIRS -> "Their draft looks better"
                Better.EVEN -> "An even draft"
                null -> "Draft over"
            },
            "Something wrong? Tap a place to change it."
        )
    }
}
