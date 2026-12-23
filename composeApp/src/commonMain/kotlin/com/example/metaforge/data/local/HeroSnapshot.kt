package com.example.metaforge.data.local

import com.example.metaforge.domain.model.Hero
import com.example.metaforge.domain.model.HeroLane
import com.example.metaforge.domain.model.HeroRankData
import com.example.metaforge.domain.model.MeasuredGain
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** The figures of one rank and period as they are kept on the phone. */
@Serializable
data class RankTable(
    /** When the service was asked, epoch millis. */
    val at: Long = 0,
    val rows: List<RankRow> = emptyList()
) {
    fun toMap(): Map<Int, HeroRankData> = rows.associate { r ->
        r.id to HeroRankData(r.id, r.name, r.win, r.pick, r.ban, r.best.map { MeasuredGain(it.id, it.gain) })
    }
}

@Serializable
data class RankRow(
    val id: Int,
    val name: String = "",
    val win: Double,
    val pick: Double,
    val ban: Double,
    val best: List<RankGain> = emptyList()
)

@Serializable
data class RankGain(val id: Int, val gain: Double)

@Serializable
data class SnapshotHero(val id: Int, val name: String, val lanes: List<HeroLane>, val role: String = "", val picture: String = "") {
    fun toHero() = Hero(
        id = id, name = name, lane = lanes.firstOrNull() ?: HeroLane.MID_LANE, role = role,
        imageUrl = picture, iconUrl = picture, lanes = lanes
    )
}

/**
 * Real figures from the day the app was built. They are what a first start without a
 * connection shows, with their date next to them, until the first sync replaces them.
 */
@Serializable
data class HeroSnapshot(
    val at: Long = 0,
    val heroes: List<SnapshotHero> = emptyList(),
    val meta: HeroMetaJsonRoot = HeroMetaJsonRoot(),
    /** By [com.example.metaforge.domain.model.StatsScope.key]. */
    val ranks: Map<String, RankTable> = emptyMap()
)

/** Reads the snapshot that ships with the app, once. */
class HeroSnapshotSource(private val read: suspend () -> String) {
    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
    private val mutex = Mutex()
    private var loaded: HeroSnapshot? = null

    suspend fun load(): HeroSnapshot = loaded ?: mutex.withLock {
        loaded ?: json.decodeFromString(HeroSnapshot.serializer(), read()).also { loaded = it }
    }
}
