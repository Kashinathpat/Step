package com.step.domain

import java.util.Locale
import kotlin.math.floor
import kotlin.math.max

data class GoalProgress(val steps: Int, val goal: Int) {
    val ratio: Double get() = if (goal <= 0) 0.0 else steps.toDouble() / goal
    val reached: Boolean get() = goal > 0 && steps >= goal
    val lap: Int get() = floor(ratio).toInt() + 1
    val baseLevel: Float get() = ratio.coerceAtMost(1.0).toFloat()
    val overflowLevel: Float
        get() = when {
            ratio <= 1.0 -> 0f
            ratio % 1.0 == 0.0 -> 1f
            else -> (ratio % 1.0).toFloat()
        }
    val stepsOver: Int get() = if (reached) steps - goal else 0
    val stepsToNextLap: Int get() = lap * goal - steps

    fun badge(locale: Locale = Locale.getDefault()): String {
        val percent = ratio * 100
        return if (reached) "Lap $lap · ${Math.round(percent)}%" else String.format(locale, "%.1f%%", percent)
    }

    fun dayBadge(): String = when {
        !reached -> "${(ratio * 100).toInt()}% of goal"
        stepsOver > 0 -> "Overflow +${Formatters.steps(stepsOver)}"
        else -> "Goal Met"
    }

    fun overGoalText(locale: Locale = Locale.getDefault()): String = "+${Formatters.steps(stepsOver, locale)} over goal"

    fun hint(locale: Locale = Locale.getDefault()): String {
        if (reached) return "Goal met · ${Formatters.steps(stepsToNextLap, locale)} to $lap×"
        val remaining = goal - steps
        return "${Formatters.steps(remaining, locale)} left · ~${max(1, Math.round(remaining / WALKING_STEPS_PER_MINUTE))} min walk"
    }

    private companion object {
        const val WALKING_STEPS_PER_MINUTE = 100.0
    }
}
