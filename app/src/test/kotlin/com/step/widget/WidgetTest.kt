package com.step.widget

import android.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.peakIndex
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.DayStats
import com.step.domain.TodaySummary
import com.step.domain.ThemeMode
import com.step.domain.WidgetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

class TodaySummaryTest {
    private val hourly = List(24) { if (it == 18) 1_120 else if (it == 7) 560 else 0 }

    @Test
    fun buildsFromDayStats() {
        val data = TodaySummary.from(DayStats(6_543, 4_900.0, 151.7, 3_480_000, emptyList()), 8_000, hourly)
        assertEquals(6_543, data.steps)
        assertEquals(8_000, data.goal)
        assertEquals(4_900.0, data.distanceMeters, 0.0)
        assertEquals(3_480_000, data.activeMillis)
        assertEquals("58m", data.activeTime)
        assertEquals(0.818f, data.progress, 0.001f)
        assertEquals(hourly, data.hourly)
    }

    @Test
    fun progressIsClampedAndSafe() {
        assertEquals(1f, TodaySummary(12_000, 8_000, 0.0, 0.0).progress, 0f)
        assertEquals(0f, TodaySummary(100, 0, 0.0, 0.0).progress, 0f)
        assertEquals(0f, TodaySummary.EMPTY.progress, 0f)
    }

    @Test
    fun overflowIsTheShareBeyondTheGoal() {
        assertEquals(0f, TodaySummary(7_999, 8_000, 0.0, 0.0).overflow, 0f)
        assertEquals(0.5f, TodaySummary(12_000, 8_000, 0.0, 0.0).overflow, 0.001f)
        assertEquals(1f, TodaySummary(30_000, 8_000, 0.0, 0.0).overflow, 0f)
        assertEquals(0f, TodaySummary(100, 0, 0.0, 0.0).overflow, 0f)
    }

    @Test
    fun overflowStepsCountOnlyWhatIsOverTheGoal() {
        assertEquals(0, TodaySummary(7_999, 8_000, 0.0, 0.0).overflowSteps)
        assertEquals(3_500, TodaySummary(11_500, 8_000, 0.0, 0.0).overflowSteps)
        assertEquals(0, TodaySummary(500, 0, 0.0, 0.0).overflowSteps)
    }

    @Test
    fun percentIsNotCapped() {
        assertEquals(81, TodaySummary(6_543, 8_000, 0.0, 0.0).percent)
        assertEquals(150, TodaySummary(12_000, 8_000, 0.0, 0.0).percent)
        assertEquals(0, TodaySummary(100, 0, 0.0, 0.0).percent)
    }

    @Test
    fun goalIsReachedAtExactlyTheGoal() {
        assertFalse(TodaySummary(7_999, 8_000, 0.0, 0.0).reached)
        assertTrue(TodaySummary(8_000, 8_000, 0.0, 0.0).reached)
        assertFalse(TodaySummary(5, 0, 0.0, 0.0).reached)
    }

