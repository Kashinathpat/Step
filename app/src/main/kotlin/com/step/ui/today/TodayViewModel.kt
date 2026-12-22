package com.step.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import com.step.data.StepRepository
import com.step.domain.DayStats
import com.step.domain.DayTotal
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class TodayState(
    val stats: DayStats = DayStats.EMPTY,
    val hourly: List<Int> = List(24) { 0 },
    val goal: Int = 8000,
    val week: List<DayTotal> = emptyList(),
    val loaded: Boolean = false,
)

class TodayViewModel(
    steps: StepRepository,
    profiles: ProfileRepository,
) : ViewModel() {
    val state: StateFlow<TodayState> = combine(
        steps.observeLastDays(WEEK_DAYS),
        steps.observeTodayHourly(),
        profiles.profile,
    ) { week, hourly, profile ->
        TodayState(week.last().stats, hourly, profile.dailyGoal, week, loaded = true)
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())

    private companion object {
        const val WEEK_DAYS = 7
    }
}
