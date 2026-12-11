package com.step.ui.today

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidMathTest {
    @Test
    fun baselineRisesWithTheFillRatio() {
        val h = LiquidMath.DESIGN_HEIGHT
        assertEquals(h - 10f, LiquidMath.waveBaseline(0f, h), 1e-4f)
        assertEquals(h - 0.86f * h - 10f, LiquidMath.waveBaseline(1f, h), 1e-4f)
        assertTrue(LiquidMath.waveBaseline(0.8f, h) < LiquidMath.waveBaseline(0.4f, h))
    }

    @Test
    fun waveStaysNearItsBaseline() {
        val amp = 11f
        for (x in 0..720 step 12) {
            val y = LiquidMath.waveY(x.toFloat(), 200f, amp, 0.011f, 1.3f, 0f)
            assertTrue(kotlin.math.abs(y - 200f) <= amp * 1.45f + 1e-3f)
        }
    }

    @Test
    fun sloshWidensTheWave() {
        val calm = (0..720 step 6).maxOf { kotlin.math.abs(LiquidMath.waveY(it.toFloat(), 0f, 10f, 0.011f, 0.5f, 0f)) }
        val splashed = (0..720 step 6).maxOf { kotlin.math.abs(LiquidMath.waveY(it.toFloat(), 0f, 10f, 0.011f, 0.5f, 20f)) }
        assertTrue(splashed > calm)
    }

    @Test
    fun phaseMovesTheWave() {
        assertNotEquals(
            LiquidMath.waveY(100f, 0f, 10f, 0.011f, 0f, 0f),
            LiquidMath.waveY(100f, 0f, 10f, 0.011f, 1f, 0f),
        )
    }

    @Test
    fun sloshImpulseDependsOnHowManyStepsArrived() {
        assertEquals(9f, LiquidMath.sloshAmplitude(0f, 20), 0f)
        assertEquals(18f, LiquidMath.sloshAmplitude(0f, 500), 0f)
        assertEquals(LiquidMath.MAX_SLOSH, LiquidMath.sloshAmplitude(20f, 500), 0f)
    }

    @Test
    fun confettiIsDeterministicAndFullSized() {
        val a = Confetti()
        val b = Confetti()
        assertEquals(38, a.particles.size)
        assertEquals(a.particles.map { it.vx }, b.particles.map { it.vx })
        assertEquals(19, a.particles.count { it.primary })
    }

    @Test
    fun particlesStartAtTheOriginAndFlyOutward() {
        val c = Confetti()
        val origin = Offset(360f, 208f)
        assertEquals(origin, c.position(c.particles[0], 0f, origin))
        val end = c.position(c.particles[0], 1f, origin)
        assertNotEquals(origin, end)
        assertTrue(kotlin.math.abs(end.x - origin.x) > 20f)
    }

    @Test
    fun gravityPullsParticlesDownOverTime() {
        val c = Confetti()
        val p = Confetti.Particle(0f, -3f, 5f, true)
        val early = c.position(p, 0.2f, Offset.Zero).y
        val late = c.position(p, 1f, Offset.Zero).y
        assertTrue(late > early)
    }

    @Test
    fun particlesFadeAndShrinkToNothing() {
        val c = Confetti()
        val p = c.particles[3]
        assertEquals(1f, c.life(0f), 0f)
        assertEquals(0f, c.life(1f), 0f)
        assertEquals(p.radius, c.radius(p, 0f), 1e-6f)
        assertEquals(0f, c.radius(p, 1f), 1e-6f)
        assertEquals(0f, c.life(5f), 0f)
    }
}