    @Test
    fun peakHourIsTheBusiestHour() {
        assertEquals(18, TodaySummary(1, 8_000, 0.0, 0.0, hourly = hourly).peakHour)
        assertNull(TodaySummary.EMPTY.peakHour)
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

class WidgetLayoutTest {
    @Test
    fun sizesMapToTheFourDesigns() {
        assertEquals(WidgetLayout.POCKET, WidgetLayout.forSize(DpSize(156.dp, 156.dp)))
        assertEquals(WidgetLayout.PILL, WidgetLayout.forSize(DpSize(328.dp, 72.dp)))
        assertEquals(WidgetLayout.HORIZON, WidgetLayout.forSize(DpSize(328.dp, 152.dp)))
        assertEquals(WidgetLayout.OVERVIEW, WidgetLayout.forSize(DpSize(328.dp, 236.dp)))
    }

    @Test
    fun narrowWidgetsAreAlwaysThePocketDesign() {
        assertEquals(WidgetLayout.POCKET, WidgetLayout.forSize(DpSize(110.dp, 300.dp)))
        assertEquals(WidgetLayout.POCKET, WidgetLayout.forSize(DpSize(150.dp, 60.dp)))
    }

    @Test
    fun boundariesAreInclusiveOfTheLargerDesign() {
        assertEquals(WidgetLayout.PILL, WidgetLayout.forSize(DpSize(320.dp, 99.dp)))
        assertEquals(WidgetLayout.HORIZON, WidgetLayout.forSize(DpSize(320.dp, 100.dp)))
        assertEquals(WidgetLayout.HORIZON, WidgetLayout.forSize(DpSize(320.dp, 189.dp)))
        assertEquals(WidgetLayout.OVERVIEW, WidgetLayout.forSize(DpSize(320.dp, 190.dp)))
        assertEquals(WidgetLayout.POCKET, WidgetLayout.forSize(DpSize(199.dp, 152.dp)))
        assertEquals(WidgetLayout.HORIZON, WidgetLayout.forSize(DpSize(200.dp, 152.dp)))
    }
}

@RunWith(AndroidJUnit4::class)
class WidgetPaletteTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun oliveUsesTheStudioColors() {
        val dark = WidgetPalettes.resolve(context, Appearance(ThemeMode.DARK, Accent.OLIVE), systemNight = false)
        assertEquals(Color.parseColor("#151811"), dark.surface)
        assertEquals(Color.parseColor("#C3E86C"), dark.primary)
        val light = WidgetPalettes.resolve(context, Appearance(ThemeMode.LIGHT, Accent.OLIVE), systemNight = true)
        assertEquals(Color.parseColor("#F3F4EA"), light.surface)
        assertEquals(Color.parseColor("#4A6708"), light.primary)
    }

    @Test
    fun systemThemeFollowsTheNightMode() {
        val appearance = Appearance(ThemeMode.SYSTEM, Accent.SAGE)
        assertEquals(Color.parseColor("#121814"), WidgetPalettes.resolve(context, appearance, systemNight = true).surface)
        assertEquals(Color.parseColor("#EFF5F0"), WidgetPalettes.resolve(context, appearance, systemNight = false).surface)
    }

    @Test
    fun explicitThemeIgnoresTheNightMode() {
        val dark = Appearance(ThemeMode.DARK, Accent.TEAL)
        assertEquals(
            WidgetPalettes.resolve(context, dark, systemNight = true).surface,
            WidgetPalettes.resolve(context, dark, systemNight = false).surface,
        )
    }

    @Test
    fun everyAccentAndThemeResolves() {
        Accent.entries.forEach { accent ->
            ThemeMode.entries.forEach { mode ->
                listOf(true, false).forEach { night ->
                    val palette = WidgetPalettes.resolve(context, Appearance(mode, accent), night)
                    assertNotEquals("$accent $mode", palette.surface, palette.textPrimary)
                    assertNotEquals("$accent $mode", palette.primary, palette.surface)
                }
            }
        }
    }

    @Test
    fun terracottaIsDerivedFromTheAppPalette() {
        val palette = WidgetPalettes.resolve(context, Appearance(ThemeMode.LIGHT, Accent.TERRACOTTA), systemNight = false)
        assertEquals(Color.parseColor("#A6411C"), palette.primary)
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RendererTest {
    private val palette = WidgetPalettes.resolve(
        ApplicationProvider.getApplicationContext(), Appearance(ThemeMode.DARK, Accent.OLIVE), systemNight = true,
    )
    private val density = 2f

    private fun vertical(progress: Float, overflow: Float = 0f) =
        TideRenderer.vertical(656, 304, density, 28f, progress, overflow, palette)

    @Test
    fun bitmapMatchesTheRequestedSize() {
        val bitmap = vertical(0.5f)
        assertEquals(656, bitmap.width)
        assertEquals(304, bitmap.height)
    }

    @Test
    fun cornersAreTransparentAndTheCardHasTheSurfaceColor() {
        val bitmap = vertical(0f)
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(0, 0))
        assertEquals(palette.surface, bitmap.getPixel(328, 150))
    }

    @Test
    fun emptyProgressLeavesTheCardUntinted() {
        val bitmap = vertical(0f)
        assertEquals(palette.surface, bitmap.getPixel(100, 290))
    }

    @Test
    fun progressTintsTheBottomAndLeavesTheTop() {
        val bitmap = vertical(0.6f)
        assertNotEquals(palette.surface, bitmap.getPixel(328, 290))
        assertEquals(palette.surface, bitmap.getPixel(328, 20))
    }

    @Test
    fun higherProgressRaisesTheTide() {
        fun tinted(progress: Float) = (0 until 304).count { y -> vertical(progress).getPixel(328, y) != palette.surface }
        assertTrue(tinted(0.8f) > tinted(0.3f))
    }

    @Test
    fun overflowAddsASecondTintOverAFullTide() {
        val plain = vertical(1f)
        val over = vertical(1f, overflow = 0.6f)
        assertNotEquals(plain.getPixel(328, 280), over.getPixel(328, 280))
    }

    @Test
    fun horizontalTideFillsFromTheLeft() {
        val bitmap = TideRenderer.horizontal(656, 144, density, 36f, 0.5f, 0f, palette)
        assertNotEquals(palette.surface, bitmap.getPixel(60, 72))
        assertEquals(palette.surface, bitmap.getPixel(600, 72))
    }

    @Test
    fun pulseDrawsOnlyWhereThereAreBars() {
        val values = List(12) { if (it == 6) 500 else 0 }
        val bitmap = PulseRenderer.render(values, 184, 52, density, 3f, false, palette)
        assertNotEquals(Color.TRANSPARENT, bitmap.getPixel(184 * 6 / 12 + 8, 5))
        assertNotEquals(Color.TRANSPARENT, bitmap.getPixel(184 * 2 / 12 + 8, 50))
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(184 * 2 / 12 + 8, 5))
    }

    @Test
    fun peakBarUsesTheAccentColorAndOverflowSwitchesToTheSecondary() {
        val values = List(12) { if (it == 6) 500 else 100 }
        val normal = PulseRenderer.render(values, 184, 52, density, 3f, false, palette)
        val over = PulseRenderer.render(values, 184, 52, density, 3f, true, palette)
        val x = 184 * 6 / 12 + 8
        assertEquals(palette.primary, normal.getPixel(x, 40))
        assertEquals(palette.secondary, over.getPixel(x, 40))
    }

    private fun chart(values: List<Int>, overflow: Boolean = false) =
        PulseRenderer.renderChart(values, 640, 124, density, overflow, palette)

    private val day = List(24) { if (it == 8) 740 else if (it == 18) 1_120 else 0 }

    @Test
    fun chartHasTheRequestedSize() {
        val bitmap = chart(day)
        assertEquals(640, bitmap.width)
        assertEquals(124, bitmap.height)
    }

    @Test
    fun chartDrawsYAxisLabelsInTheLeftGutter() {
        val bitmap = chart(day)
        val gutter = (PulseRenderer.CHART_GUTTER * density).toInt()
        val painted = (0 until bitmap.height).count { y -> (0 until gutter).any { x -> bitmap.getPixel(x, y) != Color.TRANSPARENT } }
        assertTrue("gutter rows painted: $painted", painted > 10)
    }

    @Test
    fun chartDrawsXAxisLabelsBelowTheBars() {
        val bitmap = chart(day)
        val labelTop = bitmap.height - (PulseRenderer.CHART_LABEL_ROW * density).toInt()
        val painted = (labelTop until bitmap.height).count { y -> (0 until bitmap.width).any { x -> bitmap.getPixel(x, y) != Color.TRANSPARENT } }
        assertTrue("label rows painted: $painted", painted > 4)
    }

    @Test
    fun chartPeakBarUsesTheAccentAndOverflowSwitchesToTheSecondary() {
        val gutter = PulseRenderer.CHART_GUTTER
        val slot = (640 / density - gutter) / 24
        val x = ((gutter + 18 * slot + slot / 2) * density).toInt()
        assertEquals(palette.primary, chart(day).getPixel(x, 90))
        assertEquals(palette.secondary, chart(day, overflow = true).getPixel(x, 90))
    }

    @Test
    fun chartOfNothingStillDrawsTheAxes() {
        val bitmap = chart(List(24) { 0 })
        val gutter = (PulseRenderer.CHART_GUTTER * density).toInt()
        assertTrue((0 until bitmap.height).any { y -> (0 until gutter).any { x -> bitmap.getPixel(x, y) != Color.TRANSPARENT } })
    }

    @Test
    fun emptyChartInputIsAnEmptyBitmap() {
        assertEquals(Color.TRANSPARENT, chart(emptyList()).getPixel(50, 50))
    }

    @Test
    fun emptyPulseIsAnEmptyBitmap() {
        val bitmap = PulseRenderer.render(emptyList(), 100, 40, density, 3f, false, palette)
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(50, 20))
    }
}

