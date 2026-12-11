package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.cos
import kotlin.random.Random

class WalkMathTest {
    private fun fixAt(seconds: Int, north: Double, accuracy: Float = 5f) =
        GpsFix(10_000_000L + seconds * 1000L, 12.0 + north / 111_195.0, 77.0, accuracy)

    private fun straight(speed: Double, seconds: Int, start: Double = 0.0, from: Int = 0) =
        points((from..from + seconds).map { it to start + speed * (it - from) })

    private fun points(samples: List<Pair<Int, Double>>) = samples.map { (s, d) ->
        TrackPoint(10_000_000L + s * 1000L, 12.0, 77.0, d)
    }

    @Test
    fun splitsFromSteadyWalk() {
        val splits = WalkMath.splits(straight(2.0, 800))
        assertEquals(2, splits.size)
        assertEquals(500_000, splits[0].durationMillis)
        assertTrue(splits[0].complete)
        assertEquals(600.0, splits[1].distanceMeters, 1.0)
    }

    @Test
    fun pauseInsideKilometerCountsInThatSplit() {
        val track = points(listOf(0 to 0.0, 300 to 600.0, 420 to 600.0, 700 to 1000.0))
        val splits = WalkMath.splits(track)
        assertEquals(1, splits.size)
        assertEquals(700_000, splits[0].durationMillis)
    }

    @Test
    fun movingTimeSkipsStandstill() {
        val track = points(listOf(0 to 0.0, 300 to 600.0, 420 to 600.0, 700 to 1000.0))
        assertEquals(580_000, WalkMath.movingMillis(track))
    }

    @Test
    fun averagePace() {
        assertEquals(0, WalkMath.averagePaceMillisPerKm(emptyList()))
        assertEquals(0, WalkMath.averagePaceMillisPerKm(straight(1.0, 5)))
        assertEquals(500_000, WalkMath.averagePaceMillisPerKm(straight(2.0, 1000)))
    }

    @Test
    fun currentPaceUsesLastThirtySeconds() {
        val track = points(listOf(0 to 0.0, 300 to 300.0, 330 to 375.0))
        assertEquals(400_000L, WalkMath.currentPaceMillisPerKm(track))
    }

    @Test
    fun currentPaceNeedsEnoughMovement() {
        assertNull(WalkMath.currentPaceMillisPerKm(emptyList()))
        assertNull(WalkMath.currentPaceMillisPerKm(points(listOf(0 to 0.0, 40 to 5.0))))
    }

    @Test
    fun speedProfileSamplesEveryHundredMeters() {
        val profile = WalkMath.speedProfile(straight(2.0, 300))
        assertEquals(6, profile.size)
        assertEquals(7.2, profile.first().speedKmh, 0.01)
        assertEquals(100.0, profile.first().distanceMeters, 2.0)
        assertTrue(WalkMath.speedProfile(emptyList()).isEmpty())
    }

    @Test
    fun trackerSnapshotOverNoisyWalk() {
        val tracker = WalkTracker(10_000_000L)
        val random = Random(7)
        val speed = 1.4
        for (s in 0..1800) tracker.onFix(fixAt(s, speed * s + random.nextDouble(-4.0, 4.0)))
        val snap = tracker.snapshot(10_000_000L + 1_800_000L)
        assertEquals(speed * 1800, snap.distanceMeters, speed * 1800 * 0.02)
        assertEquals(1_800_000, snap.elapsedMillis)
        assertEquals(2, snap.splits.count { it.complete })
        assertEquals(714_000.0, snap.splits.first().durationMillis.toDouble(), 30_000.0)
        assertEquals(714_000.0, snap.averagePaceMillisPerKm.toDouble(), 20_000.0)
        assertTrue(snap.currentPaceMillisPerKm!! in 650_000L..780_000L)
        assertTrue(snap.speedProfile.isNotEmpty())
    }

    @Test
    fun trackerBeforeFirstFixIsEmpty() {
        val snap = WalkTracker(1_000).snapshot(6_000)
        assertEquals(0.0, snap.distanceMeters, 0.0)
        assertEquals(5_000, snap.elapsedMillis)
        assertEquals(0, snap.pointCount)
        assertNull(snap.currentPaceMillisPerKm)
    }

