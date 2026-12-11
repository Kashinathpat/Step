package com.step.domain

import java.time.LocalDate

data class MinuteSample(val minuteStart: Long, val steps: Int, val activeMillis: Long)

data class DayTotal(val date: LocalDate, val stats: DayStats)

data class DayStats(
    val steps: Int,
    val distanceMeters: Double,
    val activeKcal: Double,
    val activeMillis: Long,
    val splits: List<Split>,
) {
    val paceMillisPerKm: Long
        get() = if (distanceMeters < 10.0) 0 else (activeMillis * 1000.0 / distanceMeters).toLong()

    companion object {
        val EMPTY = DayStats(0, 0.0, 0.0, 0, emptyList())
    }
}

object DayStatsCalculator {
    fun calculate(minutes: List<MinuteSample>, profile: Profile, extraSteps: Int = 0): DayStats {
        var distance = 0.0
        var kcal = 0.0
        var extraMillis = 0L
        val segments = ArrayList<Segment>(minutes.size + 1)
        if (extraSteps > 0) {
            val d = StrideModel.distanceMeters(profile, extraSteps, StrideModel.DEFAULT_CADENCE)
            extraMillis = (extraSteps * 60_000.0 / StrideModel.DEFAULT_CADENCE).toLong()
            distance += d
            kcal += CalorieModel.netKcal(d, profile.weightKg, running = false)
            segments += Segment(d, extraMillis)
        }
        for (m in minutes.sortedBy { it.minuteStart }) {
            val cadence = StrideModel.cadence(m.steps, m.activeMillis)
            val d = StrideModel.distanceMeters(profile, m.steps, cadence)
            distance += d
            kcal += CalorieModel.netKcal(d, profile.weightKg, cadence >= StrideModel.RUNNING_CADENCE)
            segments += Segment(d, m.activeMillis)
        }
        return DayStats(
            steps = minutes.sumOf { it.steps } + extraSteps,
            distanceMeters = distance,
            activeKcal = kcal,
            activeMillis = minutes.sumOf { it.activeMillis } + extraMillis,
            splits = SplitCalculator.splits(segments.asSequence()),
        )
    }
}
