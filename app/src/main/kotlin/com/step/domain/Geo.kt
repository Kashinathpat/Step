package com.step.domain

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GpsFix(
    val timeMillis: Long,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
)

data class TrackPoint(
    val timeMillis: Long,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
)

object Geo {
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val p1 = Math.toRadians(lat1)
        val p2 = Math.toRadians(lat2)
        val dLat = p2 - p1
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(p1) * cos(p2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_METERS * asin(sqrt(a))
    }
}

class GpsTrackFilter(
    private val maxAccuracyMeters: Float = MAX_ACCURACY_METERS,
    private val maxSpeedMps: Double = 12.0,
    private val minMoveMeters: Double = 10.0,
    private val accelerationNoise: Double = 0.3,
) {
    private class Axis(measurement: Double, variance: Double) {
        var position = measurement
        var velocity = 0.0
        var p00 = variance
        var p01 = 0.0
        var p11 = INITIAL_VELOCITY_VARIANCE

        fun predict(dt: Double, q: Double) {
            position += velocity * dt
            val q2 = q * q
            p00 += 2 * dt * p01 + dt * dt * p11 + q2 * dt.pow(4) / 4
            p01 += dt * p11 + q2 * dt.pow(3) / 2
            p11 += q2 * dt * dt
        }

        fun update(measurement: Double, variance: Double) {
            val s = p00 + variance
            val k0 = p00 / s
            val k1 = p01 / s
            val innovation = measurement - position
            position += k0 * innovation
            velocity += k1 * innovation
            val newP11 = p11 - k1 * p01
            p00 *= 1 - k0
            p01 *= 1 - k0
            p11 = newP11
        }
    }

    private var originLat = 0.0
    private var originLon = 0.0
    private var metersPerDegreeLon = 0.0
    private var east: Axis? = null
    private var north: Axis? = null
    private var lastTime = 0L
    private var emitted: TrackPoint? = null

    fun accept(fix: GpsFix): TrackPoint? {
        if (fix.accuracyMeters > maxAccuracyMeters) return null
        val variance = max(fix.accuracyMeters.toDouble(), 1.0).pow(2)
        val e = east
        val n = north
        if (e == null || n == null) {
            originLat = fix.latitude
            originLon = fix.longitude
            metersPerDegreeLon = METERS_PER_DEGREE * cos(Math.toRadians(fix.latitude))
            east = Axis(0.0, variance)
            north = Axis(0.0, variance)
        } else {
            val seconds = (fix.timeMillis - lastTime) / 1000.0
            if (seconds <= 0.0) return null
            val x = (fix.longitude - originLon) * metersPerDegreeLon
            val y = (fix.latitude - originLat) * METERS_PER_DEGREE
            if (hypot(x - e.position, y - n.position) / seconds > maxSpeedMps) return null
            e.predict(seconds, accelerationNoise)
            n.predict(seconds, accelerationNoise)
            e.update(x, variance)
            n.update(y, variance)
        }
        lastTime = fix.timeMillis

        val x = east!!.position
        val y = north!!.position
        val lat = originLat + y / METERS_PER_DEGREE
        val lon = originLon + x / metersPerDegreeLon
        val previous = emitted
        if (previous == null) {
            return TrackPoint(fix.timeMillis, lat, lon, 0.0).also { emitted = it }
        }
        val moved = Geo.distanceMeters(previous.latitude, previous.longitude, lat, lon)
        if (moved < minMoveMeters) return null
        return TrackPoint(fix.timeMillis, lat, lon, previous.distanceMeters + moved).also { emitted = it }
    }

    companion object {
        const val MAX_ACCURACY_METERS = 20f
        private const val METERS_PER_DEGREE = 111_194.9
        private const val INITIAL_VELOCITY_VARIANCE = 4.0
    }
}
