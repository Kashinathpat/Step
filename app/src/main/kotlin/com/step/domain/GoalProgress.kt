package com.step.domain

import java.util.Locale
import kotlin.math.floor
import kotlin.math.max

data class GoalProgress(val steps: Int, val goal: Int) {
    val ratio: Double get() = if (goal <= 0) 0.0 else steps.toDouble() / goal
    val reached: Boolean get() = goal > 0 && steps >= goal
    val stepsOver: Int get() = if (reached) steps - goal else 0
    val remaining: Int get() = (goal - steps).coerceAtLeast(0)
    val remainingMinutes: Long get() = max(1, Math.round(remaining / WALKING_STEPS_PER_MINUTE))

    fun dayBadge(): String = when {
        !reached -> "${(ratio * 100).toInt()}% of goal"
        stepsOver > 0 -> "${Formatters.steps(stepsOver)} over goal"
        else -> "Goal met"
    }

    fun summary(locale: Locale = Locale.getDefault()): String = when {
        steps < 1 -> "Take your first step"
        !reached -> "${status(locale)} \u00B7 $remainingMinutes min"
        ratio >= 2 -> String.format(locale, "%.1f\u00D7 your goal", floor(ratio * 10) / 10)
        else -> status(locale)
    }

    fun status(locale: Locale = Locale.getDefault(), short: Boolean = false): String = when {
        !reached -> "${Formatters.steps(remaining, locale)} to go"
        stepsOver == 0 -> "Goal reached"
        else -> "${Formatters.steps(stepsOver, locale)} over" + if (short) "" else " goal"
    }

    private companion object {
        const val WALKING_STEPS_PER_MINUTE = 100.0
    }
}
