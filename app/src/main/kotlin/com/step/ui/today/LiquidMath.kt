package com.step.ui.today

import androidx.compose.ui.geometry.Offset
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

object LiquidMath {
    const val DESIGN_WIDTH = 720f
    const val DESIGN_HEIGHT = 496f
    private const val FILL_SPAN = 0.86f
    private const val BOTTOM_MARGIN = 10f

    fun waveBaseline(fillRatio: Float, height: Float): Float = height - fillRatio * (height * FILL_SPAN) - BOTTOM_MARGIN

    fun waveY(x: Float, baseline: Float, amplitude: Float, frequency: Float, phase: Float, slosh: Float): Float =
        baseline +
            sin(x * frequency + phase) * (amplitude + slosh * 0.45f) +
            cos(x * frequency * 0.55f - phase * 0.8f) * (amplitude * 0.45f)

    fun sloshAmplitude(current: Float, stepDelta: Int): Float = min(MAX_SLOSH, current + if (stepDelta > 200) 18f else 9f)

    const val MAX_SLOSH = 26f
}

class Confetti(seed: Int = 7, val count: Int = 38) {
    class Particle(val vx: Float, val vy: Float, val radius: Float, val primary: Boolean)

    val particles: List<Particle>

    init {
        val random = Random(seed)
        particles = List(count) { i ->
            val angle = (2 * PI * i / count + random.nextDouble() * 0.2).toFloat()
            val speed = 3f + random.nextFloat() * 7f
            Particle(cos(angle) * speed, sin(angle) * speed - 2.5f, 4f + random.nextFloat() * 4.5f, i % 2 == 0)
        }
    }

    fun position(p: Particle, t: Float, origin: Offset): Offset {
        val frames = t.coerceIn(0f, 1f) * DURATION_FRAMES
        return Offset(origin.x + p.vx * frames, origin.y + p.vy * frames + GRAVITY * frames * (frames - 1f) / 2f)
    }

    fun life(t: Float): Float = max(0f, 1f - t.coerceIn(0f, 1f))

    fun radius(p: Particle, t: Float): Float = p.radius * life(t)

    companion object {
        const val DURATION_FRAMES = 45f
        const val GRAVITY = 0.22f
        const val DURATION_MILLIS = 750
    }
}
