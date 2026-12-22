package com.step.ui.walk

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.WalkSessionEntity
import com.step.domain.CalibrationInfo
import com.step.domain.Confidence
import com.step.domain.SpeedPoint
import com.step.domain.Split
import com.step.domain.TrackPoint
import com.step.domain.WalkSnapshot
import com.step.ui.theme.StepTheme
import com.step.walk.LocationReadiness
import com.step.walk.WalkState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.util.Locale

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h3000dp")
class WalkContentTest {
    @get:Rule
    val rule = createComposeRule()

    private var primary = 0
    private var turnedOn = 0
    private var paused = 0
    private var resumed = 0
    private var stopped = 0
    private var opened: Long? = null

    private val route = (0..6).map { TrackPoint(it * 10_000L, 12.0 + it * 0.0001, 77.0 + it * 0.00005, it * 12.0) }

    private fun snapshot(distance: Double = 1_250.0, currentPace: Long? = 420_000, isPaused: Boolean = false, accuracy: Int? = 5) = WalkSnapshot(
        distanceMeters = distance,
        elapsedMillis = 605_000,
        currentPaceMillisPerKm = currentPace,
        averagePaceMillisPerKm = 480_000,
        splits = listOf(Split(1, 1000.0, 470_000, true), Split(2, 250.0, 135_000, false)),
        speedProfile = listOf(SpeedPoint(100.0, 7.0), SpeedPoint(200.0, 7.4), SpeedPoint(300.0, 7.2)),
        route = route,
        accuracyMeters = accuracy,
        paused = isPaused,
    )

    private fun show(state: WalkUiState, readiness: LocationReadiness = LocationReadiness.READY) = rule.setContent {
        StepTheme {
            WalkContent(
                state = state,
                readiness = readiness,
                onPrimary = { primary++ },
                onTurnOnLocation = { turnedOn++ },
                onPause = { paused++ },
                onResume = { resumed++ },
                onStop = { stopped++ },
                onOpenWalk = { opened = it },
                contentPadding = PaddingValues(),
            )
        }
    }

    private val summary = WalkSummary(7, 1_800_000_000_000, 2_340.0, 1_500_000, 3_100, 640_000)

    private fun active(isPaused: Boolean = false, hasFix: Boolean = true, snapshot: WalkSnapshot = snapshot(isPaused = isPaused)) =
        WalkUiState(active = WalkState.Active(snapshot, steps = 1_620, hasFix = hasFix, startMillis = 0), calibration = 1.03f)

    @Test
    fun idleOffersStartWhenLocationGranted() {
        show(WalkUiState())
        rule.onNodeWithText("GPS Ready").assertIsDisplayed()
        rule.onNodeWithText("Stride x1.00").assertIsDisplayed()
        rule.onNodeWithText("Track a walk with GPS").assertIsDisplayed()
        rule.onNodeWithText("Stride calibration x1.00 - Not calibrated yet").assertIsDisplayed()
        rule.onNodeWithText("A GPS walk of 300 m or more tunes your stride.").assertIsDisplayed()
        rule.onNodeWithText("Start walk").performClick()
        assertEquals(1, primary)
    }

    @Test
    fun idleAsksForLocationFirst() {
        show(WalkUiState(), LocationReadiness.NEEDS_PERMISSION)
        rule.onNodeWithText("Location needed").assertIsDisplayed()
        rule.onNodeWithText("Allow location").performClick()
        assertEquals(1, primary)
    }

    @Test
    fun idleAsksForPreciseLocationWhenOnlyApproximateIsAllowed() {
        show(WalkUiState(), LocationReadiness.NEEDS_PRECISE)
        rule.onNodeWithText("Precise location needed").assertIsDisplayed()
        rule.onNodeWithText("Step needs exact GPS location. Choose Precise, or switch it on in the app's location settings.").assertIsDisplayed()
        rule.onNodeWithText("Allow precise location").performClick()
        assertEquals(1, primary)
    }

