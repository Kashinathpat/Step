package com.step.ui.components.charts

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

data class YAxis(val top: Float, val ticks: List<Float>)

object ChartAxisMath {
    fun axis(maxValue: Float, targetIntervals: Int = 3): YAxis {
        if (maxValue <= 0f) return YAxis(1f, listOf(0f, 1f))
        val step = niceStep(maxValue / targetIntervals)
        val intervals = max(1, ceil(maxValue / step - 1e-4f).toInt())
        return YAxis(step * intervals, List(intervals + 1) { it * step })
    }

    private fun niceStep(raw: Float): Float {
        val exponent = floor(log10(raw.toDouble()))
        val base = 10.0.pow(exponent)
        val fraction = raw / base
        val nice = when {
            fraction <= 1.0 -> 1.0
            fraction <= 2.0 -> 2.0
            fraction <= 5.0 -> 5.0
            else -> 10.0
        }
        return (nice * base).toFloat()
    }

    fun label(value: Float): String = when {
        value >= 10_000f -> "${(value / 1000f).roundToInt()}k"
        value >= 1_000f -> compactThousands(value)
        value == value.roundToInt().toFloat() -> value.roundToInt().toString()
        else -> "%.1f".format(Locale.US, value)
    }

    private fun compactThousands(value: Float): String {
        val thousands = value / 1000f
        return if (thousands == thousands.roundToInt().toFloat()) "${thousands.roundToInt()}k" else "%.1fk".format(Locale.US, thousands)
    }
}
