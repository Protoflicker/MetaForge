package com.example.metaforge.data.repository

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.remote.api.StatisticsUnavailable
import com.example.metaforge.domain.model.DraftPlace
import com.example.metaforge.domain.model.DraftPlace.Ban
import com.example.metaforge.domain.model.DraftPlace.Pick
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.Party
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.draftRepository
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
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
    private fun open(answer: MockRequestHandler = { respondError(HttpStatusCode.NotFound) }) = draftRepository(store, answer)

    private suspend fun DraftRepositoryImpl.now() = getDraft().first()
    private suspend fun DraftRepositoryImpl.put(place: DraftPlace, hero: Hero) = step { it.put(place, hero) }

    private val ling = Hero(id = 84, name = "Ling", lane = HeroLane.JUNGLE, role = "Assassin", imageUrl = "ling.png", iconUrl = "ling.png",
        lanes = listOf(HeroLane.JUNGLE, HeroLane.EXP_LANE))
    private val miya = Hero(id = 1, name = "Miya", lane = HeroLane.GOLD_LANE)

    // ─── The draft in progress ───────────────────────────────────────────────

    private val epic = DraftPlan("Epic", Party.DUO, isFirstPick = false, seats = setOf(3, 1), lanes = setOf(HeroLane.JUNGLE, HeroLane.ROAM))

    @Test
    fun `a draft survives closing the app with everything that can be taken back`() = runTest {
        open().apply {
            startDraft(epic)
            put(Ban(false, 1), miya)
            step { it.copy(bansClosed = true) }
            step { it.pass(listOf(Pick(false, 0))) }
            put(Pick(true, 1), ling)
        }
        val before = open().now()
        assertEquals(epic, before.plan)
        assertEquals(listOf(3, 1), before.plan.seats.toList(), "the older one goes first when another is said")
        assertEquals(ling, before.state.allySlots[1])
        assertEquals(listOf(null, miya, null, null, null), before.state.enemyBans, "bans keep their place")
        assertEquals(setOf(Pick(false, 0)), before.state.passed)
        assertEquals(3, before.state.banCountPerSide)
        assertFalse(before.state.isUserFirstPick)

        // The app is closed before every single step back.
        repeat(4) { open().undo() }
        val start = open().now()
        assertTrue(start.state.isEmpty && !start.state.bansClosed && start.state.passed.isEmpty())
        assertFalse(start.canUndo)
        assertEquals("Epic", start.plan.rank, "the set-up is no step")
    }

    @Test
    fun `an unfinished draft comes back when a new one was started by mistake`() = runTest {
        val repository = open().apply {
            startDraft(epic)
            put(Ban(true, 0), miya)
            startDraft(DraftPlan(party = Party.SQUAD).again())
        }
        assertTrue(repository.now().state.isEmpty)
        open().apply { undo() }.now().let {
            assertEquals(listOf(miya), it.state.bans)
            assertEquals(epic, it.plan)
            assertEquals(3, it.state.banCountPerSide)
        }
    }

    @Test
    fun `a finished draft is over when the next one begins`() = runTest {
        val repository = open().apply {
            startDraft(DraftPlan())
            step { it.copy(bansClosed = true) }
            put(Pick(true, 0), ling)
            step { state -> state.pass(state.waves().flatten()) }
            assertTrue(now().state.isComplete)
            startDraft(DraftPlan())
        }
        assertFalse(repository.now().canUndo)
    }

    @Test
    fun `the first draft has the rank whose figures the player looks at`() = runTest {
        prefs.saveStatsScope(StatsScope(RankTier.EPIC))
        assertEquals("Epic", open().now().plan.rank)
    }

    @Test
    fun `glory drafts like mythic`() = runTest {
        prefs.saveStatsScope(StatsScope(RankTier.GLORY))
        assertEquals(DraftPlan("Mythic"), open().now().plan)
    }

    @Test
    fun `a draft that version 1 1 saved still opens`() = runTest {
        val hero = { id: Int, name: String -> """{"id":$id,"name":"$name","lanes":["JUNGLE"],"role":"Assassin","picture":"$name.png"}""" }
        prefs.saveLastDraft(
            """{"rank":"Epic","partySize":1,"picks":[3],"isFirstPick":false,"lanes":["JUNGLE"],"banCount":3,"bansClosed":true,
            "ally":[${hero(1, "Miya")},null,null,null,null],"enemy":[${hero(84, "Ling")},null,null,null,null],
            "allyBans":[${hero(5, "Eudora")},null,${hero(6, "Tigreal")},null,null],"enemyBans":[null,${hero(5, "Eudora")},${hero(7, "Akai")},null,null]}"""
        )
        val (plan, state, canUndo) = open().now()
        assertEquals(DraftPlan("Epic", isFirstPick = false, seats = setOf(2), lanes = setOf(HeroLane.JUNGLE)), plan)
        // Both teams had banned Eudora.
        assertEquals(listOf("Eudora", null, "Tigreal", null, null), state.allyBans.map { it?.name })
        assertEquals(listOf(null, "Eudora", "Akai", null, null), state.enemyBans.map { it?.name })
        assertEquals(listOf("Eudora", "Tigreal", "Akai"), state.bans.map { it.name })
        assertEquals(listOf("Miya", "Ling"), state.picked.map { it.name })
        assertEquals("Miya.png", state.allySlots[0]?.imageUrl)
        assertEquals(listOf(Pick(true, 1)), state.turn())
        assertFalse(canUndo)
    }

    @Test
    fun `a draft that version 1 2 saved still opens and can be taken back`() = runTest {
        val hero = { id: Int, name: String -> """{"id":$id,"name":"$name","lanes":["JUNGLE"],"role":"Assassin","picture":"$name.png"}""" }
        prefs.saveLastDraft(
            """{"rank":"Epic","partySize":2,"picks":[1,4],"isFirstPick":true,"lanes":["JUNGLE","ROAM"],"banCount":3,"bansClosed":false,
            "ally":[null,null,null,null,null],"enemy":[null,null,null,null,null],
            "allyBans":[${hero(1, "Miya")},${hero(5, "Eudora")},${hero(6, "Tigreal")},${hero(7, "Akai")},${hero(8, "Franco")}],"enemyBans":[${hero(84, "Ling")}],
            "steps":[{"picks":[0,0,0,0,0,0,0,0,0,0],"bans":[1,5,6,7]},{"picks":[0,0,0,0,0,0,0,0,0,0],"bans":[1,5,6,7,8]}]}"""
        )
        val repository = open()
        val (plan, state, canUndo) = repository.now()
        assertEquals(DraftPlan("Epic", Party.DUO, seats = setOf(0, 3), lanes = setOf(HeroLane.JUNGLE, HeroLane.ROAM)), plan)
        assertEquals(listOf("Miya", "Eudora", "Tigreal", null, null), state.allyBans.map { it?.name })
        assertEquals(listOf("Akai", "Franco", "Ling", null, null), state.enemyBans.map { it?.name })
        assertFalse(state.isBanPhase)
        assertTrue(canUndo)
        repository.undo()
        assertTrue(repository.now().state.isBanPhase)
        assertEquals(listOf("Akai", "Franco", null, null, null), repository.now().state.enemyBans.map { it?.name })
    }

    @Test
    fun `a draft that version 1 3 saved still opens and can be taken back`() = runTest {
        val miya = """{"id":1,"name":"Miya","lanes":["GOLD_LANE"]}"""
        prefs.saveLastDraft(
            """{"rank":"Legend","picks":[],"isFirstPick":true,"lanes":["ROAM"],"banCount":4,"ally":[null,null,null,null,null],"enemy":[null,null,null,null,null],
            "allyBans":[null,null,null,null,null],"enemyBans":[null,null,null,null,null],"earlier":[$miya],
            "steps":[{"picks":[0,0,0,0,0,0,0,0,0,0],"bans":[1,0,0,0,0,0,0,0,0,0],"own":[2],"isFirstPick":false}]}"""
        )
        val repository = open()
        assertEquals(DraftPlan("Legend", lanes = setOf(HeroLane.ROAM)), repository.now().plan)
        repository.undo()
        assertEquals(DraftPlan("Legend", isFirstPick = false, seats = setOf(1), lanes = setOf(HeroLane.ROAM)), repository.now().plan)
        assertEquals("Miya", repository.now().state.allyBans[0]?.name)
    }

    @Test
    fun `there is no draft before one was started`() = runTest {
        assertFalse(open().now().isStarted)
        assertNull(prefs.getLastDraft().first())
    }

    @Test
    fun `a damaged copy is an empty board`() = runTest {
        prefs.saveLastDraft("{\"rank\":")
        assertTrue(open().now().state.isEmpty)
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