class PulseMathTest {
    @Test
    fun peakIsTheLargestPositiveBucket() {
        assertNull(List(12) { 0 }.peakIndex())
        assertEquals(3, listOf(0, 4, 2, 9, 1).peakIndex())
    }

    @Test
    fun bucketsSumNeighbouringHours() {
        val hourly = List(24) { it }
        assertEquals(listOf(1, 5, 9, 13), PulseRenderer.bucket(hourly, 12).take(4))
        assertEquals(24, PulseRenderer.bucket(hourly, 24).size)
        assertEquals(hourly.sum(), PulseRenderer.bucket(hourly, 12).sum())
    }

    @Test
    fun bucketHandlesDegenerateInput() {
        assertEquals(emptyList<Int>(), PulseRenderer.bucket(emptyList(), 12))
        assertEquals(emptyList<Int>(), PulseRenderer.bucket(List(24) { 1 }, 0))
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StepWidgetContentTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val palette = WidgetPalettes.resolve(context, Appearance(ThemeMode.DARK, Accent.OLIVE), systemNight = true)
    private val hourly = List(24) { if (it == 18) 1_120 else if (it == 7) 560 else 0 }
    private val data = TodaySummary(6_407, 10_000, 4_340.0, 224.4, 3_480_000, hourly)
    private val over = TodaySummary(13_500, 10_000, 9_100.0, 480.0, 7_200_000, hourly)

    private val pocket = DpSize(156.dp, 156.dp)
    private val pill = DpSize(328.dp, 72.dp)
    private val horizon = DpSize(328.dp, 152.dp)
    private val compact = DpSize(155.dp, 78.dp)
    private val overview = DpSize(328.dp, 236.dp)

    private fun run(size: DpSize, content: TodaySummary, options: WidgetOptions = WidgetOptions(), check: androidx.glance.appwidget.testing.unit.GlanceAppWidgetUnitTest.() -> Unit) = runTest {
        runGlanceAppWidgetUnitTest {
            setContext(context)
            setAppWidgetSize(size)
            provideComposable { StepWidgetContent(content, palette, options) }
            check()
        }
    }

    @Test
    fun horizonShowsStepsGoalBadgeAndTelemetry() = run(horizon, data) {
        onNode(hasText("6,407")).assertExists()
        onNode(hasText("of 10,000")).assertExists()
        onNode(hasText("64%")).assertExists()
        onNode(hasText("4.34 km")).assertExists()
        onNode(hasText("224 kcal")).assertExists()
        onNode(hasText("58m")).assertExists()
        onNode(hasText("Hourly pulse")).assertExists()
    }

    @Test
    fun horizonOverflowBadgeShowsTheExtraSteps() = run(horizon, over) {
        onNode(hasText("135% \u00B7 +3,500")).assertExists()
    }

    @Test
    fun horizonHidesThePulseStripWhenTurnedOff() = run(horizon, data, WidgetOptions(pulseStrip = false)) {
        onNode(hasText("Hourly pulse")).assertDoesNotExist()
        onNode(hasText("6,407")).assertExists()
    }

    @Test
    fun horizonShowsActiveTimeAsAPill() = run(horizon, data) {
        onNode(hasText("58m")).assertExists()
    }

    @Test
    fun noLayoutHasAWalkButton() {
        listOf(horizon, pocket, pill, overview, compact).forEach { size ->
            run(size, data) { onNode(hasContentDescription("Open walk")).assertDoesNotExist() }
        }
    }

    @Test
    fun pocketShowsTheCompactSummary() = run(pocket, data) {
        onNode(hasText("6,407")).assertExists()
        onNode(hasText("/ 10k steps")).assertExists()
        onNode(hasText("4.34 km \u00B7 224 kcal")).assertExists()
        onNode(hasText("64%")).assertExists()
        onNode(hasText("Hourly pulse")).assertDoesNotExist()
    }

    @Test
    fun pillShowsOneLineOfNumbers() = run(pill, data) {
        onNode(hasText("6,407")).assertExists()
        onNode(hasText("/ 10k steps")).assertExists()
        onNode(hasText("4.3 km")).assertExists()
        onNode(hasText("224")).assertExists()
        onNode(hasText("64%")).assertExists()
    }

    @Test
    fun narrowPillKeepsOnlyStepsAndPercent() = run(DpSize(230.dp, 72.dp), data) {
        onNode(hasText("6,407")).assertExists()
        onNode(hasText("64%")).assertExists()
        onNode(hasText("4.3 km")).assertDoesNotExist()
    }

    @Test
    fun compactPocketFitsTheShortTwoByOneSize() = run(compact, data) {
        onNode(hasText("6,407")).assertExists()
        onNode(hasText("/ 10k steps")).assertExists()
        onNode(hasText("64%")).assertExists()
        onNode(hasText("4.34 km \u00B7 224 kcal")).assertDoesNotExist()
    }

    @Test
    fun mediumPocketShowsNoTelemetryStrip() = run(DpSize(156.dp, 110.dp), data) {
        onNode(hasText("6,407")).assertExists()
        onNode(hasText("4.34 km \u00B7 224 kcal")).assertDoesNotExist()
    }

    @Test
    fun overviewAddsActiveTimeAndTheHourlyCard() = run(overview, data) {
        onNode(hasText("Today")).assertExists()
        onNode(hasText("6,407")).assertExists()
        onNode(hasText("/ 10,000")).assertExists()
        onNode(hasText("4.34 km")).assertExists()
        onNode(hasText("224 kcal")).assertExists()
        onNode(hasText("58m")).assertExists()
        onNode(hasText("Steps by hour")).assertExists()
        onNode(hasText("Peak 18:00")).assertExists()
        onNode(hasContentDescription("Steps by hour chart")).assertExists()
    }

    @Test
    fun overviewWithoutStepsHasNoPeak() = run(overview, TodaySummary.EMPTY) {
        onNode(hasText("Peak 18:00")).assertDoesNotExist()
        onNode(hasText("Steps by hour")).assertExists()
    }

    @Test
    fun overviewKeepsTheHourlyCardWhenThePulseOptionIsOff() = run(overview, data, WidgetOptions(pulseStrip = false)) {
        onNode(hasText("Steps by hour")).assertExists()
    }

    @Test
    fun emptyDayStillRenders() = run(horizon, TodaySummary.EMPTY) {
        onNode(hasText("0%")).assertExists()
        onNode(hasText("0.00 km")).assertExists()
        onNode(hasText("0 kcal")).assertExists()
    }
}

class WidgetRefresherTest {
    private val appearance = MutableStateFlow(Appearance())
    private val goal = MutableStateFlow(8_000)
    private val options = MutableStateFlow(WidgetOptions())

