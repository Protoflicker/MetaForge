package com.example.metaforge.data.remote

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.metaforge.data.local.HeroMetaJsonRoot
import com.example.metaforge.data.local.HeroMetaRepository
import com.example.metaforge.data.local.HeroSnapshotSource
import io.ktor.client.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.serialization.json.Json

/** The community hero list on GitHub: classes, specialities, counters and synergies. */
class HeroMetaFetcher(
    private val httpClient: HttpClient,
    private val dataStore: DataStore<Preferences>,
    private val snapshot: HeroSnapshotSource
) {
    companion object {
        private const val HERO_META_URL =
            "https://raw.githubusercontent.com/p3hndrx/MLBB-API/main/v1/hero-meta-final.json"
        private val CACHED_JSON_KEY = stringPreferencesKey("hero_meta_json_cache")
        private val CACHED_AT_KEY = longPreferencesKey("hero_meta_json_at")
        /** The file is 1 MB and changes every few weeks, so once a day is plenty. */
        private const val MAX_AGE_MS = 24L * 60 * 60 * 1000
    }

    /** The stored copy, or the one that came with the app. Never touches the network. */
    suspend fun fetchJson(): String =
        dataStore.data.first()[CACHED_JSON_KEY]?.takeIf { it.isNotBlank() }
            ?: Json.encodeToString(HeroMetaJsonRoot.serializer(), snapshot.load().meta)

    /** Downloads the list when the stored copy is older than a day. True when it was replaced. */
    suspend fun refresh(): Boolean {
        val now = Clock.System.now().toEpochMilliseconds()
        val at = dataStore.data.first()[CACHED_AT_KEY]
        if (at != null && now - at in 0 until MAX_AGE_MS) return false
        val response = httpClient.get(HERO_META_URL)
        if (!response.status.isSuccess()) return false
        val trimmed = HeroMetaRepository.trim(response.bodyAsText())
        dataStore.edit { it[CACHED_JSON_KEY] = trimmed; it[CACHED_AT_KEY] = now }
        return true
    }
}
