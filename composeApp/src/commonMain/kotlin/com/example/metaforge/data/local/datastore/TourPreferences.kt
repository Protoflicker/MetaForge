package com.example.metaforge.data.local.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Which parts of the tour somebody has seen or skipped. */
class TourPreferences(private val dataStore: DataStore<Preferences>) {
    private val seen = stringSetPreferencesKey("tour_seen")

    fun getSeen(): Flow<Set<String>> = dataStore.data.map { it[seen].orEmpty() }.distinctUntilChanged()

    suspend fun see(parts: Collection<String>) { dataStore.edit { it[seen] = it[seen].orEmpty() + parts } }

    /** Shows everything again. */
    suspend fun forget() { dataStore.edit { it.remove(seen) } }
}
