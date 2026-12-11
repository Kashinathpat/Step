package com.step.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import com.step.data.StepRepository
import com.step.domain.CalibrationInfo
import com.step.domain.DayStats
import com.step.walk.StrideCalibrationUpdater
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class TodayState(
    val stats: DayStats = DayStats.EMPTY,
    val hourly: List<Int> = List(24) { 0 },
    val goal: Int = 8000,
    val heightCm: Float = 170f,
    val weightKg: Float = 70f,
    val calibration: Float = 1f,
    val manualStrideCm: Float? = null,
    val calibrationInfo: CalibrationInfo = CalibrationInfo.NONE,
)

class TodayViewModel(
    steps: StepRepository,
    profiles: ProfileRepository,
    calibration: StrideCalibrationUpdater,
) : ViewModel() {
    val state: StateFlow<TodayState> = combine(
        steps.observeToday(),
        steps.observeTodayHourly(),
        profiles.profile,
        calibration.observeInfo(),
    ) { stats, hourly, profile, info ->
        TodayState(
            stats = stats,
            hourly = hourly,
            goal = profile.dailyGoal,
            heightCm = profile.heightCm,
            weightKg = profile.weightKg,
            calibration = profile.strideCalibration,
            manualStrideCm = profile.manualStrideCm,
            calibrationInfo = info,
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())
}
