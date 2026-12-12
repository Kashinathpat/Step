package com.step.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import com.step.data.StepRepository
import com.step.domain.DayStats
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class TodayState(
    val stats: DayStats = DayStats.EMPTY,
    val hourly: List<Int> = List(24) { 0 },
    val goal: Int = 8000,
)

class TodayViewModel(
    steps: StepRepository,
    profiles: ProfileRepository,
) : ViewModel() {
    val state: StateFlow<TodayState> = combine(
        steps.observeToday(),
        steps.observeTodayHourly(),
        profiles.profile,
    ) { stats, hourly, profile ->
        TodayState(stats = stats, hourly = hourly, goal = profile.dailyGoal)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())
}
