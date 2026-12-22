package com.step.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.step.ui.theme.LocalWavy
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

@Composable
private fun wavePhase(moving: Boolean, turnMillis: Int): State<Float> {
    if (!moving) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition(label = "wave")
        .animateFloat(0f, -WaveMath.FULL_TURN, infiniteRepeatable(tween(turnMillis, easing = LinearEasing)), label = "phase")
}

@Composable
fun WavyRing(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.primaryContainer,
    strokeWidth: Float = 13f,
) {
    val scheme = MaterialTheme.colorScheme
    val wavy = LocalWavy.current
    val phase = wavePhase(wavy, 2_990)
    val path = remember { Path() }
    Canvas(modifier) {
        drawWavyRing(RingSpec.HERO, progress(), strokeWidth, wavy, phase.value, scheme, background, path)
    }
}

@Composable
fun WavyLine(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    background: Color = MaterialTheme.colorScheme.primaryContainer,
    moving: Boolean = true,
    strokeWidth: Dp = 8.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val wavy = LocalWavy.current && moving
    val phase = wavePhase(wavy, 1_995)
    val amplitude by animateFloatAsState(if (wavy) 3.5f else 0f, MaterialTheme.motionScheme.slowEffectsSpec(), label = "amplitude")
    val path = remember { Path() }
    Canvas(modifier.fillMaxWidth().height(24.dp)) {
        val inset = strokeWidth.toPx() / 2 + 1.dp.toPx()
        val width = size.width - inset * 2
        val p = progress().coerceAtLeast(0f)
        val stroke = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val filled = width * min(1f, p)

        val trackStart = inset + filled + strokeWidth.toPx() * 1.6f
        if (p < 1f && trackStart < size.width - inset) {
            drawLine(
                scheme.primary, Offset(trackStart, center.y), Offset(size.width - inset, center.y),
                strokeWidth.toPx(), StrokeCap.Round, alpha = TRACK_ALPHA,
            )
        }
        wave(path, inset, filled, amplitude, phase.value)
        drawPath(path, scheme.primary, style = stroke)
        if (p > 1.003f) {
            wave(path, inset, width * min(1f, p - 1f), amplitude, phase.value)
            drawPath(path, background, style = Stroke(strokeWidth.toPx() * 2.1f, cap = StrokeCap.Round))
            drawPath(path, scheme.tertiary, style = stroke)
        }
    }
}

private fun DrawScope.wave(path: Path, start: Float, length: Float, amplitude: Float, phase: Float) {
    path.rewind()
    val steps = max(1, ceil(length / 2.dp.toPx()).toInt())
    for (i in 0..steps) {
        val x = length * i / steps
        val y = center.y + WaveMath.lineY(x, amplitude.dp.toPx(), 32.dp.toPx(), phase)
        if (i == 0) path.moveTo(start + x, y) else path.lineTo(start + x, y)
    }
}
