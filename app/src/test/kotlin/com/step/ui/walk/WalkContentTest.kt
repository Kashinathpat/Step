package com.step.ui.walk

import com.step.domain.WalkTarget
import com.step.domain.GoalProgress
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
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
    private var target: WalkTarget? = null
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
                actions = WalkActions(
                    { primary++ }, { target = it }, { turnedOn++ }, { paused++ }, { resumed++ }, { stopped++ }, { opened = it },
                ),
                loadRoute = { route },
                contentPadding = PaddingValues(),
            )
        }
    }

    private val summary = WalkSummary(7, 1_800_000_000_000, 2_340.0, 1_500_000, 3_100, 640_000)

    private fun active(isPaused: Boolean = false, hasFix: Boolean = true, snapshot: WalkSnapshot = snapshot(isPaused = isPaused)) =
        WalkUiState(active = WalkState.Active(snapshot, steps = 1_620, hasFix = hasFix, startMillis = 0), goal = GoalProgress(9_606, 8_000))

    private val idle = WalkUiState(goal = GoalProgress(6_543, 8_000), strideCm = 76.14)

    @Test
    fun idleOffersTargetsAndStart() {
        show(idle)
        rule.onNodeWithText("GPS ready").assertIsDisplayed()
        rule.onNodeWithText("Finish my goal").assertIsSelected()
        rule.onNodeWithText("1,457 steps, 15 min").assertIsDisplayed()
        rule.onNodeWithText("3 km").performClick()
        assertEquals(WalkTarget.THREE_KM, target)
        rule.onNodeWithText("Start walk").performClick()
        assertEquals(1, primary)
    }

    @Test
    fun aMetGoalIsNotOfferedAsATarget() {
        show(idle.copy(goal = GoalProgress(9_000, 8_000), target = WalkTarget.NONE))
        rule.onNodeWithText("Finish my goal").assertDoesNotExist()
        rule.onNodeWithText("Just walk").assertIsSelected()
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
        rule.onNodeWithText("GPS off").assertIsDisplayed()
        rule.onNodeWithText("Walking").assertDoesNotExist()
        rule.onNodeWithText("Location is off. Distance and pace stop updating until you turn it back on.").assertIsDisplayed()
        rule.onNodeWithText("Turn on").performClick()
        assertEquals(1, turnedOn)
    }

    @Test
    fun liveWalkWithLocationOnHasNoBanner() {
        show(active())
        rule.onNodeWithText("GPS off").assertDoesNotExist()
        rule.onNodeWithText("Turn on").assertDoesNotExist()
    }

    @Test
    fun pausedWalkStillShowsTheLocationBannerWhenLocationIsOff() {
        val base = active(isPaused = true)
        show(base.copy(active = base.active!!.copy(locationOn = false)))
        rule.onNodeWithText("Paused").assertIsDisplayed()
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
    fun theStrideCardShowsLengthAndReliability() {
        show(idle.copy(calibrationInfo = CalibrationInfo(4, 96, 112, Confidence.MEDIUM)))
        rule.onNodeWithText("Stride 76.1 cm").assertIsDisplayed()
        rule.onNodeWithText("Fairly reliable, from 4 walks").assertIsDisplayed()
        rule.onNodeWithContentDescription("Reliability 2 of 3").assertIsDisplayed()
    }

    @Test
    fun customStrideIsExplained() {
        show(idle.copy(manualStride = true))
        rule.onNodeWithText("Your own setting, so walks do not change it.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Reliability", substring = true).assertDoesNotExist()
    }

    @Test
    fun recentWalksAreListedAndOpenable() {
        show(idle.copy(recent = listOf(summary, summary.copy(id = 8, distanceMeters = 1_000.0))))
        rule.onNodeWithText("2 tracked, 3.34 km").assertIsDisplayed()
        rule.onAllNodesWithText("25:00 \u00B7 10:40 /km").assertCountEquals(2)
        rule.onNodeWithText("2.34 km").performClick()
        assertEquals(7L, opened)
    }

    @Test
    fun withoutWalksTheListExplainsItself() {
        show(idle)
        rule.onNodeWithText("No walks yet").assertIsDisplayed()
    }

    @Test
    fun activeWalkShowsLiveNumbersAndTheRoute() {
        show(active())
        rule.onNodeWithContentDescription("1.25 km").assertIsDisplayed()
        listOf("10:05", "7:00", "8:00", "1,620", "Walking", "GPS \u00B15 m", "9,606 steps today", "1,606 over goal", "Km 1").forEach {
            rule.onNodeWithText(it).assertIsDisplayed()
        }
        rule.onNodeWithContentDescription("Walk route").assertIsDisplayed()
        rule.onNodeWithContentDescription("Speed along the walk").assertIsDisplayed()
        rule.onNodeWithText("Start walk").assertDoesNotExist()
    }

    @Test
    fun theLiveWalkFollowsItsTarget() {
        val base = active()
        show(base.copy(active = base.active!!.copy(target = WalkTarget.THREE_KM)))
        rule.onNodeWithText("3 km walk").assertIsDisplayed()
        rule.onNodeWithText("1.75 km left").assertIsDisplayed()
    }

    @Test
    fun anAutomaticPauseSaysSo() {
        val base = active(isPaused = true)
        show(base.copy(active = base.active!!.copy(autoPaused = true)))
        rule.onNodeWithText("Auto-paused").assertIsDisplayed()
        rule.onNodeWithText("Resume").assertIsDisplayed()
    }

    @Test
    fun activeWalkWithoutFixIsSearching() {
        show(active(hasFix = false, snapshot = snapshot(currentPace = null)))
        rule.onNodeWithText("Searching GPS").assertIsDisplayed()
        rule.onNodeWithText("\u2013").assertIsDisplayed()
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
        rule.onNodeWithText("Paused").assertIsDisplayed()
        rule.onNodeWithText("Walking").assertDoesNotExist()
        rule.onNodeWithText("Resume").performClick()
        assertEquals(1, resumed)
        assertEquals(0, paused)
    }

    @Test
    fun stoppingIsAccessibleWithoutHolding() {
        show(active())
        rule.onNodeWithContentDescription("Hold to finish").performSemanticsAction(SemanticsActions.OnLongClick)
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
    fun sourceCountsTheWalks() {
        assertEquals("Not measured yet. Walk 300 m or more.", calibrationSource(CalibrationInfo.NONE))
        assertEquals("Rough estimate, from 1 walk", calibrationSource(CalibrationInfo(1, 100, 100, Confidence.LOW)))
        assertEquals("Well calibrated, from 16 walks", calibrationSource(CalibrationInfo(16, 97, 123, Confidence.HIGH)))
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
class WalkDetailContentTest {
    @get:Rule
    val rule = createComposeRule()

    private val session = WalkSessionEntity(
        id = 3, startMillis = 1_800_000_000_000, endMillis = 1_800_001_500_000, distanceMeters = 2_340.0,
        steps = 3_100, movingMillis = 1_450_000, calibratedTo = 1.04f,
    )

    private val shown = WalkDetailState(
        loading = false, session = session, kcal = 141.4,
        route = (0..6).map { TrackPoint(it * 10_000L, 12.0 + it * 0.0001, 77.0, it * 12.0) },
        splits = listOf(Split(1, 1000.0, 600_000, true), Split(2, 1000.0, 620_000, true), Split(3, 340.0, 200_000, false)),
        speed = listOf(SpeedPoint(100.0, 6.0), SpeedPoint(200.0, 6.2)),
    )
    private var backs = 0
    private var deletes = 0

    private fun show(state: WalkDetailState) = rule.setContent {
        StepTheme { WalkDetailContent(state, { backs++ }, { deletes++ }, PaddingValues()) }
    }

    @Test
    fun showsTheRouteTotalsSplitsAndStride() {
        show(shown)
        rule.onNodeWithContentDescription("2.34 km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Walk route").assertIsDisplayed()
        listOf("25:00", "duration", "moving pace /km", "3,100", "141", "calories", "Km 2", "Stride 75.5 cm", "This walk fine-tuned your all-day distance.").forEach {
            rule.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun anUnusableWalkExplainsWhy() {
        show(shown.copy(session = session.copy(calibratedTo = null)))
        rule.onNodeWithText("Not used for your all-day distance. It was too short, or its step length was unlike your other walks.").assertIsDisplayed()
    }

    @Test
    fun backAndDeleteAreReported() {
        show(shown)
        rule.onNodeWithContentDescription("Delete walk").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, deletes)
        assertEquals(1, backs)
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
        rule.onNodeWithText("Loading\u2026").assertIsDisplayed()
    }
}

class WalkFormattingTest {
    @Test
    fun walkDates() {
        assertEquals("Thu, 15 Jan, 08:00", walkTime(1_768_464_000_000, "EEE, d MMM, HH:mm", ZoneId.of("UTC"), Locale.US))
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
