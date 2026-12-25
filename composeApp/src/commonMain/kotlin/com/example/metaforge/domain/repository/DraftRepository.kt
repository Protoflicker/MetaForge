package com.example.metaforge.domain.repository

import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import kotlinx.coroutines.flow.Flow

/** The draft as it is kept on the phone. */
data class Draft(
    val plan: DraftPlan = DraftPlan(),
    val state: DraftState = DraftState(),
    val canUndo: Boolean = false,
    /** False until the first draft was started on this phone. The plan is then the one to begin with. */
    val isStarted: Boolean = false
) {
    /** There is something on the board and something left to do. */
    val isRunning: Boolean get() = isStarted && !state.isEmpty && !state.isComplete
}

interface DraftRepository {
    fun getDraft(): Flow<Draft>
    fun getAllHeroes(): Flow<List<Hero>>
    suspend fun syncHeroes()

    /** Starts an empty draft. If the last one was not over, [undo] brings it back. */
    suspend fun startDraft(plan: DraftPlan)

    /** Changes the plan and keeps the board. It is not a step, so [undo] leaves it alone. */
    suspend fun changePlan(change: (DraftPlan) -> DraftPlan)

    /** One step on the board that [undo] takes back. */
    suspend fun step(change: (DraftState) -> DraftState)

    suspend fun undo()
}
