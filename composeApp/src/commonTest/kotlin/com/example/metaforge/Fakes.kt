package com.example.metaforge

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import app.cash.sqldelight.Query
import app.cash.sqldelight.Transacter
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlCursor
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlPreparedStatement
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.MetaForgeDatabaseWrapper
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.remote.HeroMetaFetcher
import com.example.metaforge.data.remote.api.MLBBApiService
import com.example.metaforge.data.repository.DraftRepositoryImpl
import com.example.metaforge.data.repository.HeroStatsRepositoryImpl
import com.example.metaforge.domain.model.HeroRankData
import com.example.metaforge.domain.model.MeasuredGain
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.HttpTimeout
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/*
 * Test doubles shared by several test classes. MockK is JVM-only and does not work in
 * `commonTest`, so everything here is written by hand.
 */

/** Preferences that live in memory. Two repositories on the same store are "the app, closed and opened again". */
class MemoryDataStore : DataStore<Preferences> {
    private val state = MutableStateFlow(emptyPreferences())
    override val data: Flow<Preferences> = state
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        transform(state.value).also { state.value = it }
}

/** A client that asks [answer] instead of the internet and writes down every address in [asked]. */
fun clientAnswering(asked: MutableList<String> = mutableListOf(), answer: MockRequestHandler): HttpClient =
    HttpClient(MockEngine { request -> asked += request.url.toString(); answer(request) }) { install(HttpTimeout) }

fun serviceAnswering(asked: MutableList<String> = mutableListOf(), answer: MockRequestHandler) =
    MLBBApiService(clientAnswering(asked, answer))

/** The draft as the app keeps it, without a hero table and, unless something else is said, without the internet. */
fun draftRepository(store: MemoryDataStore = MemoryDataStore(), answer: MockRequestHandler = { respondError(HttpStatusCode.NotFound) }): DraftRepositoryImpl {
    val client = clientAnswering(answer = answer)
    val api = MLBBApiService(client)
    val prefs = DraftPreferences(store)
    val snapshot = HeroSnapshotSource { "{}" }
    return DraftRepositoryImpl(
        prefs, MetaForgeDatabaseWrapper(NoDatabase), api, HeroStatsRepositoryImpl(api, prefs, snapshot),
        HeroMetaFetcher(client, store, snapshot), snapshot
    )
}

/** For tests that must not depend on the hero table: every statement fails. */
object NoDatabase : SqlDriver {
    private fun none(): Nothing = error("There is no database in this test")
    override fun <R> executeQuery(
        identifier: Int?, sql: String, mapper: (SqlCursor) -> QueryResult<R>, parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?
    ): QueryResult<R> = none()
    override fun execute(identifier: Int?, sql: String, parameters: Int, binders: (SqlPreparedStatement.() -> Unit)?): QueryResult<Long> = none()
    override fun newTransaction(): QueryResult<Transacter.Transaction> = none()
    override fun currentTransaction(): Transacter.Transaction? = null
    override fun addListener(vararg queryKeys: String, listener: Query.Listener) {}
    override fun removeListener(vararg queryKeys: String, listener: Query.Listener) {}
    override fun notifyListeners(vararg queryKeys: String) {}
    override fun close() {}
}

// ─── Heroes ──────────────────────────────────────────────────────────────────

/** One entry of the hero-meta JSON; [losesTo] and [worksWith] are hero ids. */
fun metaHero(
    id: Int, name: String, lane: String = "Gold Lane", losesTo: List<Int> = emptyList(), worksWith: List<Int> = emptyList(), role: String = "Marksman"
): String {
    fun ids(list: List<Int>) = list.joinToString(",") { """{"heroid":$it,"heroname":""}""" }
    return """{"hero_name":"$name","mlid":"$id","portrait":"","laning":["$lane"],"class":"$role","speciality":[],
        "counters":[${ids(losesTo)}],"synergies":[${ids(worksWith)}]}"""
}

fun metaJson(vararg heroes: String) = """{"data":[${heroes.joinToString(",")}]}"""

fun rates(id: Int, win: Double, pick: Double = 0.01, ban: Double = 0.0, best: Map<Int, Double> = emptyMap()) =
    id to HeroRankData(id, "", win, pick, ban, best.map { (hero, gain) -> MeasuredGain(hero, gain) })