    @Test
    fun idleSendsYouToSettingsWhenLocationIsBlocked() {
        show(WalkUiState(), LocationReadiness.PERMISSION_BLOCKED)
        rule.onNodeWithText("Location blocked").assertIsDisplayed()
        rule.onNodeWithText("Location is turned off for Step. Allow it in the app settings to track walks.").assertIsDisplayed()
        rule.onNodeWithText("Open app settings").performClick()
        assertEquals(1, primary)
    }

    @Test
    fun idleWarnsThatLocationIsOffButStillOffersStart() {
        show(WalkUiState(), LocationReadiness.SERVICES_OFF)
        rule.onNodeWithText("Location is off").assertIsDisplayed()
        rule.onNodeWithText("Location is off on your phone. You will be asked to turn it on.").assertIsDisplayed()
        rule.onNodeWithText("Start walk").performClick()
        assertEquals(1, primary)
    }

    @Test
    fun aPhoneWithoutGpsCannotStartAWalk() {
        show(WalkUiState(), LocationReadiness.NO_GPS)
        rule.onNodeWithText("No GPS").assertIsDisplayed()
        rule.onNodeWithText("This phone has no GPS, so walks cannot be tracked.").assertIsDisplayed()
        rule.onNodeWithText("GPS not available").assertIsNotEnabled()
    }

    @Test
    fun readyStateShowsNoWarningText() {
        show(WalkUiState())
        rule.onNodeWithText("Location is off on your phone. You will be asked to turn it on.").assertDoesNotExist()
        rule.onNodeWithText("Location is off").assertDoesNotExist()
    }

    @Test
    fun liveWalkWithLocationOffShowsAWarningChipAndBanner() {
        val base = active()
        show(base.copy(active = base.active!!.copy(locationOn = false)))
        rule.onNodeWithText("GPS OFF").assertIsDisplayed()
        rule.onNodeWithText("LIVE GPS").assertDoesNotExist()
        rule.onNodeWithText("Location is off. Distance and pace stop updating until you turn it back on.").assertIsDisplayed()
        rule.onNodeWithText("Turn on").performClick()
        assertEquals(1, turnedOn)
    }

    @Test
    fun liveWalkWithLocationOnHasNoBanner() {
        show(active())
        rule.onNodeWithText("GPS OFF").assertDoesNotExist()
        rule.onNodeWithText("Turn on").assertDoesNotExist()
    }

    @Test
    fun pausedWalkStillShowsTheLocationBannerWhenLocationIsOff() {
        val base = active(isPaused = true)
        show(base.copy(active = base.active!!.copy(locationOn = false)))
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        rule.onNodeWithText("Turn on").assertIsDisplayed()
    }

    @Test
    fun searchingForALongTimeSuggestsGoingOutside() {
        show(active(hasFix = false))
        rule.onNodeWithText("Still searching for GPS. Go outdoors or near a window for a better signal.").assertIsDisplayed()
    }

    @Test
    fun aFreshSearchShowsNoHintYet() {
        show(active(hasFix = false, snapshot = snapshot().copy(elapsedMillis = 5_000)))
        rule.onNodeWithText("Still searching for GPS. Go outdoors or near a window for a better signal.").assertDoesNotExist()
    }

    @Test
    fun noSearchHintOnceThereIsAFix() {
        show(active(hasFix = true))
        rule.onNodeWithText("Still searching for GPS. Go outdoors or near a window for a better signal.").assertDoesNotExist()
    }

    @Test
    fun calibrationConfidenceIsShown() {
        show(WalkUiState(calibration = 1.06f, calibrationInfo = CalibrationInfo(4, 96, 112, Confidence.MEDIUM)))
        rule.onNodeWithText("Stride x1.06").assertIsDisplayed()
        rule.onNodeWithText("Stride calibration x1.06 - Fairly reliable").assertIsDisplayed()
        rule.onNodeWithText("From 4 walks, at 96 to 112 steps/min.").assertIsDisplayed()
    }

    @Test
    fun customStrideIsExplained() {
        show(WalkUiState(manualStride = true))
        rule.onNodeWithText("Custom stride").assertIsDisplayed()
        rule.onNodeWithText("Using your custom stride, so walks will not change it.").assertIsDisplayed()
    }

