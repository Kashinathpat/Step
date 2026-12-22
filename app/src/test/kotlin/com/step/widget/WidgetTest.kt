package com.step.widget

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.DayStats
import com.step.domain.TodaySummary
import com.step.domain.WidgetOptions
import com.step.ui.theme.StepPalettes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

private val hourly = List(24) { if (it == 18) 1_120 else if (it == 7) 560 else 0 }

class TodaySummaryTest {
    @Test
    fun buildsFromDayStats() {
        val data = TodaySummary.from(DayStats(6_543, 4_900.0, 1_151.7, 3_480_000, emptyList()), 8_000, hourly)
        assertEquals(6_543, data.steps)
        assertEquals(1_457, data.goalProgress.remaining)
        assertEquals("4.90 km", data.distanceText)
        assertEquals("1,151 kcal", data.kcalText)
        assertEquals("58m", data.activeTime)
        assertEquals(hourly, data.hourly)
    }
}

class WidgetLayoutTest {
    private fun of(width: Int, height: Int) = WidgetLayout.forSize(DpSize(width.dp, height.dp))

    @Test
    fun sizesMapToTheFiveDesigns() {
        assertEquals(WidgetLayout.LOBED, of(156, 156))
        assertEquals(WidgetLayout.SHORT, of(156, 72))
        assertEquals(WidgetLayout.SLIM, of(328, 72))
        assertEquals(WidgetLayout.WIDE, of(328, 152))
        assertEquals(WidgetLayout.TALL, of(328, 236))
    }

    @Test
    fun boundariesBelongToTheLargerDesign() {
        assertEquals(WidgetLayout.SLIM, of(320, 99))
        assertEquals(WidgetLayout.WIDE, of(320, 100))
        assertEquals(WidgetLayout.WIDE, of(320, 199))
        assertEquals(WidgetLayout.TALL, of(320, 200))
        assertEquals(WidgetLayout.LOBED, of(199, 152))
        assertEquals(WidgetLayout.WIDE, of(200, 152))
        assertEquals(WidgetLayout.LOBED, of(110, 300))
    }

