package com.step.ui.components

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

const val TRACK_ALPHA = 0.28f

enum class RingSpec(val size: Float, val radius: Float, val amplitude: Float, val waves: Int, val gapDegrees: Float, val lapMargin: Float) {
    HERO(316f, 130f, 5f, 18, 8f, 12f),
    WIDGET(300f, 128f, 7f, 12, 11f, 16f),
}

fun DrawScope.drawWavyRing(
    spec: RingSpec,
    progress: Float,
    strokeWidth: Float,
    wavy: Boolean,
    phase: Float,
    scheme: ColorScheme,
    background: Color,
    path: Path,
) {
    val scale = min(size.width, size.height) / spec.size
    val laps = Laps.of(progress)
    val stroke = Stroke(strokeWidth * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val amplitude = if (wavy) spec.amplitude else 0f

    fun ring(fraction: Float, amount: Float): Path = path.apply {
        rewind()
        val steps = max(2, (fraction * 180).toInt())
        for (i in 0..steps) {
            val angle = fraction * WaveMath.FULL_TURN * i / steps
            val r = scale * WaveMath.ringRadius(spec.radius, amount, spec.waves, angle, phase)
            val x = center.x + r * sin(angle)
            val y = center.y - r * cos(angle)
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        if (fraction >= 1f) close()
    }

    val lap = if (laps.currentIsTertiary) scheme.tertiary else scheme.primary
    val under = if (laps.completed > 0 && !laps.currentIsTertiary) scheme.tertiary else scheme.primary
    if (laps.completed == 0) {
        val start = laps.first * 360f + spec.gapDegrees
        val sweep = 360f - spec.gapDegrees - start
        if (sweep > 1f) {
            val r = spec.radius * scale
            drawArc(
                scheme.primary, start - 90f, sweep, false,
                Offset(center.x - r, center.y - r), Size(r * 2, r * 2), TRACK_ALPHA, stroke,
            )
        }
    }
    drawPath(ring(max(0.003f, laps.first), WaveMath.ringAmplitude(laps.first, amplitude)), under, style = stroke)
    if (laps.current > 0f) {
        ring(laps.current, amplitude)
        drawPath(path, background, style = Stroke((strokeWidth + spec.lapMargin) * scale, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, lap, style = stroke)
    }
}
