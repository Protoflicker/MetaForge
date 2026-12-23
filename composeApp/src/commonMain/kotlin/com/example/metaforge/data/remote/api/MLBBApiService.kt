package com.example.metaforge.data.remote.api

import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Data classes untuk parsing response dari Rone Arena API (dulu "MLBB Public Data API")
 *
 * Source: https://arena.rone.dev/
 * Endpoint: GET /api/heroes/positions?size=150
 */

@Serializable
data class MlbbResponse(val data: MlbbData? = null)

@Serializable
data class MlbbData(val records: List<MlbbRecord>? = null)

@Serializable
data class MlbbRecord(val data: RecordData? = null)

@Serializable
data class RecordData(
    val hero_id: Int? = null,
    val hero: HeroNode? = null,
    // Only in GET /api/heroes/{id}
    val head_big: String? = null
)

@Serializable
data class HeroNode(val data: HeroDataNode? = null)

@Serializable
data class HeroDataNode(
    val name: String? = null,
    val smallmap: String? = null,
    // A hero with one lane has "" as its second entry, so the entries are not all objects.
    val roadsort: List<JsonElement>? = null,
    val sortid: List<JsonElement>? = null,
    val story: String? = null
) {
    val laneTitles: List<String> get() = titles(roadsort, "road_sort_title")
    val classTitles: List<String> get() = titles(sortid, "sort_title").map { it.replaceFirstChar(Char::uppercase) }

    private fun titles(list: List<JsonElement>?, key: String): List<String> =
        list.orEmpty().mapNotNull { ((it as? JsonObject)?.get("data") as? JsonObject)?.get(key) as? JsonPrimitive }
            .mapNotNull { it.contentOrNull?.trim() }
            .filter { it.isNotEmpty() }
}

// ─── Rank endpoint DTOs ──────────────────────────────────────────────────────

@Serializable
data class MlbbRankResponse(val code: Int? = null, val data: MlbbRankData? = null)

@Serializable
data class MlbbRankData(val records: List<MlbbRankRecord>? = null, val total: Int? = null)

@Serializable
data class MlbbRankRecord(val data: RankRecordData? = null)

/** One hero's rates; the counters and compatibility endpoints answer in the same shape. */
@Serializable
data class RankRecordData(
    val main_heroid: Int? = null,
    val main_hero: RankHeroNode? = null,
    val main_hero_win_rate: Double? = null,
    val main_hero_appearance_rate: Double? = null,
    val main_hero_ban_rate: Double? = null,
    /** Heroes it gains the most win rate with or against. */
    val sub_hero: List<SubHeroNode>? = null,
    /** Heroes it loses the most win rate with or against (not in the rank list). */
    val sub_hero_last: List<SubHeroNode>? = null
)

@Serializable
data class RankHeroNode(val data: RankHeroDataNode? = null)

@Serializable
data class RankHeroDataNode(
    val name: String? = null,
    val head: String? = null
)

@Serializable
data class SubHeroNode(val heroid: Int? = null, val increase_win_rate: Double? = null)

// ─── Trends endpoint DTOs ────────────────────────────────────────────────────

@Serializable
data class MlbbTrendResponse(val data: MlbbTrendData? = null)

@Serializable
data class MlbbTrendData(val records: List<MlbbTrendRecord>? = null)

@Serializable
data class MlbbTrendRecord(val data: TrendRecordData? = null)

@Serializable
data class TrendRecordData(val win_rate: List<TrendDay>? = null)

@Serializable
data class TrendDay(
    val date: String? = null,
    val win_rate: Double? = null,
    val app_rate: Double? = null,
    val ban_rate: Double? = null
)

