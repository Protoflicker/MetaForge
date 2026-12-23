package com.example.metaforge.data.repository

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.NoDatabase
import com.example.metaforge.clientAnswering
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.MetaForgeDatabaseWrapper
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.remote.HeroMetaFetcher
import com.example.metaforge.data.remote.api.MLBBApiService
import com.example.metaforge.data.remote.api.StatisticsUnavailable
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Unit tests for [DraftRepositoryImpl]: what is still there after the app was closed, and what a sync stores.
 * There is no hero table here, so every sync also shows that figures count without it.
 */
class DraftStorageTest {

    private val store = MemoryDataStore()
    private val prefs = DraftPreferences(store)

    /** A new repository on the same store, like the app after it was closed. */
    private fun open(answer: MockRequestHandler = { respondError(HttpStatusCode.NotFound) }): DraftRepositoryImpl {
        val client = clientAnswering(answer = answer)
        val api = MLBBApiService(client)
        val snapshot = HeroSnapshotSource { "{}" }
        return DraftRepositoryImpl(
            prefs, MetaForgeDatabaseWrapper(NoDatabase), api, HeroStatsRepositoryImpl(api, prefs, snapshot),
            HeroMetaFetcher(client, store, snapshot), snapshot
        )
    }

    private val plan = DraftPlan(rank = "Epic", partySize = 2, picks = setOf(1, 4), isFirstPick = false, lanes = setOf(HeroLane.JUNGLE, HeroLane.ROAM), banCount = 3)
    private val ling = Hero(id = 84, name = "Ling", lane = HeroLane.JUNGLE, role = "Assassin", imageUrl = "ling.png", iconUrl = "ling.png",
        lanes = listOf(HeroLane.JUNGLE, HeroLane.EXP_LANE))
    private val miya = Hero(id = 1, name = "Miya", lane = HeroLane.GOLD_LANE)

    // ─── The draft in progress ───────────────────────────────────────────────

    @Test
    fun `a draft survives closing the app`() = runTest {
        open().apply {
            startDraft(plan)
            banHero(0, isAlly = true, hero = miya)
            setBansClosed(true)
            pickHero(0, isAlly = false, hero = ling)
        }

        val again = open()

        val state = again.getDraftState().first()
        assertEquals(plan, again.getPlan().first())
        assertEquals(ling, state.enemySlots[0])
        assertEquals(miya, state.allyBans[0])
        assertEquals(3, state.banCountPerSide)
        assertTrue(state.bansClosed && !state.isUserFirstPick)
    }

    @Test
    fun `starting a draft clears the board`() = runTest {
        val repository = open().apply { startDraft(plan); banHero(0, isAlly = true, hero = miya) }
        repository.startDraft(plan.copy(rank = "Legend", banCount = 4))
        assertTrue(repository.getDraftState().first().isEmpty)
        assertEquals(4, repository.getDraftState().first().banCountPerSide)
    }

    @Test
    fun `resetting keeps the plan and the side`() = runTest {
        val repository = open().apply { startDraft(plan); setBansClosed(true); pickHero(0, isAlly = false, hero = ling); clearDraft() }
        assertEquals(DraftState(isUserFirstPick = false, banCountPerSide = 3), repository.getDraftState().first())
        assertEquals(plan, repository.getPlan().first())
    }

    @Test
    fun `there is no draft before one was started`() = runTest {
        open().banHero(0, isAlly = true, hero = miya)
        assertNull(open().getPlan().first())
        assertNull(prefs.getLastDraft().first())
    }

    @Test
    fun `a damaged copy is an empty board`() = runTest {
        prefs.saveLastDraft("{\"rank\":")
        assertTrue(open().getDraftState().first().isEmpty)
    }

    // ─── Syncing ─────────────────────────────────────────────────────────────

    @Test
    fun `date of the last update is set when figures arrived`() = runTest {
        open { request ->
            if ("/heroes/rank" in request.url.toString()) respond("""{"data":{"records":[{"data":{"main_heroid":1,"main_hero_win_rate":0.5}}]}}""")
            else respondError(HttpStatusCode.InternalServerError)
        }.syncHeroes()
        assertNotNull(prefs.getLastFetchedAt().first())
    }

    @Test
    fun `date of the last update stays when no figures arrived`() = runTest {
        assertFailsWith<StatisticsUnavailable> { open().syncHeroes() }
        assertNull(prefs.getLastFetchedAt().first())
    }
}
