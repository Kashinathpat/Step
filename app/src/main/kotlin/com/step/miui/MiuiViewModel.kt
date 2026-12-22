package com.step.miui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface MiuiUiState {
    data object Hidden : MiuiUiState
    data object NeedsPermission : MiuiUiState
    data class Ready(val lastSyncMillis: Long?, val syncing: Boolean, val failed: Boolean) : MiuiUiState
}

class MiuiViewModel(
    private val sync: MiuiStepSync,
    profiles: ProfileRepository,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val availability = MutableStateFlow(MiuiAvailability.UNAVAILABLE)
    private val busy = MutableStateFlow(false)
    private val failed = MutableStateFlow(false)

    val state: StateFlow<MiuiUiState> = combine(availability, profiles.lastMiuiSync, busy, failed) { a, last, syncing, error ->
        when (a) {
            MiuiAvailability.UNAVAILABLE -> MiuiUiState.Hidden
            MiuiAvailability.NEEDS_PERMISSION -> MiuiUiState.NeedsPermission
            MiuiAvailability.READY -> MiuiUiState.Ready(last, syncing, error)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MiuiUiState.Hidden)

    fun refresh() {
        viewModelScope.launch {
            availability.value = withContext(io) { sync.availability() }
            if (availability.value == MiuiAvailability.READY) runSync(full = false)
        }
    }

    fun syncNow(full: Boolean) {
        viewModelScope.launch { runSync(full) }
    }

    private suspend fun runSync(full: Boolean) {
        busy.value = true
        failed.value = false
        runCatching { sync.sync(full) }.onFailure { failed.value = true }
        busy.value = false
    }
}
