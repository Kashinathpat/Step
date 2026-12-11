package com.step.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class Period { WEEK, MONTH }

data class DateRange(val start: LocalDate, val end: LocalDate) {
    val dayCount: Int get() = (end.toEpochDay() - start.toEpochDay()).toInt() + 1
}

data class HistorySummary(
    val totalSteps: Int,
    val averageSteps: Int,
    val bestDay: DayTotal?,
    val goalDays: Int,
    val elapsedDays: Int,
    val totalDistanceMeters: Double,
)

object HistoryPeriods {
    // offset 0 is the period containing today; each step back is one earlier period.
    fun range(period: Period, offset: Int, today: LocalDate, firstDayOfWeek: DayOfWeek): DateRange =
        when (period) {
            Period.WEEK -> {
                val start = today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek)).minusWeeks(offset.toLong())
                DateRange(start, start.plusDays(6))
            }
            Period.MONTH -> {
                val start = today.withDayOfMonth(1).minusMonths(offset.toLong())
                DateRange(start, start.with(TemporalAdjusters.lastDayOfMonth()))
            }
        }

    fun summarize(days: List<DayTotal>, goal: Int, today: LocalDate): HistorySummary {
        val elapsed = days.filter { !it.date.isAfter(today) }
        val total = elapsed.sumOf { it.stats.steps }
        return HistorySummary(
            totalSteps = total,
            averageSteps = if (elapsed.isEmpty()) 0 else total / elapsed.size,
            bestDay = elapsed.filter { it.stats.steps > 0 }.maxByOrNull { it.stats.steps },
            goalDays = elapsed.count { it.stats.steps >= goal },
            elapsedDays = elapsed.size,
            totalDistanceMeters = elapsed.sumOf { it.stats.distanceMeters },
        )
    }
}
