package com.example.metaforge.data.remote.api

import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.serviceAnswering
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Unit tests for [MLBBApiService] against a mocked HTTP engine: which host is asked, and what odd answers turn into. */
class MLBBApiServiceTest {

    private val first = MLBBApiService.HOSTS[0]
    private val second = MLBBApiService.HOSTS[1]
    private val oneHero = """{"code":0,"data":{"records":[{"data":{"main_heroid":84,"main_hero_win_rate":0.51}}],"total":1}}"""

    // ─── Two hosts ───────────────────────────────────────────────────────────

    @Test
    fun `rank and days are part of the address`() = runTest {
        val asked = mutableListOf<String>()
        serviceAnswering(asked) { respond(oneHero) }.fetchHeroesRank("mythic", 7)
        assertEquals(listOf("$first/heroes/rank?size=150&days=7&rank=mythic"), asked)
    }

    @Test
    fun `second host answers when the first one is down`() = runTest {
        val asked = mutableListOf<String>()
        val service = serviceAnswering(asked) { request ->
            if (request.url.toString().startsWith(first)) respondError(HttpStatusCode.BadGateway) else respond(oneHero)
        }

        val answer = service.fetchHeroesRank("mythic", 7)

        assertEquals(84, answer.data?.records?.single()?.data?.main_heroid)
        assertEquals(2, asked.size)
        assertTrue(asked.last().startsWith(second))
    }

    @Test
    fun `second host answers when the first one can not be reached`() = runTest {
        val service = serviceAnswering { request ->
            if (request.url.toString().startsWith(first)) throw RuntimeException("no route") else respond(oneHero)
        }
        assertEquals(1, service.fetchHeroesRank("epic", 3).data?.total)
    }

    @Test
    fun `being told to slow down is not passed on to the second host`() = runTest {
        val asked = mutableListOf<String>()
        val service = serviceAnswering(asked) { respondError(HttpStatusCode.TooManyRequests) }

        val problem = assertFailsWith<StatisticsUnavailable> { service.fetchHeroesRank("mythic", 7) }

        assertEquals(1, asked.size, "asked $asked")
        assertTrue("busy" in problem.message.orEmpty())
    }

    @Test
    fun `player is told to check the connection when no host can be reached`() = runTest {
        val service = serviceAnswering { throw RuntimeException("no route") }
        val problem = assertFailsWith<StatisticsUnavailable> { service.fetchHero(1) }
        assertTrue("connection" in problem.message.orEmpty(), "got '${problem.message}'")
    }

    // ─── Odd answers ─────────────────────────────────────────────────────────

    @Test
    fun `hero with a single lane has an empty text as its second entry`() = runTest {
        val service = serviceAnswering {
            respond("""{"data":{"records":[{"data":{"hero_id":1,"hero":{"data":{"name":"Miya",
                "roadsort":[{"data":{"road_sort_title":"Gold Lane"}},""],
                "sortid":[{"data":{"sort_title":"marksman"}},""]}}}}]}}""")
        }

        val hero = service.fetchHeroesPositions().data?.records?.single()?.data?.hero?.data

        assertEquals(listOf("Gold Lane"), hero?.laneTitles)
        assertEquals(listOf("Marksman"), hero?.classTitles)
        assertEquals(HeroLane.GOLD_LANE, hero?.laneTitles?.firstNotNullOfOrNull(HeroLane::fromText))
    }

    @Test
    fun `missing and unknown fields are no reason to fail`() = runTest {
        val service = serviceAnswering { respond("""{"code":0,"new":true,"data":{"records":[{"data":{"main_heroid":5,"sub_hero":null}},{"data":null}]}}""") }
        val records = service.fetchCounters(5, "mythic", 7).data?.records.orEmpty()
        assertEquals(listOf(5, null), records.map { it.data?.main_heroid })
    }
}
