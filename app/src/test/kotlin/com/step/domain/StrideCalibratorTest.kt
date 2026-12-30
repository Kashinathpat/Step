package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StrideCalibratorTest {
    private val profile = Profile(heightCm = 180f, sex = Sex.MALE)

    private fun trueRatio(cadence: Double, base: Double = 1.10, slope: Double = 0.004) = base + slope * (cadence - 100)

    private fun walk(cadence: Double, distance: Double = 2000.0, ratio: Double = trueRatio(cadence)): WalkSample {
        val stride = StrideModel.priorStrideMeters(profile, cadence) * ratio
        val steps = (distance / stride).toInt()
        return WalkSample(steps, (steps * 60_000.0 / cadence).toLong(), steps * stride)
    }

    @Test
    fun noValidWalksGivesNoCalibration() {
        assertNull(StrideCalibrator.fit(profile, emptyList()))
        assertNull(StrideCalibrator.fit(profile, listOf(WalkSample(200, 300_000, 400.0))))
    }

    @Test
    fun oneWalkOnlyMovesPartwayTowardTheMeasurement() {
        val result = StrideCalibrator.fit(profile, listOf(walk(100.0, 1000.0, 1.10)))!!
        assertEquals(1.04f, result.factor, 0.005f)
        assertEquals(0f, result.slopePerSpm, 0f)
    }

    @Test
    fun manyWalksAtOnePaceConvergeOnTheTruth() {
        val walks = List(10) { walk(100.0, 3000.0, 1.10) }
        val result = StrideCalibrator.fit(profile, walks)!!
        assertEquals(1.093f, result.factor, 0.008f)
        assertEquals(0f, result.slopePerSpm, 1e-4f)
    }

    @Test
    fun differentPacesTeachTheSlope() {
        val walks = listOf(90.0, 120.0, 95.0, 115.0, 100.0, 110.0, 105.0, 90.0, 120.0, 100.0, 110.0, 95.0, 115.0, 105.0).map { walk(it) }
        val result = StrideCalibrator.fit(profile, walks)!!
        assertEquals(0.004f, result.slopePerSpm, 0.0008f)
        val calibrated = profile.copy(strideCalibration = result.factor, strideSlope = result.slopePerSpm)
        for (cadence in listOf(90.0, 100.0, 110.0, 120.0)) {
            val truth = StrideModel.priorStrideMeters(profile, cadence) * trueRatio(cadence)
            assertEquals("cadence $cadence", truth, StrideModel.strideMeters(calibrated, cadence), truth * 0.02)
        }
    }

    @Test
    fun aSingleScalarWouldMissWhatTheSlopeCatches() {
        val walks = listOf(90.0, 120.0, 100.0, 110.0, 95.0, 115.0).map { walk(it) }
        val result = StrideCalibrator.fit(profile, walks)!!
        val slow = StrideModel.priorStrideMeters(profile, 90.0) * trueRatio(90.0)
        val flat = StrideModel.priorStrideMeters(profile, 90.0) * result.factor
        val learned = StrideModel.priorStrideMeters(profile, 90.0) * (result.factor + result.slopePerSpm * -10)
        assertTrue(kotlin.math.abs(learned - slow) < kotlin.math.abs(flat - slow))
    }

    @Test
    fun slopeStaysSmallWithFewSimilarWalks() {
        val walks = listOf(walk(99.0, ratio = 1.05), walk(101.0, ratio = 1.15))
        val result = StrideCalibrator.fit(profile, walks)!!
        assertTrue(kotlin.math.abs(result.slopePerSpm) < 0.006f)
    }

    @Test
    fun recentWalksCountMoreThanOldOnes() {
        val recent = List(5) { walk(100.0, 2000.0, 1.20) }
        val old = List(5) { walk(100.0, 2000.0, 1.00) }
        val newestFirst = StrideCalibrator.fit(profile, recent + old)!!.factor
        val oldestFirst = StrideCalibrator.fit(profile, old + recent)!!.factor
        assertTrue(newestFirst > oldestFirst + 0.02f)
    }

    @Test
    fun oneBadWalkAmongGoodOnesDoesNotDominate() {
        val walks = List(9) { walk(100.0, 2000.0, 1.05) } + walk(100.0, 2000.0, 1.30)
        val result = StrideCalibrator.fit(profile, walks)!!
        assertTrue(result.factor in 1.03f..1.09f)
    }

    @Test
    fun resultIsBounded() {
        val result = StrideCalibrator.fit(profile, List(8) { walk(100.0, 3000.0, 1.30) })!!
        assertTrue(result.factor <= 1.4f)
        assertTrue(result.factor >= 0.7f)
    }

    @Test
    fun untrustworthyWalksAreSkipped() {
        assertFalse(StrideCalibrator.usesNewest(profile, listOf(WalkSample(200, 300_000, 400.0))))
        assertFalse(StrideCalibrator.usesNewest(profile, listOf(WalkSample(1400, 700_000, 200.0))))
        assertFalse(StrideCalibrator.usesNewest(profile, listOf(WalkSample(1400, 0, 1000.0))))
        assertFalse(StrideCalibrator.usesNewest(profile, listOf(WalkSample(1400, 700_000, 100_000.0))))
        assertFalse(StrideCalibrator.usesNewest(profile, listOf(WalkSample(1400, 7_000_000, 1000.0))))
        assertTrue(StrideCalibrator.usesNewest(profile, listOf(walk(100.0))))
    }

    @Test
    fun manualStrideDisablesCalibration() {
        val manual = profile.copy(manualStrideCm = 80f)
        assertNull(StrideCalibrator.fit(manual, listOf(walk(100.0))))
        assertFalse(StrideCalibrator.usesNewest(manual, listOf(walk(100.0))))
        assertEquals(CalibrationInfo.NONE, StrideCalibrator.info(manual, listOf(walk(100.0))))
    }

    @Test
    fun refittingIsIndependentOfTheCurrentCalibration() {
        val walks = List(4) { walk(100.0, 2000.0, 1.08) }
        val first = StrideCalibrator.fit(profile, walks)!!
        val calibrated = profile.copy(strideCalibration = first.factor, strideSlope = first.slopePerSpm)
        assertEquals(first, StrideCalibrator.fit(calibrated, walks))
    }

    @Test
    fun infoCountsOnlyUsableWalks() {
        assertEquals(CalibrationInfo.NONE, StrideCalibrator.info(profile, emptyList()))
        val info = StrideCalibrator.info(profile, listOf(walk(96.0), WalkSample(100, 100_000, 100.0), walk(112.0)))
        assertEquals(2, info.walks)
        assertEquals(96, info.minCadence)
        assertEquals(112, info.maxCadence)
    }

    @Test
    fun confidenceGrowsWithWalks() {
        fun level(n: Int) = StrideCalibrator.info(profile, List(n) { walk(100.0, 1500.0, 1.05) }).confidence
        assertEquals(Confidence.LOW, level(1))
        assertEquals(Confidence.LOW, level(2))
        assertEquals(Confidence.MEDIUM, level(3))
        assertEquals(Confidence.MEDIUM, level(4))
        assertEquals(Confidence.HIGH, level(5))
        assertEquals(Confidence.HIGH, level(12))
    }

    @Test
    fun inconsistentWalksNeverReachHighConfidence() {
        val walks = List(8) { walk(100.0, 1500.0, if (it % 2 == 0) 0.80 else 1.25) }
        assertEquals(Confidence.MEDIUM, StrideCalibrator.info(profile, walks).confidence)
        assertNotNull(StrideCalibrator.fit(profile, walks))
    }

    // Steps, km and moving pace of real walks. Two of them have miscounted steps.
    private fun real(steps: Int, km: Double, secondsPerKm: Int) = WalkSample(steps, (km * secondsPerKm * 1000).toLong(), km * 1000)
    private val normalWalks = listOf(
        real(4984, 3.35, 893), real(3689, 2.75, 766), real(4683, 3.64, 708), real(6873, 4.90, 778),
        real(3870, 2.73, 876), real(9828, 7.58, 716), real(6785, 4.62, 903), real(10815, 8.23, 788),
    )
    private val tooManySteps = real(8290, 4.53, 861)
    private val shaken = real(2015, 0.69, 859)

    @Test
    fun walksFarFromTheUsualStepLengthAreIgnored() {
        assertEquals(StrideCalibrator.fit(profile, normalWalks), StrideCalibrator.fit(profile, listOf(tooManySteps, shaken) + normalWalks))
        assertEquals(StrideCalibrator.info(profile, normalWalks), StrideCalibrator.info(profile, listOf(tooManySteps, shaken) + normalWalks))
        assertFalse(StrideCalibrator.usesNewest(profile, listOf(tooManySteps) + normalWalks))
        assertFalse(StrideCalibrator.usesNewest(profile, listOf(shaken) + normalWalks))
    }

    @Test
    fun everyNormalWalkIsStillUsed() {
        normalWalks.forEach { assertTrue(StrideCalibrator.usesNewest(profile, listOf(it) + (normalWalks - it))) }
        assertEquals(normalWalks.size, StrideCalibrator.info(profile, normalWalks).walks)
    }

    @Test
    fun withFewWalksThereIsNoUsualToCompareWith() {
        assertTrue(StrideCalibrator.usesNewest(profile, listOf(tooManySteps) + normalWalks.take(3)))
        assertFalse(StrideCalibrator.usesNewest(profile, listOf(tooManySteps) + normalWalks.take(4)))
    }

    @Test
    fun aLastingChangeOfStrideIsLearnedInTheEnd() {
        val old = List(20) { walk(100.0, 3000.0, 1.0) }
        val longer = walk(100.0, 3000.0, 1.28)
        assertFalse(StrideCalibrator.usesNewest(profile, listOf(longer) + old))
        assertTrue(StrideCalibrator.usesNewest(profile, List(12) { longer } + old.take(8)))
    }
}
