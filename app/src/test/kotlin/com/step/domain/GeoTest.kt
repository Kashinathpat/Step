package com.step.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.cos
import kotlin.random.Random

class GeoTest {
    @Test
    fun haversineKnownDistances() {
        assertEquals(0.0, Geo.distanceMeters(10.0, 20.0, 10.0, 20.0), 1e-9)
        assertEquals(111_195.0, Geo.distanceMeters(0.0, 0.0, 1.0, 0.0), 50.0)
        assertEquals(111_195.0 * cos(Math.toRadians(60.0)), Geo.distanceMeters(60.0, 0.0, 60.0, 1.0), 100.0)
        assertEquals(Geo.distanceMeters(10.0, 20.0, 10.5, 20.5), Geo.distanceMeters(10.5, 20.5, 10.0, 20.0), 1e-6)
    }

    private fun fix(seconds: Int, northMeters: Double, accuracy: Float = 5f, eastMeters: Double = 0.0) =
        GpsFix(
            1_000_000L + seconds * 1000L,
            12.0 + northMeters / 111_195.0,
            77.0 + eastMeters / (111_195.0 * cos(Math.toRadians(12.0))),
            accuracy,
        )

    @Test
    fun firstGoodFixStartsTheTrack() {
        val point = GpsTrackFilter().accept(fix(0, 0.0))
        assertNotNull(point)
        assertEquals(0.0, point!!.distanceMeters, 0.0)
    }

    @Test
    fun poorAccuracyFixesAreRejected() {
        val filter = GpsTrackFilter()
        assertNull(filter.accept(fix(0, 0.0, accuracy = 35f)))
        assertNotNull(filter.accept(fix(1, 0.0, accuracy = 20f)))
    }

    @Test
    fun speedSpikesAreRejectedAndTrackContinues() {
        val filter = GpsTrackFilter()
        for (s in 0..10) filter.accept(fix(s, 1.4 * s))
        assertNull(filter.accept(fix(11, 400.0)))
        var last: TrackPoint? = null
        for (s in 12..30) filter.accept(fix(s, 1.4 * s))?.let { last = it }
        assertEquals(1.4 * 30, last!!.distanceMeters, 12.0)
    }

    @Test
    fun outOfOrderFixesAreIgnored() {
        val filter = GpsTrackFilter()
        filter.accept(fix(5, 0.0))
        assertNull(filter.accept(fix(4, 1.0)))
        assertNull(filter.accept(fix(5, 1.0)))
    }

    @Test
    fun jitterWhileStandingStillAddsNoDistance() {
        val filter = GpsTrackFilter()
        val random = Random(1)
        var last: TrackPoint? = null
        for (s in 0 until 300) {
            val north = random.nextDouble(-3.0, 3.0)
            val east = random.nextDouble(-3.0, 3.0)
            filter.accept(fix(s, north, 5f, east))?.let { last = it }
        }
        assertEquals(0.0, last?.distanceMeters ?: 0.0, 10.0)
    }

    @Test
    fun noisyStraightWalkMeasuresWithinTwoPercent() {
        val filter = GpsTrackFilter()
        val random = Random(42)
        var last: TrackPoint? = null
        val speed = 1.4
        for (s in 0..1200) {
            val trueNorth = speed * s
            val noisy = fix(s, trueNorth + random.nextDouble(-4.0, 4.0), 5f, random.nextDouble(-4.0, 4.0))
            filter.accept(noisy)?.let { last = it }
        }
        val trueDistance = speed * 1200
        assertEquals(trueDistance, last!!.distanceMeters, trueDistance * 0.02)
    }
}
