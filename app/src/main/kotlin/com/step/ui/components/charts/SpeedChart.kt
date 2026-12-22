package com.step.ui.components.charts

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.ui.theme.card
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

object SpeedChartMath {
    private const val MIN_TOP = 8f

    fun top(values: List<Float>): Float = max(MIN_TOP, ceil((values.maxOrNull() ?: 0f) * 1.2f))

    fun nearestIndex(x: Float, width: Float, count: Int): Int? = when {
        count <= 0 || width <= 0f || x < 0f || x > width -> null
        count == 1 -> 0
        else -> (x / (width / (count - 1))).roundToInt().coerceIn(0, count - 1)
    }
}

@Composable
fun SpeedChart(values: List<Float>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val currentOnSelect by rememberUpdatedState(onSelect)
    val count = values.size
    Canvas(
        modifier
            .fillMaxWidth()
            .height(112.dp)
            .semantics { contentDescription = "Speed along the walk" }
            .pointerInput(count) { detectTapGestures { SpeedChartMath.nearestIndex(it.x, size.width.toFloat(), count)?.let(currentOnSelect) } }
            .pointerInput(count) {
                detectHorizontalDragGestures { change, _ ->
                    SpeedChartMath.nearestIndex(change.position.x, size.width.toFloat(), count)?.let(currentOnSelect)
                }
            },
    ) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 5.dp.toPx()))
        for (y in listOf(1f, size.height / 2)) drawLine(scheme.outlineVariant, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(), pathEffect = dash)
        if (count == 0) return@Canvas
        val top = SpeedChartMath.top(values)
        val inset = 8.dp.toPx()
        fun at(i: Int) = Offset(
            if (count == 1) size.width / 2 else inset + (size.width - inset * 2) * i / (count - 1),
            size.height * (1f - values[i] / top),
        )
        val line = Path().apply { for (i in 0 until count) at(i).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } }
        val area = Path().apply {
            addPath(line)
            lineTo(at(count - 1).x, size.height)
            lineTo(at(0).x, size.height)
            close()
        }
        drawPath(area, scheme.primaryContainer, alpha = 0.55f)
        drawPath(line, scheme.primary, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (selected in 0 until count) {
            drawCircle(scheme.card, 10.dp.toPx(), at(selected))
            drawCircle(scheme.primary, 6.5.dp.toPx(), at(selected))
        }
    }
}
