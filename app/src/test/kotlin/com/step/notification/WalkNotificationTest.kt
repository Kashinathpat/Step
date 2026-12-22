package com.step.notification

import android.app.Application
import android.app.Notification
import android.view.View
import android.widget.Chronometer
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.MainActivity
import com.step.R
import com.step.domain.Accent
import com.step.domain.TrackPoint
import com.step.domain.WalkSnapshot
import com.step.service.WalkSessionService
import com.step.ui.theme.StepPalettes
import com.step.walk.WalkState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WalkNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val clock = 5_000_000L
    private val builder = WalkNotificationBuilder(context) { clock }
    private val scheme = StepPalettes.scheme(Accent.OLIVE, dark = true)
    private val route = (0..20).map { TrackPoint(it * 10_000L, 12.0 + it * 0.0002, 77.0 + it * 0.0001, it * 30.0) }

    private fun snapshot(paused: Boolean = false, current: Long? = 668_000, average: Long = 690_000, distance: Double = 2_340.0, route: List<TrackPoint> = this.route) =
        WalkSnapshot(distance, 1_875_000, current, average, emptyList(), emptyList(), route, paused = paused)

    private fun active(snapshot: WalkSnapshot = snapshot(), hasFix: Boolean = true) =
        WalkState.Active(snapshot, steps = 3_040, hasFix = hasFix, startMillis = 0)

    private fun build(state: WalkState.Active = active()): Notification = builder.build("walk", state, scheme)

    private fun content(state: WalkState.Active = active()): View = builder.content(state, scheme).apply(context, FrameLayout(context))

    private fun View.text(id: Int) = findViewById<TextView>(id).text.toString()

    private fun Notification.title() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    private fun Notification.text() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()

    private fun Notification.actionTitles() = actions.orEmpty().map { it.title.toString() }

    @Test
    fun plainTitleAndTextStayForAccessibility() {
        val notification = build()
        assertEquals("2.34 km \u00B7 11:08 /km", notification.title())
        assertEquals("3,040 steps \u00B7 Walking", notification.text())
    }

    @Test
    fun hasACustomCardWithNativeActions() {
        val notification = build()
        assertTrue(notification.extras.getBoolean("android.contains.customView"))
        assertEquals(listOf("Pause", "Stop"), notification.actionTitles())
    }

    @Test
    fun cardShowsLiveStatusStepsAndThreeStats() {
        val view = content()
        assertEquals("Walking", view.text(R.id.status))
        assertEquals("3,040 steps", view.text(R.id.steps))
        assertEquals("2.34", view.text(R.id.distance))
        assertEquals("11:08", view.text(R.id.pace))
        assertNotNull(view.findViewById<ImageView>(R.id.route).drawable)
    }

    @Test
    fun runningTimerTicksByItself() {
        val view = content()
        val timer = view.findViewById<Chronometer>(R.id.timer)
        assertEquals(View.VISIBLE, timer.visibility)
        assertEquals(clock - 1_875_000, timer.base)
        assertEquals(View.GONE, view.findViewById<View>(R.id.timeStatic).visibility)
    }

    @Test
    fun pausedCardShowsAFrozenTimeAndResume() {
        val state = active(snapshot(paused = true))
        val view = content(state)
        assertEquals("Paused", view.text(R.id.status))
        assertEquals("31:15", view.text(R.id.timeStatic))
        assertEquals(View.VISIBLE, view.findViewById<View>(R.id.timeStatic).visibility)
        assertEquals(View.GONE, view.findViewById<View>(R.id.timer).visibility)
        assertEquals(listOf("Resume", "Stop"), build(state).actionTitles())
        assertEquals("3,040 steps \u00B7 Paused \u00B7 31:15", build(state).text())
    }

    @Test
    fun anAutomaticPauseSaysSo() {
        val state = active(snapshot(paused = true)).copy(autoPaused = true)
        assertEquals("Auto-paused", content(state).text(R.id.status))
        assertEquals("3,040 steps \u00B7 Auto-paused \u00B7 31:15", build(state).text())
    }

    @Test
    fun paceFallsBackToTheAverageThenToDashes() {
        assertEquals("11:30", content(active(snapshot(current = null))).text(R.id.pace))
        assertEquals("--:--", content(active(snapshot(current = null, average = 0))).text(R.id.pace))
        assertEquals("0.00 km", build(active(snapshot(current = null, average = 0, distance = 0.0))).title())
    }

    @Test
    fun waitingForGpsIsAPlainNotificationWithStop() {
        val notification = build(active(hasFix = false))
        assertEquals("Waiting for GPS", notification.title())
        assertEquals(listOf("Stop"), notification.actionTitles())
        assertTrue(!notification.extras.getBoolean("android.contains.customView"))
    }

    @Test
    fun placeholderMatchesTheWaitingNotification() {
        val notification = builder.placeholder("walk", scheme)
        assertEquals("Waiting for GPS", notification.title())
        assertEquals(listOf("Stop"), notification.actionTitles())
    }

    @Test
    fun routeTileIsReusedUntilTheRouteGrows() {
        val bitmap = { state: WalkState.Active -> (content(state).findViewById<ImageView>(R.id.route).drawable as android.graphics.drawable.BitmapDrawable).bitmap }
        val first = bitmap(active())
        val same = bitmap(active(snapshot(distance = 2_400.0)))
        val grown = bitmap(active(snapshot(route = route + TrackPoint(300_000, 12.01, 77.01, 700.0))))
        assertSame(first, same)
        assertNotSame(first, grown)
    }

    @Test
    fun actionsTargetTheWalkServiceWithTheirOwnIntent() {
        val notification = build()
        val intents = notification.actions.map { shadowOf(it.actionIntent).savedIntent }
        assertEquals(listOf(WalkSessionService.ACTION_PAUSE, WalkSessionService.ACTION_STOP), intents.map { it.action })
        intents.forEach { assertEquals(WalkSessionService::class.java.name, it.component?.className) }
        assertNotEquals(notification.actions[0].actionIntent, notification.actions[1].actionIntent)
    }

    @Test
    fun resumeActionTargetsResume() {
        val notification = build(active(snapshot(paused = true)))
        assertEquals(WalkSessionService.ACTION_RESUME, shadowOf(notification.actions[0].actionIntent).savedIntent.action)
    }

    @Test
    fun tappingOpensTheApp() {
        assertEquals(MainActivity::class.java.name, shadowOf(build().contentIntent).savedIntent.component?.className)
    }

    @Test
    fun staysOngoingSilentAndAccented() {
        val notification = build()
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        assertEquals(scheme.primary.toArgb(), notification.color)
    }

    @Test
    fun locationOffReplacesTheCardWithAPlainWarning() {
        val notification = build(active().copy(locationOn = false))
        assertEquals("Location is off", notification.title())
        assertEquals("3,040 steps \u00B7 Turn on location to track distance", notification.text())
        assertTrue(!notification.extras.getBoolean("android.contains.customView"))
        assertEquals(listOf("Pause", "Stop"), notification.actionTitles())
    }

    @Test
    fun locationOffBeatsWaitingForGps() {
        val notification = build(active(hasFix = false).copy(locationOn = false))
        assertEquals("Location is off", notification.title())
        assertEquals(listOf("Pause", "Stop"), notification.actionTitles())
    }

    @Test
    fun aPausedWalkWithLocationOffOffersResume() {
        val notification = build(active(snapshot(paused = true)).copy(locationOn = false))
        assertEquals("Location is off", notification.title())
        assertEquals(listOf("Resume", "Stop"), notification.actionTitles())
    }

    @Test
    fun locationBackOnRestoresTheCard() {
        assertTrue(build(active().copy(locationOn = true)).extras.getBoolean("android.contains.customView"))
    }
}
