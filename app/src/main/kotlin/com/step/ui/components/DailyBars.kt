package com.step.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.ui.components.charts.BarChartMath
import com.step.ui.components.charts.ChartAxisMath
import com.step.ui.components.charts.drawYAxis
import com.step.ui.components.charts.rememberYGutter
import com.step.ui.theme.card
import kotlin.math.max
import kotlin.math.min

object DailyBarsMath {
    private const val MIN_SCALE = 12_000f
    private const val MAX_GOAL_POSITION = 0.92f

    fun scaleMax(values: List<Int>, goal: Int): Float =
        max(max(goal * 1.2f, (values.maxOrNull() ?: 0) * 1.12f), MIN_SCALE)

    fun goalPosition(goal: Int, scaleMax: Float): Float = min(MAX_GOAL_POSITION, goal / scaleMax)

    fun heightFraction(steps: Int, scaleMax: Float): Float = if (steps > 0) max(0.06f, steps / scaleMax) else 0.03f
}

@Composable
fun DailyBars(
    values: List<Int>,
    labels: List<String>,
    goal: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = scheme.onSurfaceVariant)
    val tagStyle = TextStyle(fontSize = MaterialTheme.typography.labelSmall.fontSize, fontWeight = FontWeight.ExtraBold, color = scheme.tertiary)
    val count = values.size
    val axis = ChartAxisMath.axis(DailyBarsMath.scaleMax(values, goal))
    val scaleMax = axis.top
    val gutter = rememberYGutter()
    val heights = List(count) { i ->
        animateFloatAsState(DailyBarsMath.heightFraction(values[i], scaleMax), motion.defaultSpatialSpec(), label = "day").value
    }
    val widths = List(count) { i ->
        animateFloatAsState(if (i == selected) 1.1f else 1f, motion.fastSpatialSpec(), label = "daySelected").value
    }
    val currentOnSelect by rememberUpdatedState(onSelect)

    Canvas(
        modifier
            .fillMaxWidth()
            .height(190.dp)
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(count, gutter) {
                detectTapGestures { offset ->
                    BarChartMath.indexAt(offset.x - gutter, size.width - gutter, count)?.let(currentOnSelect)
                }
            },
    ) {
        if (count == 0) return@Canvas
        val labelHeight = measurer.measure("0", labelStyle).size.height + 8.dp.toPx()
        val top = 22.dp.toPx()
        val chartHeight = size.height - labelHeight - top
        drawYAxis(measurer, labelStyle, axis, gutter, top, chartHeight, scheme.outlineVariant)
        val slot = (size.width - gutter) / count
        val pillarWidth = min(34.dp.toPx(), slot - 6.dp.toPx())
        val goalY = top + chartHeight * (1f - DailyBarsMath.goalPosition(goal, scaleMax))

        for (i in 0 until count) {
            val barHeight = chartHeight * heights[i]
            val color = when {
                i == selected -> scheme.primary
                goal > 0 && values[i] >= goal -> scheme.tertiary
                values[i] > 0 -> scheme.primaryContainer
                else -> scheme.surfaceContainerHighest
            }
            val left = gutter + i * slot + (slot - pillarWidth) / 2
            scale(widths[i], 1f, pivot = Offset(left + pillarWidth / 2, top + chartHeight)) {
                drawRoundRect(color, Offset(left, top + chartHeight - barHeight), Size(pillarWidth, barHeight), CornerRadius(10.dp.toPx()))
            }
            labels.getOrNull(i)?.takeIf { it.isNotEmpty() }?.let { label ->
                val layout = measurer.measure(label, labelStyle)
                val x = (gutter + i * slot + slot / 2 - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(x, top + chartHeight + 8.dp.toPx()))
            }
        }

        drawLine(
            scheme.tertiary,
            Offset(gutter, goalY),
            Offset(size.width, goalY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
        )
        val tag = measurer.measure(Formatters.steps(goal), tagStyle)
        val tagX = size.width - tag.size.width - 6.dp.toPx()
        val tagY = goalY - tag.size.height - 2.dp.toPx()
        drawRoundRect(
            scheme.card,
            Offset(tagX - 6.dp.toPx(), tagY - 1.dp.toPx()),
            Size(tag.size.width + 12.dp.toPx(), tag.size.height + 2.dp.toPx()),
            CornerRadius(20.dp.toPx()),
        )
        drawText(tag, topLeft = Offset(tagX, tagY))
    }
}
