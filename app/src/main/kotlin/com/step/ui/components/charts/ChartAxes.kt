package com.step.ui.components.charts

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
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

val ChartGutter = 34.dp

@Composable
fun rememberYGutter(): Float = with(LocalDensity.current) { ChartGutter.toPx() }

fun DrawScope.drawYAxis(
    measurer: TextMeasurer,
    style: TextStyle,
    axis: YAxis,
    gutter: Float,
    top: Float,
    chartHeight: Float,
    gridColor: Color,
) {
    axis.ticks.forEachIndexed { index, tick ->
        val y = top + chartHeight * (1f - tick / axis.top)
        drawLine(gridColor, Offset(gutter, y), Offset(size.width, y), strokeWidth = (if (index == 0) 1.5.dp else 1.dp).toPx())
        val layout = measurer.measure(ChartAxisMath.label(tick), style)
        drawText(layout, topLeft = Offset(gutter - GUTTER_GAP.toPx() - layout.size.width, y - layout.size.height / 2f))
    }
}

private val GUTTER_GAP = 6.dp
