package com.example.metaforge.data.local

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.db.SqlDriver
import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class MetaForgeDatabaseWrapper(driver: SqlDriver) {
    private val database: MetaForgeDatabase = MetaForgeDatabase(driver)
    private val heroQueries = database.heroQueries

    // ── SSOT: reactive Flow observed by UI ────────────────────────────────────
    fun getAllHeroesFlow(): Flow<List<Hero>> =
        heroQueries.selectAllHeroes()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { list -> list.map { it.toHero() } }

    // ── Write helpers (called by background sync) ─────────────────────────────
    /** Replaces the whole list in one go, so an interrupted sync never leaves half of it. */
    suspend fun saveHeroes(heroes: List<Hero>) = withContext(Dispatchers.IO) {
        database.transaction {
            heroQueries.deleteAllHeroes()
            heroes.forEach { h ->
                heroQueries.insertHero(
                    id        = h.id.toLong(),
                    name      = h.name,
                    // Main lane first, e.g. "EXP_LANE-JUNGLE"
                    lane      = h.lanes.joinToString("-") { it.name },
                    role      = h.role,
                    imageUrl  = h.imageUrl,
                    iconUrl   = h.iconUrl,
                    specialty = h.specialty
                )
            }
        }
    }

    suspend fun getAllHeroes(): List<Hero> = withContext(Dispatchers.IO) {
        heroQueries.selectAllHeroes().executeAsList().map { it.toHero() }
    }

    suspend fun getHeroCount(): Int = getAllHeroes().size

    suspend fun clearHeroes() = withContext(Dispatchers.IO) { heroQueries.deleteAllHeroes() }

    private fun HeroEntity.toHero(): Hero {
        val lanes = lane.split('-').mapNotNull { name -> HeroLane.entries.firstOrNull { it.name == name } }
            .ifEmpty { listOf(HeroLane.MID_LANE) }
        return Hero(
            id        = id.toInt(),
            name      = name,
            lane      = lanes.first(),
            role      = role,
            imageUrl  = imageUrl,
            iconUrl   = iconUrl,
            specialty = specialty,
            lanes     = lanes
        )
    }
}