    @Test
    fun trackerReportsWhetherFixWasUsed() {
        val tracker = WalkTracker(0)
        assertTrue(tracker.onFix(fixAt(0, 0.0)))
        assertEquals(false, tracker.onFix(fixAt(1, 0.5)))
        assertEquals(false, tracker.onFix(fixAt(2, 2.0, accuracy = 50f)))
        var added = 0
        for (s in 3..12) if (tracker.onFix(fixAt(s, 1.5 * s))) added++
        assertTrue(added >= 1)
        assertEquals(1 + added, tracker.track.size)
    }

    @Test
    fun longitudeMovesMeasureTheSameAsLatitudeMoves() {
        val tracker = WalkTracker(0)
        for (s in 0..100) {
            tracker.onFix(GpsFix(s * 1000L, 12.0, 77.0 + 1.5 * s / (111_195.0 * cos(Math.toRadians(12.0))), 5f))
        }
        assertEquals(150.0, tracker.snapshot(100_000).distanceMeters, 6.0)
    }
}

class StrideCalibratorTest {
    private val profile = Profile(heightCm = 180f, sex = Sex.MALE)

    @Test
    fun matchingMeasurementKeepsCalibration() {
        val modelled = StrideModel.distanceMeters(profile, 1400, StrideModel.cadence(1400, 700_000))
        val result = StrideCalibrator.updated(profile, 1400, 700_000, modelled)!!
        assertEquals(1f, result, 0.001f)
    }

    @Test
    fun longerRealStrideRaisesCalibrationGradually() {
        val modelled = StrideModel.distanceMeters(profile, 1400, StrideModel.cadence(1400, 700_000))
        val result = StrideCalibrator.updated(profile, 1400, 700_000, modelled * 1.1)!!
        assertEquals(1.03f, result, 0.002f)
    }

    @Test
    fun repeatedWalksConvergeOnTrueStride() {
        var current = profile
        repeat(20) {
            val modelled = StrideModel.distanceMeters(current, 1400, StrideModel.cadence(1400, 700_000))
            val truth = StrideModel.distanceMeters(profile.copy(strideCalibration = 1.12f), 1400, StrideModel.cadence(1400, 700_000))
            val next = StrideCalibrator.updated(current, 1400, 700_000, truth)
            current = current.copy(strideCalibration = next!!)
            assertTrue(modelled > 0)
        }
        assertEquals(1.12f, current.strideCalibration, 0.01f)
    }

    @Test
    fun extremeRatiosAreClamped() {
        val modelled = StrideModel.distanceMeters(profile, 1400, StrideModel.cadence(1400, 700_000))
        assertEquals(1.09f, StrideCalibrator.updated(profile, 1400, 700_000, modelled * 2)!!, 0.001f)
        assertEquals(0.91f, StrideCalibrator.updated(profile, 1400, 700_000, modelled * 0.5)!!, 0.001f)
    }

    @Test
    fun calibrationStaysWithinBounds() {
        val high = profile.copy(strideCalibration = 1.4f)
        val modelled = StrideModel.distanceMeters(high, 1400, StrideModel.cadence(1400, 700_000))
        assertEquals(1.4f, StrideCalibrator.updated(high, 1400, 700_000, modelled * 1.5)!!, 0.001f)
    }

    @Test
    fun untrustworthyWalksAreSkipped() {
        assertNull(StrideCalibrator.updated(profile, 200, 300_000, 400.0))
        assertNull(StrideCalibrator.updated(profile, 1400, 700_000, 200.0))
        assertNull(StrideCalibrator.updated(profile, 1400, 0, 1000.0))
        assertNull(StrideCalibrator.updated(profile, 1400, 700_000, 100_000.0))
        assertNull(StrideCalibrator.updated(profile, 1400, 7_000_000, 1000.0))
        assertNull(StrideCalibrator.updated(profile.copy(manualStrideCm = 80f), 1400, 700_000, 1000.0))
    }
}
