package com.step.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.ui.components.charts.BarChartMath
import com.step.ui.components.charts.ChartAxisMath
import com.step.ui.components.charts.drawYAxis
import com.step.ui.components.charts.rememberYGutter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

object EqualizerMath {
    private const val MIN_FRACTION = 0.05f
    private const val MIN_VISIBLE_FRACTION = 0.08f
    private const val MIN_SCALE_MAX = 1400

    fun scaleMax(values: List<Int>): Int = max(MIN_SCALE_MAX, values.maxOrNull() ?: 0)

    fun heightFraction(value: Int, scaleMax: Int): Float =
        if (value <= 0) MIN_FRACTION else max(MIN_VISIBLE_FRACTION, value.toFloat() / scaleMax).coerceAtMost(1f)

    fun peakIndex(values: List<Int>): Int? = values.indices.maxByOrNull { values[it] }?.takeIf { values[it] > 0 }

    fun magnet(index: Int, selected: Int, dragging: Boolean): Float {
        val distance = abs(index - selected)
        return if (dragging && distance <= 2) 1f + (0.28f - distance * 0.1f) else 1f
    }

    fun callout(hour: Int, steps: Int): String =
        "%02d:00 - %02d:00 · %s steps".format(hour, hour + 1, Formatters.steps(steps))

    val labeledHours = setOf(0, 6, 12, 18, 23)
}

@Composable
fun HourlyEqualizer(
    values: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val tick = rememberTick()
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant)
    var dragging by remember { mutableStateOf(false) }
    val count = values.size
    val axis = ChartAxisMath.axis(EqualizerMath.scaleMax(values).toFloat())
    val gutter = rememberYGutter()
    val peak = EqualizerMath.peakIndex(values)
    val heights = List(count) { i ->
        animateFloatAsState(EqualizerMath.heightFraction(values[i], axis.top.roundToInt()), motion.defaultSpatialSpec(), label = "bar").value
    }
    val scales = List(count) { i ->
        animateFloatAsState(EqualizerMath.magnet(i, selected, dragging), motion.fastSpatialSpec(), label = "magnet").value
    }
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(172.dp)
            .semantics { contentDescription = "Hourly steps chart, ${Formatters.steps(values.sum())} steps in total" }
            .pointerInput(count, gutter) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun pick(x: Float) {
                        BarChartMath.indexAt(x - gutter, size.width - gutter, count)?.let {
                            if (it != currentSelected) tick()
                            currentOnSelect(it)
                        }
                    }
                    dragging = true
                    pick(down.position.x)
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        pick(change.position.x)
                    }
                    dragging = false
                }
            },
    ) {
        val labelHeight = measurer.measure("0", labelStyle).size.height + 8.dp.toPx()
        val top = 10.dp.toPx()
        val chartHeight = size.height - labelHeight - top
        drawYAxis(measurer, labelStyle, axis, gutter, top, chartHeight, scheme.outlineVariant)
        val slot = (size.width - gutter) / count
        val gap = 3.dp.toPx()
        val barWidth = slot - gap
        for (i in 0 until count) {
            val barHeight = (chartHeight * heights[i] * scales[i]).coerceAtMost(chartHeight)
            val color = when {
                i == selected -> scheme.primary
                i == peak -> scheme.tertiary
                values[i] > 0 -> scheme.primaryContainer
                else -> scheme.surfaceContainerHighest
            }
            drawRoundRect(
                color,
                Offset(gutter + i * slot + gap / 2, top + chartHeight - barHeight),
                Size(barWidth, barHeight),
                CornerRadius(barWidth / 2),
            )
            if (i in EqualizerMath.labeledHours) {
                val layout = measurer.measure("%02d".format(i), labelStyle)
                val x = (gutter + i * slot + slot / 2 - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(x, top + chartHeight + 8.dp.toPx()))
            }
        }
    }
}
