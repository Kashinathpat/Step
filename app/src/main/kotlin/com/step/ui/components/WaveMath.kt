package com.step.ui.components

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

data class Laps(val first: Float, val current: Float, val completed: Int) {
    val currentIsTertiary: Boolean get() = completed % 2 == 1

    companion object {
        fun of(progress: Float): Laps {
            val p = progress.coerceAtLeast(0f)
            if (p < 1f) return Laps(p, 0f, 0)
            val completed = floor(p).toInt()
            val rest = p - completed
            return Laps(1f, if (rest > MIN_LAP) rest else 0f, completed)
        }

        private const val MIN_LAP = 0.004f
    }
}

object WaveMath {
    const val FULL_TURN = (2 * PI).toFloat()
    private const val CALM_START = 0.05f

    // The wave grows in over the first few percent so a short arc does not look like a scribble.
    fun ringAmplitude(progress: Float, amplitude: Float): Float =
        if (progress < CALM_START) amplitude * (progress / CALM_START).coerceAtLeast(0f) else amplitude

    fun ringRadius(radius: Float, amplitude: Float, waves: Int, angle: Float, phase: Float): Float =
        radius + amplitude * sin(waves * angle + phase)

    fun lineY(x: Float, amplitude: Float, wavelength: Float, phase: Float): Float =
        amplitude * sin(x / wavelength * FULL_TURN + phase)
}
