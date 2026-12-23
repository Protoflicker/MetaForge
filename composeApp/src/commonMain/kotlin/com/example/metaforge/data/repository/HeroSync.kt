package com.example.metaforge.data.repository

import com.example.metaforge.data.local.HeroMetaService
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.domain.repository.DraftRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock

/** Brings the stored data up to date, one sync at a time, and lets the screens know. */
class HeroSync(
    private val draftRepository: DraftRepository,
    private val heroMetaService: HeroMetaService,
    private val prefs: DraftPreferences
) {
    companion object {
        /** Cold-open sync throttle: skip the sync if the last successful one is younger than this. */
        const val MAX_AGE_MS = 15L * 60 * 1000
    }

    private val oneAtATime = Mutex()
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    /** Syncs when the stored data is older than 15 minutes, or when there never was a sync. */
    suspend fun ifStale() {
        val at = prefs.getLastFetchedAt().first()
        val age = at?.let { Clock.System.now().toEpochMilliseconds() - it }
        if (age == null || age !in 0 until MAX_AGE_MS) now()
    }

    /** @throws Exception when the statistics service can't be reached; the message is meant for the player */
    suspend fun now() = oneAtATime.withLock {
        _isRunning.value = true
        try {
            // The figures of the rank on screen first, so that they show while the rest still loads.
            heroMetaService.refresh(prefs.getStatsScope().first())
            draftRepository.syncHeroes()
        } finally {
            _isRunning.value = false
            heroMetaService.invalidateCache()
        }
    }
}
