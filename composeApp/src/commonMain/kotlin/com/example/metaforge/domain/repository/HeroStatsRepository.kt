package com.example.metaforge.domain.repository

import com.example.metaforge.domain.model.HeroMatchups
import com.example.metaforge.domain.model.HeroPartners
import com.example.metaforge.domain.model.HeroProfile
import com.example.metaforge.domain.model.HeroRankData
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.model.TrendPoint

/** Everything measured about heroes. Nothing in here is ever estimated: what is not known throws or is empty. */
interface HeroStatsRepository {
    /** The stored figures if there are any, otherwise a fresh answer from the service. */
    suspend fun getRankData(scope: StatsScope): Map<Int, HeroRankData>

    /** Asks the service and stores its answer, unless the stored one is younger than [maxAgeMs]. True when it is new. */
    suspend fun refresh(scope: StatsScope, maxAgeMs: Long = 0): Boolean

    suspend fun getMatchups(heroId: Int, scope: StatsScope): HeroMatchups
    suspend fun getPartners(heroId: Int, scope: StatsScope): HeroPartners
    suspend fun getTrend(heroId: Int, scope: StatsScope): List<TrendPoint>
    suspend fun getProfile(heroId: Int): HeroProfile
}
