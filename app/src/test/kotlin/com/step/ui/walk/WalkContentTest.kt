package com.step.ui.walk

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.WalkSessionEntity
import com.step.domain.CalibrationInfo
import com.step.domain.Confidence
import com.step.domain.SpeedPoint
import com.step.domain.Split
import com.step.domain.WalkSnapshot
import com.step.ui.theme.StepTheme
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

    private var requested = 0
    private var started = 0
    private var stopped = 0
    private var opened: Long? = null

    private fun snapshot(distance: Double = 1_250.0, currentPace: Long? = 420_000) = WalkSnapshot(
        distanceMeters = distance,
        elapsedMillis = 605_000,
        currentPaceMillisPerKm = currentPace,
        averagePaceMillisPerKm = 480_000,
        splits = listOf(Split(1, 1000.0, 470_000, true), Split(2, 250.0, 135_000, false)),
        speedProfile = listOf(SpeedPoint(100.0, 7.0), SpeedPoint(200.0, 7.4), SpeedPoint(300.0, 7.2)),
    )

    private fun show(state: WalkUiState, granted: Boolean = true) = rule.setContent {
        StepTheme(dynamicColor = false) {
            WalkContent(
                state = state,
                locationGranted = granted,
                onRequestLocation = { requested++ },
                onStart = { started++ },
                onStop = { stopped++ },
                onOpenWalk = { opened = it },
                contentPadding = PaddingValues(),
            )
        }
    }

    private val summary = WalkSummary(7, 1_800_000_000_000, 2_340.0, 1_500_000, 3_100, 640_000)

    @Test
    fun idleOffersStartWhenLocationGranted() {
        show(WalkUiState())
        rule.onNodeWithText("Start walk").performClick()
        assertEquals(1, started)
        rule.onNodeWithText("Stride calibration x1.00 - Not calibrated yet").assertIsDisplayed()
        rule.onNodeWithText("A GPS walk of 300 m or more tunes your stride.").assertIsDisplayed()
    }

    @Test
    fun idleAsksForLocationFirst() {
        show(WalkUiState(), granted = false)
        rule.onNodeWithText("Allow location").performClick()
        assertEquals(1, requested)
        assertEquals(0, started)
    }

    @Test
    fun calibrationConfidenceIsShown() {
        show(WalkUiState(calibration = 1.06f, calibrationInfo = CalibrationInfo(4, 96, 112, Confidence.MEDIUM)))
        rule.onNodeWithText("Stride calibration x1.06 - Fairly reliable").assertIsDisplayed()
        rule.onNodeWithText("From 4 walks, at 96 to 112 steps/min.").assertIsDisplayed()
    }

    @Test
    fun customStrideIsExplained() {
        show(WalkUiState(manualStride = true))
        rule.onNodeWithText("Using your custom stride, so walks will not change it.").assertIsDisplayed()
    }

    @Test
    fun recentWalksAreListedAndOpenable() {
        show(WalkUiState(recent = listOf(summary)))
        rule.onNodeWithText("Recent walks").assertIsDisplayed()
        rule.onNodeWithText("2.34 km").performClick()
        assertEquals(7L, opened)
    }

    @Test
    fun activeWalkShowsLiveNumbers() {
        show(WalkUiState(active = WalkState.Active(snapshot(), steps = 1_620, hasFix = true, startMillis = 0)))
        rule.onNodeWithContentDescription("1.25").assertIsDisplayed()
        rule.onNodeWithContentDescription("Time 10:05").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pace 7:00 /km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Avg pace 8:00 /km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Steps 1,620").assertIsDisplayed()
        rule.onNodeWithText("Km 1").assertIsDisplayed()
        rule.onNodeWithContentDescription("Speed over distance chart").assertIsDisplayed()
    }

    @Test
    fun activeWalkWithoutFixAsksForSignal() {
        show(WalkUiState(active = WalkState.Active(snapshot(0.0, null), steps = 0, hasFix = false, startMillis = 0)))
        rule.onNodeWithText("Waiting for a GPS signal. Step outside for the best accuracy.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Pace --:-- /km").assertIsDisplayed()
    }

    @Test
    fun stopButtonStops() {
        show(WalkUiState(active = WalkState.Active(snapshot(), steps = 10, hasFix = true, startMillis = 0)))
        rule.onNodeWithText("Stop and save").performClick()
        assertEquals(1, stopped)
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w411dp-h3000dp")
class WalkDetailContentTest {
    @get:Rule
    val rule = createComposeRule()

    private var backs = 0
    private var deletes = 0

    private val session = WalkSessionEntity(
        id = 3, startMillis = 1_800_000_000_000, endMillis = 1_800_001_500_000, distanceMeters = 2_340.0,
        steps = 3_100, movingMillis = 1_450_000, calibratedTo = 1.04f,
    )

    private fun show(state: WalkDetailState) = rule.setContent {
        StepTheme(dynamicColor = false) {
            WalkDetailContent(state, { backs++ }, { deletes++ }, PaddingValues())
        }
    }

    @Test
    fun showsSummaryStrideAndSplits() {
        show(
            WalkDetailState(
                loading = false, session = session,
                splits = listOf(Split(1, 1000.0, 600_000, true), Split(2, 1000.0, 620_000, true), Split(3, 340.0, 200_000, false)),
                speed = listOf(SpeedPoint(100.0, 6.0), SpeedPoint(200.0, 6.2)),
            )
        )
        rule.onNodeWithContentDescription("Distance 2.34 km").assertIsDisplayed()
        rule.onNodeWithContentDescription("Time 25:00").assertIsDisplayed()
        rule.onNodeWithContentDescription("Avg pace 10:20 /km").assertIsDisplayed()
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
    fun missingWalkShowsMessage() {
        show(WalkDetailState(loading = false, session = null))
        rule.onNodeWithText("This walk no longer exists.").assertIsDisplayed()
        rule.onNodeWithContentDescription("Back").performClick()
        assertEquals(1, backs)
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
        assertEquals("Thu, 15 Jan  08:00", formatWalkDate(1_768_464_000_000, ZoneId.of("UTC"), Locale.US))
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
