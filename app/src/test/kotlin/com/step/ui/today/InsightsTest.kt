package com.step.ui.today

import com.step.domain.CalibrationInfo
import com.step.domain.Confidence
import com.step.domain.DayStats
import com.step.domain.Split
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class InsightsTest {
    private val us = Locale.US
    private val hourly = List(24) { if (it == 18) 1_390 else if (it == 8) 980 else 0 }

    private fun state(
        stats: DayStats = DayStats(9_220, 6_310.0, 247.0, 5_040_000, emptyList()),
        hourly: List<Int> = this.hourly,
        manual: Float? = null,
        info: CalibrationInfo = CalibrationInfo.NONE,
    ) = TodayState(stats, hourly, 10_000, heightCm = 176f, weightKg = 72f, calibration = 1.03f, manualStrideCm = manual, calibrationInfo = info)

    @Test
    fun uncalibratedStrideSaysItIsAnEstimate() {
        val copy = Insights.lens(Lens.DISTANCE, state(), us)
        assertEquals("Stride calibration x1.03", copy.title)
        assertEquals("Height 176 cm · estimated stride, a GPS walk tunes it.", copy.body)
    }

    @Test
    fun calibratedStrideCountsTheWalks() {
        val one = Insights.lens(Lens.DISTANCE, state(info = CalibrationInfo(1, 100, 100, Confidence.LOW)), us)
        assertEquals("Height 176 cm · tuned by 1 GPS walk.", one.body)
        val many = Insights.lens(Lens.DISTANCE, state(info = CalibrationInfo(4, 95, 112, Confidence.MEDIUM)), us)
        assertEquals("Height 176 cm · tuned by 4 GPS walks.", many.body)
    }

    @Test
    fun customStrideReplacesTheCalibrationStory() {
        val copy = Insights.lens(Lens.DISTANCE, state(manual = 78.4f), us)
        assertEquals("Custom stride", copy.title)
        assertEquals("Using your custom stride of 78 cm for distance.", copy.body)
    }

    @Test
    fun caloriesPerKilometerUseTheDay() {
        val copy = Insights.lens(Lens.CALORIES, state(), us)
        assertEquals("Active energy burn", copy.title)
        assertEquals("~39 kcal per km for your 72 kg profile.", copy.body)
    }

    @Test
    fun caloriesWithTooLittleDistanceExplainTheMethod() {
        val copy = Insights.lens(Lens.CALORIES, state(stats = DayStats(100, 80.0, 3.0, 60_000, emptyList())), us)
        assertEquals("Counts only effort above resting, from your stepping rate and 72 kg.", copy.body)
    }

    @Test
    fun activeTimeNamesThePeakHourAndCadence() {
        val copy = Insights.lens(Lens.ACTIVE, state(), us)
        assertEquals("Movement cadence", copy.title)
        assertEquals("Peak hour 18:00 (1,390 steps) · about 110 steps/min while moving.", copy.body)
    }

    @Test
    fun activeTimeWithoutMovementAsksForSteps() {
        val copy = Insights.lens(Lens.ACTIVE, state(stats = DayStats.EMPTY, hourly = List(24) { 0 }), us)
        assertEquals("Move around to see your cadence.", copy.body)
    }

    private fun splits(vararg seconds: Int) = seconds.mapIndexed { i, s -> Split(i + 1, 1000.0, s * 1000L, true) }

    @Test
    fun fastestSplitIsComparedWithTheAverage() {
        val stats = DayStats(9_000, 6_000.0, 200.0, 4_000_000, splits(688, 702, 671, 715, 664, 698))
        val copy = Insights.lens(Lens.PACE, state(stats = stats), us)
        assertEquals("Fastest split: Km 5 · 11:04", copy.title)
        assertEquals("26 seconds faster than your 11:29 average split.", copy.body)
    }

    @Test
    fun evenSplitsAreCalledEven() {
        val copy = Insights.lens(Lens.PACE, state(stats = DayStats(2_000, 1_500.0, 50.0, 900_000, splits(600, 600))), us)
        assertEquals("Your splits are very even.", copy.body)
    }

    @Test
    fun noCompleteKilometerExplainsWhatIsNeeded() {
        val partial = listOf(Split(1, 300.0, 200_000, false))
        val copy = Insights.lens(Lens.PACE, state(stats = DayStats(400, 300.0, 10.0, 200_000, partial)), us)
        assertEquals("Time per km", copy.title)
        assertEquals("Walk a full kilometer to see split insights.", copy.body)
    }
}