    private fun TestScope.refresher(refresh: suspend () -> Unit): CoroutineScope {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler) + Job())
        WidgetRefresher(appearance, goal, options, scope, refresh).start()
        return scope
    }

    @Test
    fun anySettingChangeRefreshesButNotTheFirstValue() = runTest {
        var refreshes = 0
        val scope = refresher { refreshes++ }
        assertEquals(0, refreshes)
        appearance.value = Appearance(accent = Accent.TEAL)
        assertEquals(1, refreshes)
        goal.value = 12_000
        assertEquals(2, refreshes)
        options.value = WidgetOptions(pulseStrip = false)
        assertEquals(3, refreshes)
        scope.cancel()
    }

    @Test
    fun unchangedValuesDoNotRefresh() = runTest {
        var refreshes = 0
        val scope = refresher { refreshes++ }
        appearance.value = Appearance(accent = Accent.TEAL)
        appearance.value = Appearance(accent = Accent.TEAL)
        goal.value = 8_000
        options.value = WidgetOptions()
        assertEquals(1, refreshes)
        scope.cancel()
    }

    @Test
    fun aFailingRefreshDoesNotStopLaterOnes() = runTest {
        var calls = 0
        val scope = refresher { calls++; error("boom") }
        appearance.value = Appearance(accent = Accent.SAGE)
        appearance.value = Appearance(accent = Accent.TERRACOTTA)
        assertEquals(2, calls)
        scope.cancel()
    }
}
