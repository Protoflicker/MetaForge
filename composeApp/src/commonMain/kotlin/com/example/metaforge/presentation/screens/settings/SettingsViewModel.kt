package com.example.metaforge.presentation.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.metaforge.data.local.HeroSnapshotSource
import com.example.metaforge.data.local.datastore.DraftPreferences
import com.example.metaforge.data.local.datastore.ThemePreferences
import com.example.metaforge.data.local.datastore.TourPreferences
import com.example.metaforge.data.repository.HeroSync
import com.example.metaforge.ui.theme.MFThemeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val themePrefs: ThemePreferences,
    private val draftPrefs: DraftPreferences,
    private val sync: HeroSync,
    private val snapshot: HeroSnapshotSource,
    private val tours: TourPreferences
) : ViewModel() {
    private val _uiState = MutableStateFlow(SettingsUiState(isDark = MFThemeState.isDark))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { themePrefs.isDarkTheme().collect { dark -> _uiState.update { it.copy(isDark = dark) } } }
        viewModelScope.launch {
            draftPrefs.getLastFetchedAt().collect { at ->
                val known = at ?: snapshot.load().at
                _uiState.update { it.copy(updatedAt = known) }
            }
        }
        viewModelScope.launch { sync.isRunning.collect { running -> _uiState.update { it.copy(isUpdating = running) } } }
    }

    fun setDark(isDark: Boolean) {
        viewModelScope.launch { themePrefs.setDarkTheme(isDark) }
    }

    /** Every screen explains itself again, beginning with the first one. */
    fun showTour(onReady: () -> Unit) {
        viewModelScope.launch { tours.forget(); onReady() }
    }

    fun updateNow() {
        if (_uiState.value.isUpdating) return
        viewModelScope.launch {
            _uiState.update { it.copy(message = null) }
            val message = try {
                sync.now()
                "Everything is up to date."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: "The update failed."
            }
            _uiState.update { it.copy(message = message) }
        }
    }
}