    @Test
    fun recentWalksAreListedAndOpenable() {
        show(WalkUiState(recent = listOf(summary)))
        rule.onNodeWithText("Recent walks").assertIsDisplayed()
        rule.onNodeWithText("Tap for route").assertIsDisplayed()
        rule.onNodeWithText("25:00 \u00B7 10:40 /km").assertIsDisplayed()
        rule.onNodeWithText("2.34 km").performClick()
        assertEquals(7L, opened)
    }

    @Test
    fun noRecentWalksHidesTheList() {
        show(WalkUiState())
        rule.onNodeWithText("Recent walks").assertDoesNotExist()
    }

    @Test
    fun activeWalkShowsLiveNumbersAndTheRoute() {
        show(active())
        rule.onNodeWithContentDescription("1.25").assertIsDisplayed()
        rule.onNodeWithText("kilometers").assertIsDisplayed()
        rule.onNodeWithText("x1.03").assertIsDisplayed()
        rule.onNodeWithContentDescription("Time 10:05").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pace 7:00 /km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Avg pace 8:00 /km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Steps 1,620").assertIsDisplayed()
        rule.onNodeWithContentDescription("Route map").assertIsDisplayed()
        rule.onNodeWithText("LIVE GPS").assertIsDisplayed()
        rule.onNodeWithText("\u00B15m").assertIsDisplayed()
        rule.onNodeWithText("Km 1").assertIsDisplayed()
        rule.onNodeWithContentDescription("Speed over distance chart").assertIsDisplayed()
    }

    @Test
    fun activeWalkWithoutFixIsSearching() {
        show(active(hasFix = false, snapshot = snapshot(0.0, null, accuracy = null)))
        rule.onNodeWithText("SEARCHING GPS").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pace --:-- /km").assertIsDisplayed()
    }

    @Test
    fun pauseButtonPausesAndShowsResumeWhenPaused() {
        show(active())
        rule.onNodeWithText("Pause").performClick()
        assertEquals(1, paused)
    }

    @Test
    fun pausedWalkShowsPausedAndResumes() {
        show(active(isPaused = true))
        rule.onNodeWithText("PAUSED").assertIsDisplayed()
        rule.onNodeWithText("LIVE GPS").assertDoesNotExist()
        rule.onNodeWithText("Resume").performClick()
        assertEquals(1, resumed)
        assertEquals(0, paused)
    }

    @Test
    fun stoppingIsAccessibleWithoutHolding() {
        show(active())
        rule.onNodeWithContentDescription("Hold to stop and save").performSemanticsAction(SemanticsActions.OnLongClick)
        assertEquals(1, stopped)
    }
}

class CalibrationTextTest {
    @Test
    fun headlinesFollowConfidence() {
        assertEquals("Not calibrated yet", calibrationHeadline(CalibrationInfo.NONE))
        assertEquals("Rough estimate", calibrationHeadline(CalibrationInfo(1, 100, 100, Confidence.LOW)))
        assertEquals("Fairly reliable", calibrationHeadline(CalibrationInfo(3, 90, 110, Confidence.MEDIUM)))
        assertEquals("Well calibrated", calibrationHeadline(CalibrationInfo(8, 90, 120, Confidence.HIGH)))
    }

