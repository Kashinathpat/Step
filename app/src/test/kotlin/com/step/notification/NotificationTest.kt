package com.step.notification

import android.app.Application
import android.app.Notification
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.RemoteViews
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.MainActivity
import com.step.R
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.GoalProgress
import com.step.domain.MotionMode
import com.step.domain.ThemeMode
import com.step.domain.TodaySummary
import com.step.domain.TrackPoint
import com.step.ui.components.TRACK_ALPHA
import com.step.ui.theme.StepPalettes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NotificationArtTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val density = 2f

    private val scheme = StepPalettes.scheme(Accent.OLIVE, dark = true)
    private val primary = scheme.primary.toArgb()
    private val tertiary = scheme.tertiary.toArgb()
    private val track = scheme.primary.copy(alpha = TRACK_ALPHA).toArgb()

    private fun runsOf(bitmap: android.graphics.Bitmap, color: Int): Int {
        val y = bitmap.height / 2
        var runs = 0
        var inRun = false
        for (x in 0 until bitmap.width) {
            val match = abs(Color.alpha(bitmap.getPixel(x, y)) - Color.alpha(color)) < 3 && (Color.alpha(color) < 255 || bitmap.getPixel(x, y) == color)
            if (match && !inRun) runs++
            inRun = match
        }
        return runs
    }

    private fun bar(percent: Int) = NotificationArt.segmentBar(200f, 8f, density, percent, scheme)

    @Test
    fun segmentBarKeepsTheRequestedSize() {
        val bitmap = bar(64)
        assertEquals(400, bitmap.width)
        assertEquals(16, bitmap.height)
    }

    @Test
    fun segmentBarFillsOneBlockPerTenPercent() {
        assertEquals(5, runsOf(bar(50), primary))
        assertEquals(5, runsOf(bar(50), track))
    }

    @Test
    fun aPartialBlockIsFilledPartway() {
        assertEquals(6, runsOf(bar(55), primary))
        assertEquals(5, runsOf(bar(55), track))
    }

    @Test
    fun anEmptyBarIsAllTrack() {
        assertEquals(0, runsOf(bar(0), primary))
        assertEquals(10, runsOf(bar(0), track))
    }

    @Test
    fun theGoalFillsAllTenBlocksWithNoExtras() {
        assertEquals(10, runsOf(bar(100), primary))
        assertEquals(0, runsOf(bar(100), tertiary))
    }

    @Test
    fun overTheGoalAddsTealBlocksForEveryTenPercent() {
        assertEquals(10, runsOf(bar(132), primary))
        assertEquals(3, runsOf(bar(132), tertiary))
        assertEquals(1, runsOf(bar(101), tertiary))
        assertEquals(10, runsOf(bar(400), tertiary))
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
        val bitmap = NotificationArt.routeSketch(route, 52f, density, scheme)
        assertEquals(104, bitmap.width)
        assertEquals(104, bitmap.height)
        assertEquals(Color.TRANSPARENT, bitmap.getPixel(0, 0))
        assertEquals(scheme.primaryContainer.toArgb(), bitmap.getPixel(52, 4))
    }

    @Test
    fun routeSketchDrawsTheLineAndALiveDot() {
        val bitmap = NotificationArt.routeSketch(route, 52f, density, scheme)
        val colors = (0 until bitmap.width).flatMap { x -> (0 until bitmap.height).map { y -> bitmap.getPixel(x, y) } }.toSet()
        assertTrue(scheme.onPrimaryContainer.toArgb() in colors)
        assertTrue(primary in colors)
    }

    @Test
    fun routeSketchWithoutARouteShowsOnlyTheDot() {
        val bitmap = NotificationArt.routeSketch(emptyList(), 52f, density, scheme)
        val colors = (0 until bitmap.width).flatMap { x -> (0 until bitmap.height).map { y -> bitmap.getPixel(x, y) } }.toSet()
        assertTrue(primary in colors)
        assertTrue(scheme.onPrimaryContainer.toArgb() !in colors)
    }
}

