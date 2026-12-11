package com.step.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import com.step.domain.Appearance
import com.step.domain.CalibrationInfo
import com.step.domain.Profile
import com.step.walk.StrideCalibrationUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val profiles: ProfileRepository,
    calibration: StrideCalibrationUpdater,
) : ViewModel() {
    val profile: StateFlow<Profile?> = profiles.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val calibrationInfo: StateFlow<CalibrationInfo> = calibration.observeInfo()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalibrationInfo.NONE)

    val appearance: StateFlow<Appearance> = profiles.appearance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Appearance())

    fun setAppearance(appearance: Appearance) {
        viewModelScope.launch { profiles.setAppearance(appearance) }
    }

    fun update(profile: Profile) {
        viewModelScope.launch { profiles.save(profile) }
    }

    fun resetCalibration() {
        viewModelScope.launch { profiles.resetCalibration(System.currentTimeMillis()) }
    }
}
