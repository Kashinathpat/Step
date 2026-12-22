package com.step.domain

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

enum class WalkTarget {
    GOAL, HALF_HOUR, THREE_KM, NONE;

    // Finishing the goal makes no sense once it is met, so that choice falls back to no target.
    fun orNoneIfMet(goal: GoalProgress): WalkTarget = if (this == GOAL && goal.reached) NONE else this
}

data class TargetProgress(val fraction: Float, val label: String, val status: String)

object WalkTargets {
    const val HALF_HOUR_MILLIS = 30 * 60_000L
    const val THREE_KM_METERS = 3_000.0
    private const val DEFAULT_PACE_MILLIS = 690_000L
    private const val PACE_SAMPLE = 5

    fun usualPace(recentPaces: List<Long>): Long =
        recentPaces.filter { it > 0 }.take(PACE_SAMPLE).takeIf { it.isNotEmpty() }?.average()?.toLong() ?: DEFAULT_PACE_MILLIS

    fun title(target: WalkTarget): String = when (target) {
        WalkTarget.GOAL -> "Finish my goal"
        WalkTarget.HALF_HOUR -> "30 minutes"
        WalkTarget.THREE_KM -> "3 km"
        WalkTarget.NONE -> "Just walk"
    }

    fun estimate(target: WalkTarget, goal: GoalProgress, paceMillisPerKm: Long, locale: Locale = Locale.getDefault()): String = when (target) {
        WalkTarget.GOAL -> "${Formatters.steps(goal.remaining, locale)} steps, ${goal.remainingMinutes} min"
        WalkTarget.HALF_HOUR -> String.format(locale, "about %.1f km", HALF_HOUR_MILLIS.toDouble() / paceMillisPerKm)
        WalkTarget.THREE_KM -> "about ${Math.round(THREE_KM_METERS / 1000 * paceMillisPerKm / 60_000)} min"
        WalkTarget.NONE -> "no target"
    }

    fun progress(target: WalkTarget, goal: GoalProgress, elapsedMillis: Long, meters: Double, locale: Locale = Locale.getDefault()): TargetProgress =
        when (target) {
            WalkTarget.HALF_HOUR -> TargetProgress(
                elapsedMillis.toFloat() / HALF_HOUR_MILLIS, "30 minute walk",
                if (elapsedMillis >= HALF_HOUR_MILLIS) REACHED else "${ceil((HALF_HOUR_MILLIS - elapsedMillis) / 60_000.0).toInt()} min left",
            )
            WalkTarget.THREE_KM -> TargetProgress(
                (meters / THREE_KM_METERS).toFloat(), "3 km walk",
                if (meters >= THREE_KM_METERS) REACHED else "${Formatters.kilometers(max(0.0, THREE_KM_METERS - meters), locale)} km left",
            )
            WalkTarget.GOAL, WalkTarget.NONE -> TargetProgress(
                goal.ratio.toFloat(), "${Formatters.steps(goal.steps, locale)} steps today",
                when {
                    !goal.reached -> "${Formatters.steps(goal.remaining, locale)} to go"
                    goal.stepsOver == 0 -> "Goal reached"
                    else -> "${Formatters.steps(goal.stepsOver, locale)} over goal"
                },
            )
        }

    private const val REACHED = "Target reached"
}