private const val CUSTOM_VIEW_EXTRA = "android.contains.customView"

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StepNotificationBuilderTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val builder = StepNotificationBuilder(context)
    private val appearance = Appearance(ThemeMode.DARK, Accent.OLIVE)
    private val scheme = StepPalettes.scheme(Accent.OLIVE, dark = true)
    private val hourly = List(24) { if (it == 18) 1_120 else if (it == 7) 560 else 0 }
    private val data = TodaySummary(6_407, 10_000, 4_340.0, 224.4, 3_480_000, hourly)
    private val goalMet = TodaySummary(10_000, 10_000, 6_770.0, 350.0, 5_400_000, hourly)
    private val over = TodaySummary(13_500, 10_000, 9_100.0, 480.0, 7_200_000, hourly)

    private fun build(summary: TodaySummary = data): Notification = builder.build("tracking", summary, appearance)

    private fun inflate(views: RemoteViews): View = views.apply(context, FrameLayout(context))

    private fun content(summary: TodaySummary = data, wavy: Boolean = true) = builder.content(summary, scheme, widthDp = 328f, wavy = wavy)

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
        assertEquals("4.34 km \u00B7 224 kcal", notification.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
    }

    @Test
    fun showsStepsWhatIsLeftAndTelemetry() {
        val view = inflate(content())
        assertEquals("6,407 steps", view.text(R.id.steps))
        assertEquals("3,593 to go", view.text(R.id.status))
        assertEquals("4.34 km \u00B7 224 kcal \u00B7 58m", view.text(R.id.line))
    }

    private fun View.color(id: Int) = findViewById<TextView>(id).currentTextColor

    @Test
    fun theStatusChangesColorAtTheGoal() {
        assertEquals(scheme.primary.toArgb(), inflate(content()).color(R.id.status))
        val met = inflate(content(goalMet))
        assertEquals("Goal reached", met.text(R.id.status))
        assertEquals(scheme.tertiary.toArgb(), met.color(R.id.status))
        assertEquals("3,500 over", inflate(content(over)).text(R.id.status))
    }

    private fun View.laidOut() = apply {
        measure(View.MeasureSpec.makeMeasureSpec(1_000, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        layout(0, 0, measuredWidth, measuredHeight)
    }

    private fun View.partWidth(id: Int) = findViewById<ViewGroup>(id).let { if (it.visibility == View.VISIBLE) it.getChildAt(0).width else 0 }

    private fun View.shown(id: Int) = findViewById<View>(id).visibility == View.VISIBLE

    private fun View.waveColor(id: Int) = findViewById<ProgressBar>(id).indeterminateTintList?.defaultColor

    @Test
    fun theWaveCoversTheWayToTheGoalAndATrackTheRest() {
        val view = inflate(content()).laidOut()
        assertEquals(641f, view.partWidth(R.id.done).toFloat(), 2f)
        assertEquals(359f, view.partWidth(R.id.rest).toFloat(), 2f)
        assertTrue(view.shown(R.id.track))
        assertFalse(view.shown(R.id.restWave))
        assertFalse(view.shown(R.id.bar))
        assertEquals(scheme.primary.toArgb(), view.waveColor(R.id.doneWave))
    }

    @Test
    fun overTheGoalATealWaveLeadsAFullOne() {
        val view = inflate(content(over)).laidOut()
        assertEquals(350f, view.partWidth(R.id.done).toFloat(), 2f)
        assertFalse(view.shown(R.id.track))
        assertTrue(view.shown(R.id.restWave))
        assertEquals(scheme.tertiary.toArgb(), view.waveColor(R.id.doneWave))
        assertEquals(scheme.primary.toArgb(), view.waveColor(R.id.restWave))
    }

    @Test
    fun theLeadingShareStaysVisibleAndNeverOverflows() {
        assertEquals(0f, WaveProgress.leadingShare(GoalProgress(0, 10_000)), 0f)
        assertEquals(0.03f, WaveProgress.leadingShare(GoalProgress(20, 10_000)), 0f)
        assertEquals(0f, WaveProgress.leadingShare(GoalProgress(10_000, 10_000)), 0f)
        assertEquals(1f, WaveProgress.leadingShare(GoalProgress(90_000, 10_000)), 0f)
        assertEquals(1_000, inflate(content(goalMet)).laidOut().partWidth(R.id.rest))
        assertEquals(0, inflate(content(goalMet)).laidOut().partWidth(R.id.done))
    }

    @Test
    fun aStalledSensorReplacesTheDetailLine() {
        val text = "Step sensor not responding, trying again"
        val built = builder.build("tracking", data, appearance, sensorStalled = true)
        assertEquals(text, built.extras.getCharSequence(Notification.EXTRA_TEXT).toString())
        assertEquals(text, inflate(built.contentView).findViewById<TextView>(R.id.line).text.toString())
    }

    @Test
    fun standardMotionKeepsTheStillSegments() {
        val still = builder.build("tracking", data, appearance.copy(motion = MotionMode.STANDARD))
        val view = inflate(still.contentView)
        assertTrue(view.shown(R.id.bar))
        assertFalse(view.shown(R.id.wave))
    }

    @Test
    @Config(sdk = [30])
    fun olderAndroidKeepsTheStillSegments() {
        val view = inflate(content())
        assertTrue(view.shown(R.id.bar))
        assertFalse(view.shown(R.id.wave))
    }

    @Test
    fun theBarIsRedrawnOnlyWhenTheProgressChanges() {
        val a = inflate(content(wavy = false)).bitmap(R.id.bar)
        val same = inflate(content(data.copy(distanceMeters = 4_400.0), wavy = false)).bitmap(R.id.bar)
        val moved = inflate(content(data.copy(steps = 7_000), wavy = false)).bitmap(R.id.bar)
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