/** The statistics service could not be asked, or had no answer. The message is meant for the player. */
class StatisticsUnavailable(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Ktor HTTP client service untuk Rone Arena API (statistik hero MLBB)
 *
 * Bertanggung jawab untuk:
 * - Fetch heroes list dengan lane positions
 * - Fetch heroes rank data (win rate, pick rate, ban rate) per rank dan periode
 * - Fetch detail satu hero: counters, compatibility, trends
 * - Handle network errors, timeouts, dan pindah ke host kedua kalau host pertama sibuk
 * - Deserialize JSON response ke Kotlin data classes
 *
 * Ketentuan layanan: cantumkan kredit di aplikasi dan jangan kirim request beruntun
 * (batas 50 request per 10 detik), karena itu maksimal dua request berjalan bersamaan.
 */
class MLBBApiService(private val client: HttpClient) {

    companion object {
        /** The same service on two hosts. The second one answers when the first is down or busy. */
        val HOSTS = listOf("https://arena.rone.dev/api", "https://arena.fastapicloud.dev/api")
        private const val TIMEOUT_MS = 12_000L
        private const val TOO_MANY_REQUESTS = 429
    }

    private val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true }
    private val atOnce = Semaphore(2)

    /** Semua hero beserta lane dan class. Endpoint: GET /api/heroes/positions?size=150 */
    suspend fun fetchHeroesPositions(): MlbbResponse = ask("/heroes/positions?size=150")

    /**
     * Win rate, pick rate, ban rate semua hero.
     * Endpoint: GET /api/heroes/rank?size=150&days={1|3|7|15|30}&rank={all|epic|legend|mythic|honor|glory}
     */
    suspend fun fetchHeroesRank(rank: String, days: Int): MlbbRankResponse =
        ask("/heroes/rank?size=150&days=$days&rank=$rank")

    /** Gambar besar dan cerita satu hero. Endpoint: GET /api/heroes/{id} */
    suspend fun fetchHero(heroId: Int): MlbbResponse = ask("/heroes/$heroId")

    /** Lawan terbaik dan terburuk satu hero. Endpoint: GET /api/heroes/{id}/counters */
    suspend fun fetchCounters(heroId: Int, rank: String, days: Int): MlbbRankResponse =
        ask("/heroes/$heroId/counters?size=1&days=$days&rank=$rank")

    /** Rekan tim terbaik dan terburuk satu hero. Endpoint: GET /api/heroes/{id}/compatibility */
    suspend fun fetchCompatibility(heroId: Int, rank: String, days: Int): MlbbRankResponse =
        ask("/heroes/$heroId/compatibility?size=1&days=$days&rank=$rank")

    /** Rate harian satu hero. Endpoint: GET /api/heroes/{id}/trends?past-days={7|15|30} */
    suspend fun fetchTrends(heroId: Int, rank: String, days: Int): MlbbTrendResponse =
        ask("/heroes/$heroId/trends?past-days=$days&rank=$rank")

    private suspend inline fun <reified T> ask(path: String): T {
        val answer = text(path)
        // A rank list is 220 KB of JSON, too much for the thread that draws.
        return withContext(Dispatchers.Default) { json.decodeFromString<T>(answer) }
    }

    /** @throws StatisticsUnavailable when neither host has a usable answer */
    private suspend fun text(path: String): String = atOnce.withPermit {
        var reason: Throwable? = null
        for (host in HOSTS) {
            try {
                val response = client.get("$host$path") { timeout { requestTimeoutMillis = TIMEOUT_MS } }
                val status = response.status
                if (status.isSuccess()) return@withPermit response.bodyAsText()
                // Being asked to slow down is not a reason to go and ask the other host.
                if (status.value == TOO_MANY_REQUESTS)
                    throw StatisticsUnavailable("The statistics service is busy. Try again in a few minutes.")
                reason = StatisticsUnavailable("The statistics service answered with error ${status.value}.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: StatisticsUnavailable) {
                throw e
            } catch (e: Exception) {
                reason = e
            }
        }
        throw reason as? StatisticsUnavailable
            ?: StatisticsUnavailable("Can't reach the statistics service. Check your connection.", reason)
    }
}
