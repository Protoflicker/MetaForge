package com.example.metaforge.presentation.screens.draft_setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.metaforge.domain.model.DraftPlan
import com.example.metaforge.domain.repository.DraftRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The answers for the next draft. Nothing happens to the last one before [start]. */
class DraftSetupViewModel(private val repository: DraftRepository) : ViewModel() {
    private val _plan = MutableStateFlow<DraftPlan?>(null)
    /** Null for the moment it takes to read the last draft. */
    val plan: StateFlow<DraftPlan?> = _plan.asStateFlow()

    init {
        viewModelScope.launch {
            val last = repository.getDraft().first()
            // Whoever comes back before the first ban finds the page as it was.
            _plan.value = if (last.isStarted && last.state.isEmpty) last.plan else last.plan.again()
        }
    }

    fun change(change: (DraftPlan) -> DraftPlan) = _plan.update { it?.let(change) }

    fun start(onStarted: () -> Unit) {
        val plan = _plan.value?.takeIf { it.isReady } ?: return
        viewModelScope.launch {
            repository.startDraft(plan)
            onStarted()
        }
    }
}
