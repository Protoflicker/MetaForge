package com.example.metaforge.data.repository

import com.example.metaforge.MemoryDataStore
import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.model.DraftState
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.repository.Draft
import com.example.metaforge.domain.repository.DraftRepository
import com.example.metaforge.metaJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

/** Unit tests for [HeroSync]: when opening the app asks the service, and when it doesn't. */
class HeroSyncTest {

    private class CountingRepository(private val prefs: DraftPreferences) : DraftRepository {
        var syncs = 0
        var problem: Exception? = null

        override suspend fun syncHeroes() {
            problem?.let { throw it }
            syncs++
            prefs.saveLastFetchedAt(Clock.System.now().toEpochMilliseconds())
        }
        override fun getDraft(): Flow<Draft> = flowOf(Draft())
        override fun getAllHeroes(): Flow<List<Hero>> = flowOf(emptyList())
        override suspend fun startDraft() {}
        override suspend fun changePlan(change: (DraftPlan) -> DraftPlan) {}
        override suspend fun step(plan: (DraftPlan) -> DraftPlan, change: (DraftState) -> DraftState) {}
        override suspend fun undo() {}
    }

    private val prefs = DraftPreferences(MemoryDataStore())
    private val repository = CountingRepository(prefs)
    private val service = HeroMetaService(jsonLoader = { metaJson() }, rankDataLoader = { emptyMap() })
    private val sync = HeroSync(repository, service, prefs)

    private fun ago(millis: Long) = Clock.System.now().toEpochMilliseconds() - millis

    @Test
    fun `first start syncs and opening the app again does not`() = runTest {
        sync.ifStale()
        sync.ifStale()
        assertEquals(1, repository.syncs)
    }

    @Test
    fun `figures older than 15 minutes are synced`() = runTest {
        prefs.saveLastFetchedAt(ago(HeroSync.MAX_AGE_MS - 60_000))
        sync.ifStale()
        assertEquals(0, repository.syncs)

        prefs.saveLastFetchedAt(ago(HeroSync.MAX_AGE_MS + 60_000))
        sync.ifStale()
        assertEquals(1, repository.syncs)
    }

    @Test
    fun `a clock that was set back does not stop syncing`() = runTest {
        prefs.saveLastFetchedAt(ago(-60L * 60 * 1000))
        sync.ifStale()
        assertEquals(1, repository.syncs)
    }

    @Test
    fun `screens read again after a sync`() = runTest {
        sync.now()
        assertEquals(1, service.version.value)
    }

    @Test
    fun `a failed sync says why and is over`() = runTest {
        repository.problem = IllegalStateException("no figures")
        assertEquals("no figures", assertFailsWith<IllegalStateException> { sync.now() }.message)
        assertFalse(sync.isRunning.value)
    }
}