    @Test
    fun detailDescribesWalksAndPaceRange() {
        assertEquals("A GPS walk of 300 m or more tunes your stride.", calibrationDetail(CalibrationInfo.NONE))
        assertEquals("From 1 walk, at about 102 steps/min.", calibrationDetail(CalibrationInfo(1, 102, 102, Confidence.LOW)))
        assertEquals("From 6 walks, at 91 to 118 steps/min.", calibrationDetail(CalibrationInfo(6, 91, 118, Confidence.HIGH)))
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h3000dp")
class WalkDetailSheetTest {
    @get:Rule
    val rule = createComposeRule()

    private var closes = 0
    private var deletes = 0

    private val session = WalkSessionEntity(
        id = 3, startMillis = 1_800_000_000_000, endMillis = 1_800_001_500_000, distanceMeters = 2_340.0,
        steps = 3_100, movingMillis = 1_450_000, calibratedTo = 1.04f,
    )

    private fun show(state: WalkDetailState) = rule.setContent {
        StepTheme { androidx.compose.foundation.layout.Column { WalkDetailSheet(state, { closes++ }, { deletes++ }) } }
    }

    private val route = (0..6).map { TrackPoint(it * 10_000L, 12.0 + it * 0.0001, 77.0, it * 12.0) }

    @Test
    fun showsRouteSummaryStrideAndSplits() {
        show(
            WalkDetailState(
                loading = false, session = session, route = route,
                splits = listOf(Split(1, 1000.0, 600_000, true), Split(2, 1000.0, 620_000, true), Split(3, 340.0, 200_000, false)),
                speed = listOf(SpeedPoint(100.0, 6.0), SpeedPoint(200.0, 6.2)),
            )
        )
        rule.onNodeWithText("2.34 km walk").assertIsDisplayed()
        rule.onNodeWithContentDescription("Route map").assertIsDisplayed()
        rule.onNodeWithContentDescription("Duration 25:00").assertIsDisplayed()
        rule.onNodeWithContentDescription("Avg pace 10:20 /km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Distance 2.34 km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Steps 3,100").assertIsDisplayed()
        rule.onNodeWithText("Measured stride: 75 cm").assertIsDisplayed()
        rule.onNodeWithText("Your stride calibration was updated to x1.04.").assertIsDisplayed()
        rule.onNodeWithText("Km 2").assertIsDisplayed()
    }

    @Test
    fun uncalibratedWalkExplainsWhy() {
        show(WalkDetailState(loading = false, session = session.copy(calibratedTo = null)))
        rule.onNodeWithText("This walk was too short or irregular to adjust your stride calibration.").assertIsDisplayed()
    }

    @Test
    fun deleteAsksForConfirmation() {
        show(WalkDetailState(loading = false, session = session))
        rule.onNodeWithContentDescription("Delete walk").performClick()
        rule.onNodeWithText("Delete this walk?").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(0, deletes)
        rule.onNodeWithContentDescription("Delete walk").performClick()
        rule.onNodeWithText("Delete").performClick()
        assertEquals(1, deletes)
    }

    @Test
    fun closeButtonCloses() {
        show(WalkDetailState(loading = false, session = session))
        rule.onNodeWithContentDescription("Close").performClick()
        assertEquals(1, closes)
    }

    @Test
    fun missingWalkShowsMessageAndNoDeleteButton() {
        show(WalkDetailState(loading = false, session = null))
        rule.onNodeWithText("This walk no longer exists.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Delete walk").assertDoesNotExist()
    }

    @Test
    fun loadingState() {
        show(WalkDetailState())
        rule.onNodeWithText("Loading...").assertIsDisplayed()
    }
}

class WalkFormattingTest {
    @Test
    fun speedLabelsMarkStartMiddleAndEnd() {
        val profile = List(5) { SpeedPoint((it + 1) * 100.0, 6.0) }
        assertEquals(listOf("0.10", "", "0.30", "", "0.50"), speedLabels(profile))
    }

    @Test
    fun walkDateFormat() {
        assertEquals("Thu, 15 Jan \u00B7 08:00", formatWalkDate(1_768_464_000_000, ZoneId.of("UTC"), Locale.US))
    }

    @Test
    fun summaryUsesMovingTimeForPace() {
        val entity = WalkSessionEntity(1, 0, 1_000_000, 2_000.0, 2_600, 900_000, null)
        val summary = entity.toSummary()
        assertEquals(1_000_000, summary.durationMillis)
        assertEquals(450_000, summary.paceMillisPerKm)
    }

    @Test
    fun summaryOfTinyWalkHasNoPace() {
        assertEquals(0, WalkSessionEntity(1, 0, 10_000, 5.0, 5, 10_000, null).toSummary().paceMillisPerKm)
    }
}
