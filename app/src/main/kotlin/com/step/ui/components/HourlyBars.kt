package com.step.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.ui.components.charts.BarChartMath
import com.step.ui.theme.LocalStepColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

object HourlyMath {
    val labeledHours = setOf(0, 6, 12, 18, 23)

    fun heightFraction(value: Int, peak: Int): Float = value.toFloat() / max(1, peak)

    fun magnet(index: Int, selected: Int?, dragging: Boolean): Float {
        val distance = if (selected == null) Int.MAX_VALUE else abs(index - selected)
        return if (dragging && distance <= 2) 1.28f - distance * 0.1f else 1f
    }

    fun callout(hour: Int, steps: Int): String =
        "%02d:00\u2013%02d:00 \u00B7 %s".format(hour, (hour + 1) % 24, Formatters.steps(steps))
}

@Composable
fun HourlyBars(values: List<Int>, selected: Int?, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val mid = LocalStepColors.current.accentMid
    val motion = MaterialTheme.motionScheme
    val tick = rememberTick()
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant)
    var dragging by remember { mutableStateOf(false) }
    val count = values.size
    val peak = values.maxOrNull() ?: 0
    val heights = List(count) { i -> animateFloatAsState(HourlyMath.heightFraction(values[i], peak), motion.defaultSpatialSpec(), label = "bar") }
    val scales = List(count) { i -> animateFloatAsState(HourlyMath.magnet(i, selected, dragging), motion.fastSpatialSpec(), label = "magnet") }
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    fun pick(x: Float, width: Int) {
        BarChartMath.indexAt(x, width.toFloat(), count)?.let {
            if (it != currentSelected) tick()
            currentOnSelect(it)
        }
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(142.dp)
            .semantics {
                contentDescription = "Hourly steps chart, ${Formatters.steps(values.sum())} steps in total"
                if (selected != null) stateDescription = HourlyMath.callout(selected, values[selected])
                progressBarRangeInfo = ProgressBarRangeInfo((selected ?: 0).toFloat(), 0f..(count - 1).coerceAtLeast(0).toFloat(), (count - 2).coerceAtLeast(0))
                setProgress { hour ->
                    val target = hour.roundToInt().coerceIn(values.indices)
                    if (target != selected) onSelect(target)
                    target != selected
                }
            }
            .pointerInput(count) { detectTapGestures { pick(it.x, size.width) } }
            .pointerInput(count) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true; pick(it.x, size.width) },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                ) { change, _ -> pick(change.position.x, size.width) }
            },
    ) {
        if (count == 0) return@Canvas
        val chartHeight = 116.dp.toPx()
        val gap = 3.dp.toPx()
        val slot = (size.width + gap) / count
        val barWidth = slot - gap
        for (i in 0 until count) {
            val barHeight = (chartHeight * heights[i].value * scales[i].value).coerceIn(6.dp.toPx(), chartHeight)
            val color = when {
                i == selected -> scheme.primary
                values[i] > 0 -> mid
                else -> scheme.surfaceContainerHighest
            }
            val corner = (if (i == selected) 8.dp else 5.dp).toPx().coerceAtMost(barWidth / 2)
            drawRoundRect(color, Offset(i * slot, chartHeight - barHeight), Size(barWidth, barHeight), CornerRadius(corner))
            if (i in HourlyMath.labeledHours) {
                val layout = measurer.measure("%02d".format(i), labelStyle)
                val x = (i * slot + barWidth / 2 - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(x, chartHeight + 8.dp.toPx()))
            }
        }
    }
}
