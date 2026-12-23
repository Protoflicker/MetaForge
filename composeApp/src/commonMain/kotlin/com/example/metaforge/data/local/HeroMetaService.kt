package com.example.metaforge.data.local

import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroRankData
import com.example.metaforge.domain.model.StatsScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

/**
 * The hero list every screen works with, put together from the stored data and kept in
 * memory for the session. It never waits for the network when there is something stored.
 */
class HeroMetaService(
    private val jsonLoader: suspend () -> String,
    private val rankDataLoader: suspend (StatsScope) -> Map<Int, HeroRankData>,
    private val rosterLoader: suspend () -> List<Hero> = { emptyList() },
    /** Asks for newer figures; true when there were any. */
    private val rankDataRefresher: suspend (StatsScope) -> Boolean = { false },
    private val buildOn: CoroutineContext = EmptyCoroutineContext
) {
    /** Lists count only as long as nothing newer was stored since they were built. */
    private class Built(val version: Int, val lists: Map<StatsScope, List<HeroMetaEntry>>)

    private var built = Built(0, emptyMap())
    private val mutex = Mutex()

    private val _version = MutableStateFlow(0)
    /** Goes up whenever newer data was stored, so that screens know when to read again. */
    val version: StateFlow<Int> = _version.asStateFlow()

    suspend fun getAllHeroes(scope: StatsScope = StatsScope()): List<HeroMetaEntry> {
        ready()[scope]?.let { return it }
        return mutex.withLock {
            ready()[scope] ?: run {
                val version = _version.value
                val others = ready()
                val meta = jsonLoader()
                val ranks = rankDataLoader(scope)
                val roster = rosterLoader()
                val heroes = withContext(buildOn) { HeroMetaRepository.parseAndBuild(meta, ranks, roster) }
                built = Built(version, others + (scope to heroes))
                heroes
            }
        }
    }

    private fun ready(): Map<StatsScope, List<HeroMetaEntry>> =
        built.let { if (it.version == _version.value) it.lists else emptyMap() }

    /** Asks the service for newer figures of [scope] and lets the screens know when there are some. */
    suspend fun refresh(scope: StatsScope) {
        if (rankDataRefresher(scope)) invalidateCache()
    }

    /** Get the rank data map for per-hero stat lookups. */
    suspend fun getRankDataMap(scope: StatsScope = StatsScope()): Map<Int, HeroRankData> = rankDataLoader(scope)

    suspend fun getHeroesAsDomainModel(scope: StatsScope = StatsScope()): List<Hero> = getAllHeroes(scope).map { it.toHero() }

    /** Clear the in-memory cache so the next [getAllHeroes] call reads the stored data again. */
    fun invalidateCache() {
        _version.update { it + 1 }
    }
}

fun HeroMetaEntry.toHero(): Hero = Hero(
    id = id,
    name = name,
    lane = lanes.firstOrNull() ?: HeroLane.MID_LANE,
    role = heroClass,
    imageUrl = portraitUrl,
    iconUrl = portraitUrl,
    specialty = speciality.joinToString(", "),
    lanes = lanes.ifEmpty { listOf(HeroLane.MID_LANE) }
)
