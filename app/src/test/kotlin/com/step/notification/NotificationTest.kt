package com.step.notification

import android.app.Application
import android.app.Notification
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.RemoteViews
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.MainActivity
import com.step.R
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.ThemeMode
import com.step.domain.TodaySummary
import com.step.domain.TrackPoint
import com.step.widget.WidgetPalettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NotificationArtTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val palette = WidgetPalettes.resolve(context, Appearance(ThemeMode.DARK, Accent.OLIVE), systemNight = true)
    private val density = 2f

    @Test
    fun pillGrowsWithItsText() {
        val short = NotificationArt.pill("6%", palette.primaryContainer, palette.onPrimaryContainer, density)
        val long = NotificationArt.pill("135%", palette.primaryContainer, palette.onPrimaryContainer, density)
        assertTrue(long.width > short.width)
        assertEquals(short.height, long.height)
    }

    @Test
    fun pillHasRoundedCornersAndItsBackground() {
        val bitmap = NotificationArt.pill("64%", palette.primaryContainer, palette.onPrimaryContainer, density)
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(0, 0))
        assertEquals(palette.primaryContainer, bitmap.getPixel(bitmap.width / 2, 2))
    }

    private val track = Color.argb(255, 40, 40, 40)

    private fun runsOf(bitmap: android.graphics.Bitmap, color: Int): Int {
        val y = bitmap.height / 2
        var runs = 0
        var inRun = false
        for (x in 0 until bitmap.width) {
            val match = bitmap.getPixel(x, y) == color
            if (match && !inRun) runs++
            inRun = match
        }
        return runs
    }

    private fun bar(percent: Int) = NotificationArt.segmentBar(200f, 8f, density, percent, track, palette)

    @Test
    fun segmentBarKeepsTheRequestedSize() {
        val bitmap = bar(64)
        assertEquals(400, bitmap.width)
        assertEquals(16, bitmap.height)
    }

    @Test
    fun segmentBarFillsOneBlockPerTenPercent() {
        assertEquals(5, runsOf(bar(50), palette.primary))
        assertEquals(5, runsOf(bar(50), track))
    }

    @Test
    fun aPartialBlockIsFilledPartway() {
        assertEquals(6, runsOf(bar(55), palette.primary))
        assertEquals(5, runsOf(bar(55), track))
    }

    @Test
    fun anEmptyBarIsAllTrack() {
        assertEquals(0, runsOf(bar(0), palette.primary))
        assertEquals(10, runsOf(bar(0), track))
    }

    @Test
    fun theGoalFillsAllTenBlocksWithNoExtras() {
        assertEquals(10, runsOf(bar(100), palette.primary))
        assertEquals(0, runsOf(bar(100), palette.secondary))
    }

    @Test
    fun overTheGoalAddsTealBlocksForEveryTenPercent() {
        assertEquals(10, runsOf(bar(132), palette.primary))
        assertEquals(3, runsOf(bar(132), palette.secondary))
        assertEquals(1, runsOf(bar(101), palette.secondary))
        assertEquals(10, runsOf(bar(400), palette.secondary))
    }

    @Test
    fun extraBlockCountFollowsThePercent() {
        assertEquals(0, NotificationArt.extraSegments(99))
        assertEquals(0, NotificationArt.extraSegments(100))
        assertEquals(1, NotificationArt.extraSegments(101))
        assertEquals(3, NotificationArt.extraSegments(132))
        assertEquals(10, NotificationArt.extraSegments(250))
    }

    private val route = (0..30).map { TrackPoint(it * 10_000L, 12.0 + it * 0.0002, 77.0 + kotlin.math.sin(it / 4.0) * 0.0003, it * 30.0) }

    @Test
    fun routeSketchIsASquareTileWithRoundedCorners() {
        val bitmap = NotificationArt.routeSketch(route, 52f, density, palette)
        assertEquals(104, bitmap.width)
        assertEquals(104, bitmap.height)
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(0, 0))
        assertEquals(palette.primaryContainer, bitmap.getPixel(52, 4))
    }

    @Test
    fun routeSketchDrawsTheLineAndALiveDot() {
        val bitmap = NotificationArt.routeSketch(route, 52f, density, palette)
        val colors = (0 until bitmap.width).flatMap { x -> (0 until bitmap.height).map { y -> bitmap.getPixel(x, y) } }.toSet()
        assertTrue(palette.onPrimaryContainer in colors)
        assertTrue(palette.primary in colors)
    }

    @Test
    fun routeSketchWithoutARouteShowsOnlyTheDot() {
        val bitmap = NotificationArt.routeSketch(emptyList(), 52f, density, palette)
        val colors = (0 until bitmap.width).flatMap { x -> (0 until bitmap.height).map { y -> bitmap.getPixel(x, y) } }.toSet()
        assertTrue(palette.primary in colors)
        assertTrue(palette.onPrimaryContainer !in colors)
    }
}

