package com.example.metaforge.presentation.screens.heroselect

import com.example.metaforge.domain.model.HeroMetaEntry
import com.example.metaforge.domain.model.HeroProfile
import com.example.metaforge.domain.model.RankStats
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.model.TrendPoint

/** Another hero and how much the win rate changes against or beside it; null when nobody measured it. */
data class Relation(val hero: HeroMetaEntry, val gain: Float?)

data class Relations(val beats: List<Relation>, val losesTo: List<Relation>, val worksWith: List<Relation>)

data class HeroInfoUiState(
    val hero: HeroMetaEntry? = null,
    /** Why there is no hero to show. */
    val message: String? = null,
    val scope: StatsScope = StatsScope(),
    /** Place among all heroes with figures, 0 = strongest. */
    val place: Int = 0,
    val total: Int = 0,
    val profile: HeroProfile? = null,
    /** The ranks other than the one shown, as far as their figures are there. */
    val otherRanks: Map<RankTier, RankStats> = emptyMap(),
    /** One entry a day, oldest first; empty when it could not be had. */
    val trend: List<TrendPoint> = emptyList(),
    val isTrendLoading: Boolean = true,
    val isOnline: Boolean = true,
    /** Null while they are on their way. */
    val relations: Relations? = null,
    /** Why switching to another rank did not work. */
    val notice: String? = null
)
