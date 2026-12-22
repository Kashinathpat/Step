package com.step.healthconnect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HealthUiState {
    data object Loading : HealthUiState
    data object Unavailable : HealthUiState
    data object UpdateRequired : HealthUiState
    data object NotConnected : HealthUiState
    data class Connected(
        val lastSyncMillis: Long?,
        val syncing: Boolean,
        val failed: Boolean,
        val hasHistory: Boolean = true,
        val backgroundMissing: Boolean = false,
    ) : HealthUiState
}

class HealthConnectViewModel(
    private val sync: HealthConnectSync,
    profiles: ProfileRepository,
) : ViewModel() {
    private val status = MutableStateFlow<HealthStatus?>(null)
    private val busy = MutableStateFlow(false)
    private val failed = MutableStateFlow(false)

    val state: StateFlow<HealthUiState> = combine(status, profiles.lastHealthSync, busy, failed) { s, last, syncing, error ->
        when (s) {
            null -> HealthUiState.Loading
            HealthStatus.Unavailable -> HealthUiState.Unavailable
            HealthStatus.UpdateRequired -> HealthUiState.UpdateRequired
            HealthStatus.NotConnected -> HealthUiState.NotConnected
            is HealthStatus.Connected -> HealthUiState.Connected(last, syncing, error, s.hasHistory, s.background == BackgroundRead.NOT_ALLOWED)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HealthUiState.Loading)

    fun refresh() {
        viewModelScope.launch {
            status.value = runCatching { sync.status() }.getOrDefault(HealthStatus.Unavailable)
            if (status.value is HealthStatus.Connected) runSync(full = false)
        }
    }

    fun syncNow(full: Boolean = false) {
        viewModelScope.launch { runSync(full) }
    }

    private suspend fun runSync(full: Boolean) {
        busy.value = true
        failed.value = false
        runCatching { sync.sync(full) }.onFailure { failed.value = true }
        busy.value = false
    }
}
