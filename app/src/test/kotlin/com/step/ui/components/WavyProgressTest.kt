package com.step.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.MotionMode
import com.step.domain.ThemeMode
import com.step.ui.theme.StepPalettes
import com.step.ui.theme.StepTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

class WaveMathTest {
    @Test
    fun beforeTheGoalThereIsOnlyTheFirstLap() {
        assertEquals(Laps(0.8f, 0f, 0), Laps.of(0.8f))
        assertEquals(Laps(0f, 0f, 0), Laps.of(-1f))
    }

    @Test
    fun exactlyAtTheGoalTheRingIsFullWithNoSecondLap() {
        assertEquals(Laps(1f, 0f, 1), Laps.of(1f))
    }

    @Test
    fun lapsAlternateColors() {
        assertTrue(Laps.of(1.35f).currentIsTertiary)
        assertEquals(0.35f, Laps.of(1.35f).current, 0.001f)
        assertFalse(Laps.of(2.6f).currentIsTertiary)
        assertEquals(12, Laps.of(12.8f).completed)
        assertFalse(Laps.of(12.8f).currentIsTertiary)
    }

    @Test
    fun theWaveGrowsInOverTheFirstFivePercent() {
        assertEquals(0f, WaveMath.ringAmplitude(0f, 5f), 0f)
        assertEquals(2.5f, WaveMath.ringAmplitude(0.025f, 5f), 0.001f)
        assertEquals(5f, WaveMath.ringAmplitude(0.05f, 5f), 0f)
        assertEquals(5f, WaveMath.ringAmplitude(1f, 5f), 0f)
    }

    @Test
    fun aFullRingJoinsWithoutAStep() {
        val start = WaveMath.ringRadius(130f, 5f, 18, 0f, 1.1f)
        assertEquals(start, WaveMath.ringRadius(130f, 5f, 18, WaveMath.FULL_TURN, 1.1f), 0.01f)
    }

    @Test
    fun theLineRepeatsEveryWavelength() {
        assertEquals(WaveMath.lineY(5f, 3.5f, 32f, 0f), WaveMath.lineY(37f, 3.5f, 32f, 0f), 0.001f)
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WavyProgressTest {
    @get:Rule
    val rule = createComposeRule()

    private val scheme = StepPalettes.scheme(Accent.OLIVE, false)
    private var progress by mutableFloatStateOf(0f)

    private fun count(color: Color): Int {
        rule.waitForIdle()
        val map = rule.onNodeWithTag("target").captureToImage().toPixelMap()
        return (0 until map.width).sumOf { x -> (0 until map.height).count { y -> map[x, y].toArgb() == color.toArgb() } }
    }

    private fun showRing(motion: MotionMode = MotionMode.EXPRESSIVE) = rule.setContent {
        StepTheme(Appearance(ThemeMode.LIGHT, Accent.OLIVE, motion)) { WavyRing({ progress }, Modifier.size(200.dp).testTag("target")) }
    }

    @Test
    fun theRingGrowsWithProgress() {
        showRing()
        progress = 0.2f
        val some = count(scheme.primary)
        progress = 0.8f
        assertTrue(count(scheme.primary) > some * 2)
        assertEquals(0, count(scheme.tertiary))
    }

    @Test
    fun theSecondLapIsTertiaryOverAFullPrimaryRing() {
        showRing()
        progress = 1.4f
        assertTrue(count(scheme.tertiary) > 100)
        assertTrue(count(scheme.primary) > 100)
    }

    @Test
    fun aZeroRingStillShowsItsStartingDot() {
        showRing()
        assertTrue(count(scheme.primary) in 1..400)
    }

    @Test
    fun standardMotionStillDrawsTheRing() {
        showRing(MotionMode.STANDARD)
        progress = 0.5f
        assertTrue(count(scheme.primary) > 100)
    }

    @Test
    fun theLineShowsTheExtraLapInTertiary() {
        rule.setContent { StepTheme(Appearance(ThemeMode.LIGHT)) { WavyLine({ progress }, Modifier.testTag("target")) } }
        progress = 0.5f
        assertEquals(0, count(scheme.tertiary))
        progress = 1.5f
        assertTrue(count(scheme.tertiary) > 100)
    }
}
