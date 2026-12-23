package com.example.metaforge.domain.repository

import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface DraftRepository {
    fun getDraftState(): Flow<DraftState>
    fun getAllHeroes(): Flow<List<Hero>>
    suspend fun syncHeroes()
    suspend fun pickHero(slotIndex: Int, isAlly: Boolean, hero: Hero?)
    suspend fun banHero(slotIndex: Int, isAlly: Boolean, hero: Hero?)
    suspend fun clearDraft()
    suspend fun setFirstPick(isFirstPick: Boolean)
    suspend fun setBanCountPerSide(count: Int)

    /** Moves on to the picks although some bans are open (true), or back to the bans (false). */
    suspend fun setBansClosed(closed: Boolean) {}

    /** The plan of the draft in progress, null when there is none. */
    fun getPlan(): Flow<DraftPlan?> = flowOf(null)

    /** Starts an empty draft with this plan. */
    suspend fun startDraft(plan: DraftPlan) {}

    /** Changes the plan and keeps the board: another lane or pick position in the middle of a draft. */
    suspend fun updatePlan(plan: DraftPlan) {}
}