    @Test
    fun scaleFollowsTheTighterSideWithinLimits() {
        assertEquals(1f, WidgetLayout.TALL.scale(DpSize(390.dp, 276.dp)), 0.001f)
        assertEquals(0.9f, WidgetLayout.WIDE.scale(DpSize(351.dp, 190.dp)), 0.001f)
        assertEquals(0.8f, WidgetLayout.WIDE.scale(DpSize(210.dp, 110.dp)), 0.001f)
        assertEquals(1.25f, WidgetLayout.SLIM.scale(DpSize(800.dp, 200.dp)), 0.001f)
        assertEquals(2f, WidgetLayout.LOBED.scale(DpSize(376.dp, 500.dp)), 0.001f)
    }
}

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WidgetArtTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val scheme = StepPalettes.scheme(Accent.OLIVE, dark = true)
    private val style = WidgetStyle(scheme)
    private val sizes = mapOf(
        WidgetLayout.TALL to DpSize(390.dp, 276.dp),
        WidgetLayout.WIDE to DpSize(390.dp, 164.dp),
        WidgetLayout.SLIM to DpSize(390.dp, 80.dp),
        WidgetLayout.SHORT to DpSize(188.dp, 80.dp),
        WidgetLayout.LOBED to DpSize(188.dp, 188.dp),
    )
    private val fresh = TodaySummary.EMPTY
    private val onTheWay = TodaySummary(6_543, 8_000, 4_900.0, 151.0, 3_480_000, hourly)
    private val over = TodaySummary(10_800, 8_000, 8_090.0, 249.0, 5_760_000, hourly)
    private val huge = TodaySummary(102_480, 8_000, 76_760.0, 2_365.0, 54_480_000, hourly)

    private fun render(layout: WidgetLayout, data: TodaySummary, style: WidgetStyle = this.style) =
        WidgetArt.render(context, sizes.getValue(layout), data, style)

    private fun Bitmap.count(color: androidx.compose.ui.graphics.Color, xs: IntRange = 0 until width, ys: IntRange = 0 until height): Int {
        val wanted = color.toArgb()
        return xs.sumOf { x -> ys.count { y -> getPixel(x, y) == wanted } }
    }

    private fun Bitmap.edgeHas(color: androidx.compose.ui.graphics.Color) =
        count(color, xs = width - 3 until width) > 0 || count(color, ys = 0..1) > 0 || count(color, ys = height - 2 until height) > 0

    @Test
    fun everyLayoutAndCountFillsTheRequestedSizeWithClearCorners() {
        val density = context.resources.displayMetrics.density
        for ((layout, size) in sizes) for (data in listOf(fresh, onTheWay, over, huge)) {
            val bitmap = render(layout, data)
            assertEquals("$layout", (size.width.value * density).toInt(), bitmap.width)
            assertEquals("$layout", (size.height.value * density).toInt(), bitmap.height)
            assertEquals("$layout", Color.TRANSPARENT, bitmap.getPixel(0, 0))
            assertTrue("$layout ${data.steps}", bitmap.count(if (layout == WidgetLayout.LOBED && data.goalProgress.reached) scheme.onTertiaryContainer else scheme.onPrimaryContainer) > 20)
        }
    }

    @Test
    fun noTextReachesTheEdgeAtAnySize() {
        for (width in listOf(110, 150, 199, 200, 250, 330, 400)) for (height in listOf(50, 78, 100, 152, 200, 276)) {
            val bitmap = WidgetArt.render(context, DpSize(width.dp, height.dp), huge, style)
            assertFalse("$width x $height", bitmap.edgeHas(scheme.onPrimaryContainer) || bitmap.edgeHas(scheme.onTertiaryContainer))
        }
    }

    @Test
    fun theSecondLapIsTertiaryOnlyAfterTheGoal() {
        for (layout in listOf(WidgetLayout.TALL, WidgetLayout.WIDE, WidgetLayout.SLIM, WidgetLayout.SHORT)) {
            assertEquals("$layout", 0, render(layout, onTheWay).count(scheme.tertiary))
            assertTrue("$layout", render(layout, over).count(scheme.tertiary) > 20)
        }
    }

    @Test
    fun theTwoByTwoShapeTurnsTertiaryAtTheGoal() {
        assertTrue(render(WidgetLayout.LOBED, onTheWay).count(scheme.primaryContainer) > 1_000)
        val reached = render(WidgetLayout.LOBED, onTheWay.copy(steps = 8_000))
        assertTrue(reached.count(scheme.tertiaryContainer) > 1_000)
        assertEquals(0, reached.count(scheme.primaryContainer))
    }

    private fun Bitmap.chartPixels() = count(scheme.primary, xs = width / 2 until width)

    @Test
    fun theHourlyChartCanBeTurnedOffOnTheWideWidgetOnly() {
        val plain = WidgetStyle(scheme, hourlyChart = false)
        assertTrue(render(WidgetLayout.WIDE, onTheWay).chartPixels() > 0)
        assertEquals(0, render(WidgetLayout.WIDE, onTheWay, plain).chartPixels())
        assertTrue(render(WidgetLayout.TALL, onTheWay, plain).sameAs(render(WidgetLayout.TALL, onTheWay)))
    }

    @Test
    fun aTallBarMarksTheBusiestHour() {
        val bitmap = render(WidgetLayout.TALL, onTheWay)
        val slot = bitmap.width * (390 - 44) / 390f / 24
        val x = (bitmap.width * 22 / 390f + slot * 18 + slot / 3).toInt()
        assertTrue(bitmap.count(scheme.primary, xs = x..x) > bitmap.height / 5)
    }

    @Test
    fun standardMotionDrawsAPlainRing() {
        assertFalse(render(WidgetLayout.WIDE, onTheWay).sameAs(render(WidgetLayout.WIDE, onTheWay, WidgetStyle(scheme, wavy = false))))
    }

    @Test
    fun aDayWithoutHoursStillDraws() {
        assertTrue(render(WidgetLayout.TALL, fresh.copy(hourly = emptyList())).count(scheme.onPrimaryContainer) > 20)
    }

    @Test
    fun descriptionReadsTheWholeWidget() {
        assertEquals("6,543 of 8,000 steps. 1,457 to go. 4.90 km, 151 kcal, 58m active", WidgetArt.description(onTheWay))
        assertEquals("10,800 of 8,000 steps. 2,800 over goal. 8.09 km, 249 kcal, 1h 36m active", WidgetArt.description(over))
    }

    @Test
    fun theWidgetIsOneDescribedPictureAtEverySize() {
        sizes.values.forEach { size ->
            runTest {
                runGlanceAppWidgetUnitTest {
                    setContext(context)
                    setAppWidgetSize(size)
                    provideComposable { StepWidgetContent(onTheWay, style) }
                    onNode(hasContentDescription(WidgetArt.description(onTheWay))).assertExists()
                }
            }
        }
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
        appearance.value = Appearance(accent = Accent.OCEAN)
        assertEquals(1, refreshes)
        goal.value = 12_000
        assertEquals(2, refreshes)
        options.value = WidgetOptions(hourlyChart = false)
        assertEquals(3, refreshes)
        scope.cancel()
    }

    @Test
    fun unchangedValuesDoNotRefresh() = runTest {
        var refreshes = 0
        val scope = refresher { refreshes++ }
        appearance.value = Appearance(accent = Accent.OCEAN)
        appearance.value = Appearance(accent = Accent.OCEAN)
        goal.value = 8_000
        options.value = WidgetOptions()
        assertEquals(1, refreshes)
        scope.cancel()
    }

    @Test
    fun aFailingRefreshDoesNotStopLaterOnes() = runTest {
        var calls = 0
        val scope = refresher { calls++; error("boom") }
        appearance.value = Appearance(accent = Accent.FOREST)
        appearance.value = Appearance(accent = Accent.CLAY)
        assertEquals(2, calls)
        scope.cancel()
    }
}
