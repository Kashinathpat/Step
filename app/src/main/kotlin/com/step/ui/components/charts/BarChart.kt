package com.step.ui.components.charts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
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

@Composable
fun BarChart(
    values: List<Float>,
    xLabels: List<String>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    onSelect: (Int?) -> Unit = {},
    goalLine: Float? = null,
    barColor: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    goalColor: Color = MaterialTheme.colorScheme.tertiary,
) {
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val animated = values.mapIndexed { i, v -> key(i) { animateFloatAsState(v, spec, label = "bar").value } }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val count = values.size

    Canvas(
        modifier
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(count) {
                detectTapGestures { offset ->
                    val index = BarChartMath.indexAt(offset.x, size.width.toFloat(), count)
                    currentOnSelect(if (index == currentSelected) null else index)
                }
            }
    ) {
        if (count == 0) return@Canvas
        val labelHeight = measurer.measure("0", labelStyle).size.height + 6.dp.toPx()
        val chartHeight = size.height - labelHeight
        val maxValue = BarChartMath.niceMax(max(values.max(), goalLine ?: 0f))
        val slot = size.width / count
        val barWidth = slot * 0.62f

        animated.forEachIndexed { i, v ->
            val left = i * slot + (slot - barWidth) / 2f
            val radius = CornerRadius(barWidth / 2f)
            drawRoundRect(trackColor, Offset(left, 0f), Size(barWidth, chartHeight), radius)
            if (v > 0f) {
                val height = min(chartHeight, max(v / maxValue * chartHeight, barWidth))
                val color = if (i == selectedIndex) selectedColor else barColor
                drawRoundRect(color, Offset(left, chartHeight - height), Size(barWidth, height), radius)
            }
        }

        if (goalLine != null && goalLine > 0f) {
            val y = chartHeight - goalLine / maxValue * chartHeight
            drawLine(
                goalColor,
                Offset(0f, y),
                Offset(size.width, y),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 8.dp.toPx())),
            )
        }

        xLabels.forEachIndexed { i, label ->
            if (label.isEmpty()) return@forEachIndexed
            val layout = measurer.measure(label, labelStyle)
            val x = (i * slot + slot / 2f - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(x, chartHeight + 6.dp.toPx()))
        }
    }
}
