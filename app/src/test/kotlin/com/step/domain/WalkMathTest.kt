package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private fun walkSeconds(tracker: WalkTracker, from: Int, to: Int, metersAtFrom: Double, speed: Double = 1.4, offsetNorth: Double = 0.0) {
        for (s in from..to) tracker.onFix(fixAt(s, offsetNorth + metersAtFrom + speed * (s - from)))
    }

    @Test
    fun pausedTimeIsRemovedFromElapsedAndFrozenWhilePaused() {
        val tracker = WalkTracker(10_000_000L)
        walkSeconds(tracker, 0, 100, 0.0)
        tracker.pause(10_000_000L + 100_000)
        assertEquals(100_000, tracker.snapshot(10_000_000L + 100_000).elapsedMillis)
        assertEquals(100_000, tracker.snapshot(10_000_000L + 160_000).elapsedMillis)
        tracker.resume(10_000_000L + 160_000)
        assertEquals(110_000, tracker.snapshot(10_000_000L + 170_000).elapsedMillis)
    }

    @Test
    fun fixesWhilePausedAreIgnored() {
        val tracker = WalkTracker(10_000_000L)
        walkSeconds(tracker, 0, 60, 0.0)
        val before = tracker.track.size
        tracker.pause(10_000_000L + 60_000)
        assertTrue(tracker.paused)
        for (s in 61..120) assertFalse(tracker.onFix(fixAt(s, 90.0 + (s - 60))))
        assertEquals(before, tracker.track.size)
    }

    @Test
    fun distanceCoveredWhilePausedIsNotCounted() {
        val tracker = WalkTracker(10_000_000L)
        walkSeconds(tracker, 0, 120, 0.0)
        val metersBefore = tracker.snapshot(10_000_000L + 120_000).distanceMeters
        tracker.pause(10_000_000L + 120_000)
        tracker.resume(10_000_000L + 240_000)
        walkSeconds(tracker, 240, 360, 700.0)
        val total = tracker.snapshot(10_000_000L + 360_000).distanceMeters
        assertEquals(metersBefore + 1.4 * 120, total, 25.0)
        assertTrue(total < 400.0)
    }

    @Test
    fun pausingDoesNotInflateKilometerTimes() {
        val tracker = WalkTracker(10_000_000L)
        walkSeconds(tracker, 0, 300, 0.0)
        tracker.pause(10_000_000L + 300_000)
        tracker.resume(10_000_000L + 900_000)
        walkSeconds(tracker, 900, 1_500, 420.0, speed = 1.4)
        val snap = tracker.snapshot(10_000_000L + 1_500_000)
        val firstKm = snap.splits.first { it.complete }
        assertEquals(714_000.0, firstKm.durationMillis.toDouble(), 40_000.0)
        assertEquals(714_000.0, snap.averagePaceMillisPerKm.toDouble(), 40_000.0)
    }

    @Test
    fun pointTimesStayIncreasingAcrossAPause() {
        val tracker = WalkTracker(10_000_000L)
        walkSeconds(tracker, 0, 100, 0.0)
        tracker.pause(10_000_000L + 100_000)
        tracker.resume(10_000_000L + 500_000)
        walkSeconds(tracker, 500, 600, 140.0)
        val times = tracker.track.map { it.timeMillis }
        assertEquals(times.sorted(), times)
        assertTrue(times.last() - times.first() < 250_000)
    }

    @Test
    fun pausingAndResumingTwiceBehavesLikeOnce() {
        val tracker = WalkTracker(0)
        tracker.resume(5_000)
        tracker.pause(10_000)
        tracker.pause(20_000)
        tracker.resume(30_000)
        tracker.resume(40_000)
        assertEquals(20_000, tracker.activeMillis(40_000))
    }

    @Test
    fun snapshotReportsPauseRouteAndAccuracy() {
        val tracker = WalkTracker(10_000_000L)
        walkSeconds(tracker, 0, 60, 0.0)
        tracker.onFix(fixAt(61, 90.0, accuracy = 7.6f))
        assertEquals(8, tracker.snapshot(10_061_000L).accuracyMeters)
        assertEquals(tracker.track, tracker.snapshot(10_061_000L).route)
        assertFalse(tracker.snapshot(10_061_000L).paused)
        tracker.pause(10_062_000L)
        assertTrue(tracker.snapshot(10_062_000L).paused)
    }

    @Test
    fun noFixMeansNoAccuracy() {
        assertNull(WalkTracker(0).snapshot(1_000).accuracyMeters)
    }
}
