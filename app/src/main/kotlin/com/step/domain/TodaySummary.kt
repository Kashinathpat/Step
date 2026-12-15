package com.step.domain

import kotlin.math.max

data class TodaySummary(
    val steps: Int,
    val goal: Int,
    val distanceMeters: Double,
    val activeKcal: Double,
    val activeMillis: Long = 0,
    val hourly: List<Int> = List(24) { 0 },
) {
    val progress: Float
        get() = if (goal <= 0) 0f else (steps.toFloat() / goal).coerceIn(0f, 1f)

    val overflow: Float
        get() = if (goal <= 0) 0f else (steps.toFloat() / goal - 1f).coerceIn(0f, 1f)

    val overflowSteps: Int
        get() = if (goal <= 0) 0 else max(0, steps - goal)

    val percent: Int
        get() = if (goal <= 0) 0 else (steps * 100L / goal).toInt()

    val reached: Boolean
        get() = goal > 0 && steps >= goal

    val peakHour: Int?
        get() = hourly.peakIndex()

    val activeTime: String
        get() = Formatters.duration(activeMillis)

    companion object {
        val EMPTY = TodaySummary(0, 8000, 0.0, 0.0)

        fun from(stats: DayStats, goal: Int, hourly: List<Int>) =
            TodaySummary(stats.steps, goal, stats.distanceMeters, stats.activeKcal, stats.activeMillis, hourly)
    }
}
