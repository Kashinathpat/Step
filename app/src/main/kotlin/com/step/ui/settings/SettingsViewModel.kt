package com.step.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import com.step.domain.Profile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val profiles: ProfileRepository) : ViewModel() {
    val profile: StateFlow<Profile?> = profiles.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun update(profile: Profile) {
        viewModelScope.launch { profiles.save(profile) }
    }
}
