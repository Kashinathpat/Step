package com.step.ui.components.charts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

object LineChartMath {
    fun nearestIndex(x: Float, width: Float, count: Int): Int? {
        if (count <= 0 || width <= 0f || x < 0f || x > width) return null
        if (count == 1) return 0
        return (x / (width / (count - 1))).roundToInt().coerceIn(0, count - 1)
    }
}

@Composable
fun LineChart(
    values: List<Float>,
    xLabels: List<String>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selectedIndex: Int? = null,
    onSelect: (Int) -> Unit = {},
    lineColor: Color = MaterialTheme.colorScheme.primary,
    gridColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val animated = values.mapIndexed { i, v -> key(i) { animateFloatAsState(v, spec, label = "point").value } }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val count = values.size

    Canvas(
        modifier
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun pick(x: Float) {
                        LineChartMath.nearestIndex(x, size.width.toFloat(), count)?.let(currentOnSelect)
                    }
                    pick(down.position.x)
                    horizontalDrag(down.id) { change ->
                        change.consume()
                        pick(change.position.x)
                    }
                }
            }
    ) {
        if (count == 0) return@Canvas
        val labelHeight = measurer.measure("0", labelStyle).size.height + 6.dp.toPx()
        val chartHeight = size.height - labelHeight
        val top = 6.dp.toPx()
        val usable = chartHeight - top
        val maxValue = BarChartMath.niceMax(max(values.max(), 0f))
        val stepX = if (count > 1) size.width / (count - 1) else 0f
        fun pointAt(i: Int) = Offset(
            if (count > 1) i * stepX else size.width / 2f,
            top + usable - (animated[i] / maxValue).coerceIn(0f, 1f) * usable,
        )

        drawLine(gridColor, Offset(0f, chartHeight), Offset(size.width, chartHeight), strokeWidth = 2.dp.toPx())
        drawLine(gridColor, Offset(0f, top), Offset(size.width, top), strokeWidth = 1.dp.toPx())

        if (count > 1) {
            val line = Path().apply {
                moveTo(pointAt(0).x, pointAt(0).y)
                for (i in 1 until count) lineTo(pointAt(i).x, pointAt(i).y)
            }
            val area = Path().apply {
                addPath(line)
                lineTo(pointAt(count - 1).x, chartHeight)
                lineTo(pointAt(0).x, chartHeight)
                close()
            }
            drawPath(area, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.32f), lineColor.copy(alpha = 0f)), top, chartHeight))
            drawPath(line, lineColor, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }

        selectedIndex?.takeIf { it in 0 until count }?.let { i ->
            val p = pointAt(i)
            drawLine(lineColor.copy(alpha = 0.4f), Offset(p.x, top), Offset(p.x, chartHeight), strokeWidth = 1.5.dp.toPx())
            drawCircle(lineColor, 6.dp.toPx(), p)
            drawCircle(Color.White.copy(alpha = 0.9f), 2.5.dp.toPx(), p)
        }

        xLabels.forEachIndexed { i, label ->
            if (label.isEmpty() || i >= count) return@forEachIndexed
            val layout = measurer.measure(label, labelStyle)
            val x = (pointAt(i).x - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
            drawText(layout, topLeft = Offset(x, chartHeight + 6.dp.toPx()))
        }
    }
}
