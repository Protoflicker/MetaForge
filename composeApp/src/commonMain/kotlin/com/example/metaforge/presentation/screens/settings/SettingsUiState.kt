package com.example.metaforge.presentation.screens.settings

data class SettingsUiState(
    val isDark: Boolean = true,
    /** Epoch millis of the figures on the phone. */
    val updatedAt: Long? = null,
    val isUpdating: Boolean = false,
    /** How the update the player asked for went, null while nobody asked. */
    val message: String? = null
)
