package com.example.metaforge.data.repository

import com.example.metaforge.core.util.sizedPicture
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.RankGain
import com.example.metaforge.data.local.RankRow
import com.example.metaforge.data.local.RankTable
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.remote.api.MLBBApiService
import com.example.metaforge.data.remote.api.MlbbRankResponse
import com.example.metaforge.data.remote.api.RankRecordData
import com.example.metaforge.data.remote.api.StatisticsUnavailable
import com.example.metaforge.data.remote.api.SubHeroNode
import com.example.metaforge.domain.model.HeroMatchups
import com.example.metaforge.domain.model.HeroPartners
import com.example.metaforge.domain.model.HeroProfile
import com.example.metaforge.domain.model.HeroRankData
import com.example.metaforge.domain.model.MeasuredGain
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.model.TrendPoint
import com.example.metaforge.domain.repository.HeroStatsRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.serialization.json.Json

class HeroStatsRepositoryImpl(
    private val api: MLBBApiService,
    private val prefs: DraftPreferences,
    private val snapshot: HeroSnapshotSource
) : HeroStatsRepository {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

    /** Answers about single heroes, kept for the session: going back to a hero costs no request. */
    private val answers = mutableMapOf<String, Any>()

    override suspend fun getRankData(scope: StatsScope): Map<Int, HeroRankData> {
        val table = stored(scope) ?: snapshot.load().ranks[scope.key] ?: download(scope)
        return table.toMap()
    }

    override suspend fun refresh(scope: StatsScope, maxAgeMs: Long): Boolean {
        val age = stored(scope)?.let { now() - it.at }
        if (age != null && age in 0 until maxAgeMs) return false
        download(scope)
        return true
    }

    override suspend fun getMatchups(heroId: Int, scope: StatsScope): HeroMatchups =
        once("counters:$heroId:${scope.key}") {
            val hero = api.fetchCounters(heroId, scope.rank.apiName, scope.period.days).single()
            HeroMatchups(beats = hero.sub_hero.gains(), losesTo = hero.sub_hero_last.gains().sortedBy { it.gain })
        }

    override suspend fun getPartners(heroId: Int, scope: StatsScope): HeroPartners =
        once("partners:$heroId:${scope.key}") {
            val hero = api.fetchCompatibility(heroId, scope.rank.apiName, scope.period.days).single()
            HeroPartners(good = hero.sub_hero.gains(), bad = hero.sub_hero_last.gains().sortedBy { it.gain })
        }

    override suspend fun getTrend(heroId: Int, scope: StatsScope): List<TrendPoint> =
        once("trend:$heroId:${scope.rank.apiName}") {
            // The service offers 7, 15 and 30 days here; a curve needs the longest.
            api.fetchTrends(heroId, scope.rank.apiName, days = 30).data?.records.orEmpty()
                .firstNotNullOfOrNull { it.data?.win_rate }.orEmpty()
                .mapNotNull { day ->
                    TrendPoint(
                        date = day.date ?: return@mapNotNull null,
                        winRate = (day.win_rate ?: return@mapNotNull null).toFloat(),
                        pickRate = (day.app_rate ?: 0.0).toFloat(),
                        banRate = (day.ban_rate ?: 0.0).toFloat()
                    )
                }
                .sortedBy { it.date }
        }

    override suspend fun getProfile(heroId: Int): HeroProfile =
        once("profile:$heroId") {
            val hero = api.fetchHero(heroId).data?.records.orEmpty().firstNotNullOfOrNull { it.data }
            HeroProfile(
                artUrl = sizedPicture(hero?.head_big.orEmpty(), width = 500),
                story = hero?.hero?.data?.story.orEmpty().trim()
            )
        }

    private suspend inline fun <reified T : Any> once(key: String, ask: () -> T): T =
        (answers[key] as? T) ?: ask().also { answers[key] = it }

    private suspend fun stored(scope: StatsScope): RankTable? =
        prefs.getRankTable(scope).first()
            ?.let { text -> runCatching { json.decodeFromString(RankTable.serializer(), text) }.getOrNull() }
            ?.takeIf { it.rows.isNotEmpty() }

    private suspend fun download(scope: StatsScope): RankTable {
        val rows = api.fetchHeroesRank(scope.rank.apiName, scope.period.days).data?.records.orEmpty()
            .mapNotNull { it.data?.toRow() }
        if (rows.isEmpty()) throw StatisticsUnavailable("The statistics service has no figures for ${scope.rank.label}. Try again later.")
        return RankTable(now(), rows).also { prefs.saveRankTable(scope, json.encodeToString(RankTable.serializer(), it)) }
    }

    private fun MlbbRankResponse.single(): RankRecordData =
        data?.records.orEmpty().firstNotNullOfOrNull { it.data }
            ?: throw StatisticsUnavailable("The statistics service has no figures for this hero. Try again later.")

    private fun RankRecordData.toRow(): RankRow? {
        return RankRow(
            id = main_heroid?.takeIf { it > 0 } ?: return null,
            name = main_hero?.data?.name.orEmpty(),
            win = main_hero_win_rate ?: return null,
            pick = main_hero_appearance_rate ?: 0.0,
            ban = main_hero_ban_rate ?: 0.0,
            best = sub_hero.gains().map { RankGain(it.heroId, it.gain) }
        )
    }

    private fun List<SubHeroNode>?.gains(): List<MeasuredGain> = orEmpty().mapNotNull {
        MeasuredGain(it.heroid?.takeIf { id -> id > 0 } ?: return@mapNotNull null, it.increase_win_rate ?: return@mapNotNull null)
    }

    private fun now() = Clock.System.now().toEpochMilliseconds()
}
