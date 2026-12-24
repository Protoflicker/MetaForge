package com.example.metaforge.presentation.draft_arena

import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.presentation.screens.draft_arena.Turn
import com.example.metaforge.presentation.screens.draft_arena.draftWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Unit tests for [draftWords]: the sentence on top of the draft. */
class DraftWordsTest {

    private fun hero(id: Int) = Hero(id = id, name = "Hero $id", lane = HeroLane.JUNGLE)

    @Test
    fun `there is a short sentence for everything that can happen`() {
        val plans = listOf(DraftPlan(), DraftPlan(picks = setOf(3)), DraftPlan(picks = setOf(1), isFirstPick = false), DraftPlan(partySize = 5))
        for (plan in plans) {
            var state = DraftState(isUserFirstPick = plan.isFirstPick)
            repeat(20) { step ->
                val target = if (state.isBanPhase) Ban(state.bans.size) else state.turn().first()
                for (turn in Turn.entries) for (place in listOf(target, Pick(true, 4), Pick(false, 4), null)) {
                    val (title, hint) = draftWords(plan, state, turn, place, showsBans = turn == Turn.BANS, result = null)
                    assertTrue(title.length in 4..24, "\"$title\" fits in one line")
                    assertTrue(hint.length in 20..64, "\"$hint\" is read at a glance")
                    assertTrue(hint.last() in ".!?" && '\u2014' !in hint, hint)
                }
                state = state.put(target, hero(step + 1))
            }
        }
    }

    @Test
    fun `the number counts down with the heroes of a turn`() {
        val state = DraftState(bansClosed = true).put(Pick(true, 0), hero(1))
        fun title(state: DraftState) = draftWords(DraftPlan(), state, Turn.ENEMY, state.turn().first(), showsBans = false, result = null).title
        assertEquals("Enemy picks 2", title(state))
        assertEquals("Enemy picks", title(state.put(Pick(false, 0), hero(2))))
    }

    @Test
    fun `all bans are in`() {
        val full = (1..6).fold(DraftState(banCountPerSide = 3)) { state, id -> state.put(Ban(id - 1), hero(id)) }
        val words = draftWords(DraftPlan("Epic"), full, Turn.BANS, target = null, showsBans = true, result = null)
        assertEquals("Bans: 6 of 6" to "All of them are in. Tap one to change it.", words.title to words.hint)
    }
}
