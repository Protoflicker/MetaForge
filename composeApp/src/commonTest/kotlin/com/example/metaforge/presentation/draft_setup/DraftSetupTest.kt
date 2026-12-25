package com.example.metaforge.presentation.draft_setup

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.Party
import com.example.metaforge.draftRepository
import com.example.metaforge.presentation.screens.draft_setup.DraftSetupViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The page before the draft: what it remembers and when a draft can begin. */
@OptIn(ExperimentalCoroutinesApi::class)
class DraftSetupTest {

    private val drafts = draftRepository(MemoryDataStore())
    private fun open() = DraftSetupViewModel(drafts)
    private val miya = Hero(id = 1, name = "Miya", lane = HeroLane.GOLD_LANE)

    @BeforeTest
    fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }

    @AfterTest
    fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `a draft begins once every place is said`() = runTest {
        var started = 0
        val page = open().apply { change { it.withParty(Party.DUO).withSeat(1) }; start { started++ } }
        assertEquals(0, started)
        page.change { it.withSeat(2).withLane(HeroLane.MID_LANE) }
        page.start { started++ }
        assertEquals(1, started)
        assertEquals(DraftPlan(party = Party.DUO, seats = setOf(1, 2), lanes = setOf(HeroLane.MID_LANE)), drafts.getDraft().first().plan)
    }

    @Test
    fun `the next draft only asks for the place again`() = runTest {
        open().apply { change { it.withRank("Epic").withLane(HeroLane.ROAM).withSeat(4).copy(isFirstPick = false) }; start {} }
        assertEquals(setOf(4), open().plan.value?.seats, "nothing was entered yet")
        drafts.step { it.put(Ban(true, 0), miya) }
        assertEquals(DraftPlan("Epic", lanes = setOf(HeroLane.ROAM)), open().plan.value)
    }

    @Test
    fun `opening the page leaves a running draft alone`() = runTest {
        open().apply { change { it.withSeat(0) }; start {} }
        drafts.step { it.put(Ban(true, 0), miya) }
        open().change { it.withRank("Epic") }
        assertTrue(drafts.getDraft().first().isRunning)
        assertEquals("Mythic", drafts.getDraft().first().plan.rank)
    }
}
