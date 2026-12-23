package com.example.metaforge.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.metaforge.domain.model.RankTier
import com.example.metaforge.domain.model.StatsScope
import com.example.metaforge.domain.model.TimePeriod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

open class DraftPreferences(
    private val dataStore: DataStore<Preferences>
) {
    companion object {
        val LAST_DRAFT_KEY = stringPreferencesKey("last_draft")
        val LAST_FETCH_TS_KEY = longPreferencesKey("last_fetch_ts")
        val STATS_RANK_KEY = stringPreferencesKey("stats_rank")
        val STATS_PERIOD_KEY = stringPreferencesKey("stats_period")
        /** One stored rank list per [StatsScope]. */
        fun rankTableKey(scope: StatsScope) = stringPreferencesKey("rank_table:${scope.key}")
    }

    open suspend fun saveLastDraft(draftData: String) {
        dataStore.edit { prefs ->
            prefs[LAST_DRAFT_KEY] = draftData
        }
    }

    open fun getLastDraft(): Flow<String?> = dataStore.data.map { prefs ->
        prefs[LAST_DRAFT_KEY]
    }

    open suspend fun clearDraft() {
        dataStore.edit { prefs ->
            prefs.remove(LAST_DRAFT_KEY)
        }
    }

    /** Epoch millis of the last successful online hero-data sync. */
    open suspend fun saveLastFetchedAt(epochMillis: Long) {
        dataStore.edit { prefs ->
            prefs[LAST_FETCH_TS_KEY] = epochMillis
        }
    }

    open fun getLastFetchedAt(): Flow<Long?> = dataStore.data.map { prefs ->
        prefs[LAST_FETCH_TS_KEY]
    }

    /** Cache the rank figures of one scope so they survive process death. */
    open suspend fun saveRankTable(scope: StatsScope, json: String) {
        dataStore.edit { prefs ->
            prefs[rankTableKey(scope)] = json
        }
    }

    open fun getRankTable(scope: StatsScope): Flow<String?> = dataStore.data.map { prefs ->
        prefs[rankTableKey(scope)]
    }

    /** The rank and period the player looks at; home, tier list and hero pages share them. */
    open suspend fun saveStatsScope(scope: StatsScope) {
        dataStore.edit { prefs ->
            prefs[STATS_RANK_KEY] = scope.rank.name
            prefs[STATS_PERIOD_KEY] = scope.period.name
        }
    }

    open fun getStatsScope(): Flow<StatsScope> = dataStore.data.map { prefs ->
        val standard = StatsScope()
        StatsScope(
            rank = RankTier.entries.firstOrNull { it.name == prefs[STATS_RANK_KEY] } ?: standard.rank,
            period = TimePeriod.entries.firstOrNull { it.name == prefs[STATS_PERIOD_KEY] } ?: standard.period
        )
    }.distinctUntilChanged()
}
