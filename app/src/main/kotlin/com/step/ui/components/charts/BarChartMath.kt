package com.step.ui.components.charts

import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

object BarChartMath {
    fun niceMax(value: Float): Float {
        if (value <= 0f) return 1f
        val exponent = floor(log10(value.toDouble()))
        val base = 10.0.pow(exponent)
        val fraction = value / base
        val nice = when {
            fraction <= 1.0 -> 1.0
            fraction <= 2.0 -> 2.0
            fraction <= 5.0 -> 5.0
            else -> 10.0
        }
        return (nice * base).toFloat()
    }

    fun indexAt(x: Float, width: Float, count: Int): Int? {
        if (count <= 0 || width <= 0f || x < 0f || x > width) return null
        return (x / (width / count)).toInt().coerceIn(0, count - 1)
    }
}
