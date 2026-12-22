package com.step.domain

data class TodaySummary(
    val steps: Int,
    val goal: Int,
    val distanceMeters: Double,
    val activeKcal: Double,
    val activeMillis: Long = 0,
    val hourly: List<Int> = List(24) { 0 },
) {
    val goalProgress: GoalProgress get() = GoalProgress(steps, goal)
    val distanceText: String get() = "${Formatters.kilometers(distanceMeters)} km"
    val kcalText: String get() = "${Formatters.steps(activeKcal.toInt())} kcal"
    val activeTime: String get() = Formatters.duration(activeMillis)

    companion object {
        val EMPTY = TodaySummary(0, 8000, 0.0, 0.0)

        fun from(stats: DayStats, goal: Int, hourly: List<Int>) =
            TodaySummary(stats.steps, goal, stats.distanceMeters, stats.activeKcal, stats.activeMillis, hourly)
    }
}
