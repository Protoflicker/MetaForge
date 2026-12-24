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
    /** False until the first draft was started on this phone. */
    val isStarted: Boolean = false
)

interface DraftRepository {
    fun getDraft(): Flow<Draft>
    fun getAllHeroes(): Flow<List<Hero>>
    suspend fun syncHeroes()

    /** Starts an empty draft with the rank, party and lanes of the last one. [undo] brings the old board back. */
    suspend fun startDraft()

    /** Changes the plan and keeps the board. It is not a step, so [undo] leaves it alone. */
    suspend fun changePlan(change: (DraftPlan) -> DraftPlan)

    /**
     * One step on the board that [undo] takes back.
     *
     * @param plan for a step that also settles something about the plan, such as the own place
     */
    suspend fun step(plan: (DraftPlan) -> DraftPlan = { it }, change: (DraftState) -> DraftState)

    suspend fun undo()
}