private const val CUSTOM_VIEW_EXTRA = "android.contains.customView"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StepNotificationBuilderTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val builder = StepNotificationBuilder(context)
    private val appearance = Appearance(ThemeMode.DARK, Accent.OLIVE)
    private val palette = WidgetPalettes.resolve(context, appearance, systemNight = true)
    private val hourly = List(24) { if (it == 18) 1_120 else if (it == 7) 560 else 0 }
    private val data = TodaySummary(6_407, 10_000, 4_340.0, 224.4, 3_480_000, hourly)
    private val goalMet = TodaySummary(10_000, 10_000, 6_770.0, 350.0, 5_400_000, hourly)
    private val over = TodaySummary(13_500, 10_000, 9_100.0, 480.0, 7_200_000, hourly)

    private fun build(summary: TodaySummary = data): Notification = builder.build("tracking", summary, appearance)

    private fun inflate(views: RemoteViews): View = views.apply(context, FrameLayout(context))

    private fun content(summary: TodaySummary = data) = builder.content(summary, palette, night = true, widthDp = 328f)

    private fun View.text(id: Int) = (findViewById<TextView>(id)).text.toString()

    private fun View.bitmap(id: Int) = (findViewById<ImageView>(id).drawable as BitmapDrawable).bitmap

    @Test
    fun hasOneCustomViewAndNoExpandedView() {
        val notification = build()
        assertTrue(notification.extras.getBoolean(CUSTOM_VIEW_EXTRA))
        assertNull(notification.bigContentView)
    }

    @Test
    fun hasNoActionButtons() {
        assertNull(build().actions)
    }

    @Test
    fun staysOngoingAndSilent() {
        val notification = build()
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
    }

    @Test
    fun tappingOpensTheTodayPage() {
        val intent = shadowOf(build().contentIntent).savedIntent
        assertEquals(MainActivity.ACTION_OPEN_TODAY, intent.action)
        assertEquals(MainActivity::class.java.name, intent.component?.className)
    }

    @Test
    fun plainTitleAndTextRemainForAccessibility() {
        val notification = build()
        assertEquals("6,407 steps", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals("4.34 km | 224 kcal", notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
    }

    @Test
    fun showsStepsGoalAndTelemetry() {
        val view = inflate(content())
        assertEquals("6,407", view.text(R.id.steps))
        assertEquals("/ 10k", view.text(R.id.goal))
        assertEquals("4.34 km \u00B7 224 kcal \u00B7 58m", view.text(R.id.line))
        assertNotNull(view.findViewById<ImageView>(R.id.pill).drawable)
        assertNotNull(view.findViewById<ImageView>(R.id.bar).drawable)
    }

    @Test
    fun goalWithAnUnroundedValueIsWrittenInFull() {
        assertEquals("/ 8,500", inflate(content(data.copy(goal = 8_500))).text(R.id.goal))
    }

    @Test
    fun overGoalPillIsAPlainPercentWithNoPlusOrStar() {
        val pill = inflate(content(over)).bitmap(R.id.pill)
        val plain = NotificationArt.pill("135%", palette.secondaryContainer, palette.onSecondaryContainer, context.resources.displayMetrics.density)
        assertEquals(plain.width, pill.width)
        assertEquals(plain.height, pill.height)
    }

    @Test
    fun overGoalPillUsesTheSecondaryContainer() {
        val bitmap = inflate(content(over)).bitmap(R.id.pill)
        assertEquals(palette.secondaryContainer, bitmap.getPixel(bitmap.width / 2, 2))
    }

    @Test
    fun theBadgeViewIsGone() {
        assertNull(inflate(content()).findViewById<View>(context.resources.getIdentifier("badge", "id", context.packageName)))
    }

    @Test
    fun theSamePercentReusesThePill() {
        val first = inflate(content())
        val second = inflate(content(data.copy(steps = 6_410, distanceMeters = 4_342.0)))
        assertSame(first.bitmap(R.id.pill), second.bitmap(R.id.pill))
    }

    @Test
    fun aNewPercentRedrawsThePill() {
        val first = inflate(content()).bitmap(R.id.pill)
        val second = inflate(content(data.copy(steps = 7_000))).bitmap(R.id.pill)
        assertNotSame(first, second)
    }

    @Test
    fun theBarIsRedrawnOnlyWhenTheProgressChanges() {
        val a = inflate(content()).bitmap(R.id.bar)
        val same = inflate(content(data.copy(distanceMeters = 4_400.0))).bitmap(R.id.bar)
        val moved = inflate(content(data.copy(steps = 7_000))).bitmap(R.id.bar)
        assertSame(a, same)
        assertNotSame(a, moved)
    }

    @Test
    fun placeholderHasNoCustomViewsOrActions() {
        val notification = builder.placeholder("tracking")
        assertEquals("Counting your steps", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertNull(notification.actions)
        assertTrue(!notification.extras.getBoolean(CUSTOM_VIEW_EXTRA))
        assertEquals(MainActivity.ACTION_OPEN_TODAY, shadowOf(notification.contentIntent).savedIntent.action)
    }
}
