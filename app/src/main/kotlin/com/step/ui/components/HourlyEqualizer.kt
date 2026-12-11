package com.step.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.ui.components.charts.BarChartMath
import kotlin.math.abs
import kotlin.math.max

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

    fun pillBias(selected: Int, count: Int): Float {
        val fraction = ((selected + 0.5f) / count).coerceIn(0.12f, 0.88f)
        return fraction * 2f - 1f
    }

    fun callout(hour: Int, steps: Int): String = "%02d:00 · %s steps".format(hour, Formatters.steps(steps))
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
    var dragging by remember { mutableStateOf(false) }
    val count = values.size
    val scaleMax = EqualizerMath.scaleMax(values)
    val peak = EqualizerMath.peakIndex(values)
    val heights = List(count) { i ->
        animateFloatAsState(EqualizerMath.heightFraction(values[i], scaleMax), motion.defaultSpatialSpec(), label = "bar").value
    }
    val scales = List(count) { i ->
        animateFloatAsState(EqualizerMath.magnet(i, selected, dragging), motion.fastSpatialSpec(), label = "magnet").value
    }
    val currentSelected by rememberUpdatedState(selected)
    val currentOnSelect by rememberUpdatedState(onSelect)

    Box(
        modifier
            .height(126.dp)
            .semantics { contentDescription = "Hourly steps chart, ${Formatters.steps(values.sum())} steps in total" }
            .pointerInput(count) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    fun pick(x: Float) {
                        BarChartMath.indexAt(x, size.width.toFloat(), count)?.let {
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
        Canvas(Modifier.fillMaxSize().padding(top = 22.dp)) {
            val slot = size.width / count
            val gap = 3.dp.toPx()
            val barWidth = slot - gap
            for (i in 0 until count) {
                val barHeight = (size.height * heights[i] * scales[i]).coerceAtMost(size.height)
                val color = when {
                    i == selected -> scheme.primary
                    i == peak -> scheme.tertiary
                    values[i] > 0 -> scheme.primaryContainer
                    else -> scheme.surfaceContainer
                }
                drawRoundRect(
                    color,
                    Offset(i * slot + gap / 2, size.height - barHeight),
                    Size(barWidth, barHeight),
                    CornerRadius(barWidth / 2),
                )
            }
        }
        AnimatedVisibility(
            visible = dragging,
            modifier = Modifier.align(BiasAlignment(EqualizerMath.pillBias(selected, count), -1f)),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
        ) {
            Surface(shape = CircleShape, color = scheme.primary, contentColor = scheme.onPrimary) {
                Text(
                    "%02d:00 · %s".format(selected, Formatters.steps(values.getOrElse(selected) { 0 })),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
fun HourAxisLabels(modifier: Modifier = Modifier) {
    val labeled = setOf(0, 6, 12, 18, 23)
    Row(modifier.fillMaxWidth().padding(top = 8.dp)) {
        for (hour in 0 until 24) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (hour in labeled) {
                    Text(
                        "%02d".format(hour),
                        Modifier.wrapContentWidth(unbounded = true),
                        softWrap = false,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
