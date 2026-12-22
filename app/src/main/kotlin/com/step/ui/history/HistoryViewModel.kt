package com.step.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.step.data.ProfileRepository
import com.step.data.StepRepository
import com.step.domain.DateRange
import com.step.domain.DayStats
import com.step.domain.DayTotal
import com.step.domain.HistoryPeriods
import com.step.domain.HistorySummary
import com.step.domain.Period
import com.step.ui.today.TodayState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import java.time.temporal.WeekFields

data class HistoryState(
    val period: Period = Period.WEEK,
    val range: DateRange,
    val today: LocalDate,
    val days: List<DayTotal> = emptyList(),
    val goal: Int = 8000,
    val summary: HistorySummary? = null,
    val previousAverage: Int = 0,
    val offset: Int = 0,
    val canGoNext: Boolean = false,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(
    private val steps: StepRepository,
    profiles: ProfileRepository,
    private val firstDayOfWeek: DayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek,
) : ViewModel() {
    private val period = MutableStateFlow(Period.WEEK)
    private val offset = MutableStateFlow(0)

    val state: StateFlow<HistoryState> = combine(period, offset, steps.observeTodayDate(), ::Triple)
        .flatMapLatest { (p, o, today) ->
            val range = HistoryPeriods.range(p, o, today, firstDayOfWeek)
            val before = HistoryPeriods.range(p, o + 1, today, firstDayOfWeek)
            combine(steps.observeDays(before.start, range.end), profiles.profile) { all, profile ->
                val (previous, days) = all.partition { it.date.isBefore(range.start) }
                HistoryState(
                    period = p,
                    range = range,
                    today = today,
                    days = days,
                    goal = profile.dailyGoal,
                    summary = HistoryPeriods.summarize(days, profile.dailyGoal, today),
                    previousAverage = HistoryPeriods.summarize(previous, profile.dailyGoal, today).averageSteps,
                    offset = o,
                    canGoNext = o > 0,
                    firstDayOfWeek = firstDayOfWeek,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialState())

    fun setPeriod(value: Period) {
        period.value = value
        offset.value = 0
    }

    fun previous() = offset.update { it + 1 }

    fun next() = offset.update { (it - 1).coerceAtLeast(0) }

    private fun initialState(): HistoryState {
        val today = steps.today()
        return HistoryState(range = HistoryPeriods.range(Period.WEEK, 0, today, firstDayOfWeek), today = today, firstDayOfWeek = firstDayOfWeek)
    }
}

class DayDetailViewModel(date: LocalDate, steps: StepRepository, profiles: ProfileRepository) : ViewModel() {
    val state: StateFlow<TodayState> = combine(
        steps.observeDay(date),
        steps.observeHourly(date),
        profiles.profile,
    ) { stats: DayStats, hourly, profile -> TodayState(stats, hourly, profile.dailyGoal, loaded = true) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayState())
}
