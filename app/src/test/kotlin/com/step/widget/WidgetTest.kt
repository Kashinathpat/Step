package com.step.widget

import android.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.DayStats
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

class WidgetDataTest {
    @Test
    fun buildsFromDayStats() {
        val data = WidgetData.from(DayStats(6_543, 4_900.0, 151.7, 0, emptyList()), 8_000)
        assertEquals(6_543, data.steps)
        assertEquals(8_000, data.goal)
        assertEquals(4_900.0, data.distanceMeters, 0.0)
        assertEquals(0.818f, data.progress, 0.001f)
    }

    @Test
    fun progressIsClampedAndSafe() {
        assertEquals(1f, WidgetData(12_000, 8_000, 0.0, 0.0).progress, 0f)
        assertEquals(0f, WidgetData(100, 0, 0.0, 0.0).progress, 0f)
        assertEquals(0f, WidgetData.EMPTY.progress, 0f)
    }

    @Test
    fun sweepAngles() {
        assertEquals(0f, WidgetRing.sweepDegrees(0f), 0f)
        assertEquals(0f, WidgetRing.sweepDegrees(-1f), 0f)
        assertEquals(180f, WidgetRing.sweepDegrees(0.5f), 0f)
        assertEquals(360f, WidgetRing.sweepDegrees(3f), 0f)
        assertEquals(8f, WidgetRing.sweepDegrees(0.001f), 0f)
    }

    @Test
    fun throttleAllowsOneUpdatePerInterval() {
        var now = 1_000L
        val throttle = UpdateThrottle(30_000) { now }
        assertTrue(throttle.tryAcquire())
        now += 29_999
        assertFalse(throttle.tryAcquire())
        now += 1
        assertTrue(throttle.tryAcquire())
        assertFalse(throttle.tryAcquire())
    }

    @Test
    fun throttleAllowsFirstCallEvenAtTimeZero() {
        assertTrue(UpdateThrottle(30_000) { 0L }.tryAcquire())
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RingRendererTest {
    private val track = Color.rgb(10, 20, 30)
    private val progress = Color.rgb(200, 100, 50)

    @Test
    fun bitmapHasExpectedSize() {
        val bitmap = RingRenderer.render(0.3f, track, progress)
        assertEquals(RingRenderer.SIZE_PX, bitmap.width)
        assertEquals(RingRenderer.SIZE_PX, bitmap.height)
    }

    @Test
    fun halfProgressColorsRightSideOnly() {
        val bitmap = RingRenderer.render(0.5f, track, progress)
        val mid = RingRenderer.SIZE_PX / 2
        val edge = 14
        assertEquals(progress, bitmap.getPixel(RingRenderer.SIZE_PX - edge, mid))
        assertEquals(track, bitmap.getPixel(edge, mid))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(mid, mid))
    }

    @Test
    fun emptyProgressIsAllTrack() {
        val bitmap = RingRenderer.render(0f, track, progress)
        val mid = RingRenderer.SIZE_PX / 2
        assertEquals(track, bitmap.getPixel(RingRenderer.SIZE_PX - 14, mid))
        assertEquals(track, bitmap.getPixel(mid, 14))
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StepWidgetContentTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val data = WidgetData(6_543, 8_000, 4_900.0, 151.7)

    @Test
    fun smallWidgetShowsStepsOnly() = runTest {
        runGlanceAppWidgetUnitTest {
            setContext(context)
            setAppWidgetSize(SMALL_WIDGET)
            provideComposable { GlanceTheme { StepWidgetContent(data) } }
            onNode(hasText("6,543")).assertExists()
            onNode(hasText("steps")).assertExists()
            onNode(hasText("4.90 km")).assertDoesNotExist()
        }
    }

    @Test
    fun mediumWidgetAddsGoalDistanceAndCalories() = runTest {
        runGlanceAppWidgetUnitTest {
            setContext(context)
            setAppWidgetSize(MEDIUM_WIDGET)
            provideComposable { GlanceTheme { StepWidgetContent(data) } }
            onNode(hasText("6,543")).assertExists()
            onNode(hasText("of 8,000 steps")).assertExists()
            onNode(hasText("4.90 km")).assertExists()
            onNode(hasText("151 kcal")).assertExists()
        }
    }

    @Test
    fun widgetWithNoStepsStillRenders() = runTest {
        runGlanceAppWidgetUnitTest {
            setContext(context)
            setAppWidgetSize(MEDIUM_WIDGET)
            provideComposable { GlanceTheme { StepWidgetContent(WidgetData.EMPTY) } }
            onNode(hasText("0.00 km")).assertExists()
            onNode(hasText("0 kcal")).assertExists()
            onNode(hasText("of 8,000 steps")).assertExists()
        }
    }

    @Test
    fun widthBetweenSizesPicksCompactLayout() = runTest {
        runGlanceAppWidgetUnitTest {
            setContext(context)
            setAppWidgetSize(androidx.compose.ui.unit.DpSize(180.dp, 110.dp))
            provideComposable { GlanceTheme { StepWidgetContent(data) } }
            onNode(hasText("4.90 km")).assertDoesNotExist()
        }
    }
}
