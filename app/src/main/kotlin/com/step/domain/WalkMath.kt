package com.step.domain

data class SpeedPoint(val distanceMeters: Double, val speedKmh: Double)

object WalkMath {
    private const val PROFILE_STEP_METERS = 100.0
    private const val MOVING_SPEED_MPS = 0.5
    private const val CURRENT_PACE_WINDOW_MILLIS = 30_000L
    private const val CURRENT_PACE_MIN_METERS = 15.0

    fun segments(points: List<TrackPoint>): Sequence<Segment> =
        points.asSequence().zipWithNext { a, b ->
            Segment(b.distanceMeters - a.distanceMeters, b.timeMillis - a.timeMillis)
        }

    fun splits(points: List<TrackPoint>): List<Split> = SplitCalculator.splits(segments(points))

    fun movingMillis(points: List<TrackPoint>): Long = segments(points)
        .filter { it.durationMillis > 0 && it.distanceMeters * 1000.0 / it.durationMillis >= MOVING_SPEED_MPS }
        .sumOf { it.durationMillis }

    fun averagePaceMillisPerKm(points: List<TrackPoint>): Long {
        val last = points.lastOrNull() ?: return 0
        if (last.distanceMeters < 10.0) return 0
        return ((last.timeMillis - points.first().timeMillis) * 1000.0 / last.distanceMeters).toLong()
    }

    fun currentPaceMillisPerKm(points: List<TrackPoint>): Long? {
        val last = points.lastOrNull() ?: return null
        val from = points.last { last.timeMillis - it.timeMillis >= CURRENT_PACE_WINDOW_MILLIS || it === points.first() }
        val meters = last.distanceMeters - from.distanceMeters
        if (meters < CURRENT_PACE_MIN_METERS) return null
        return ((last.timeMillis - from.timeMillis) * 1000.0 / meters).toLong()
    }

    fun speedProfile(points: List<TrackPoint>): List<SpeedPoint> {
        val result = mutableListOf<SpeedPoint>()
        var anchor = points.firstOrNull() ?: return result
        for (point in points) {
            val meters = point.distanceMeters - anchor.distanceMeters
            if (meters >= PROFILE_STEP_METERS) {
                val seconds = (point.timeMillis - anchor.timeMillis) / 1000.0
                if (seconds > 0) result += SpeedPoint(point.distanceMeters, meters / seconds * 3.6)
                anchor = point
            }
        }
        return result
    }
}

data class WalkSnapshot(
    val distanceMeters: Double,
    val elapsedMillis: Long,
    val currentPaceMillisPerKm: Long?,
    val averagePaceMillisPerKm: Long,
    val splits: List<Split>,
    val speedProfile: List<SpeedPoint>,
    val pointCount: Int,
)

class WalkTracker(
    val startMillis: Long,
    private val filter: GpsTrackFilter = GpsTrackFilter(),
) {
    private val points = ArrayList<TrackPoint>()

    val track: List<TrackPoint> get() = points

    fun onFix(fix: GpsFix): Boolean {
        val point = filter.accept(fix) ?: return false
        points += point
        return true
    }

    fun snapshot(nowMillis: Long): WalkSnapshot = WalkSnapshot(
        distanceMeters = points.lastOrNull()?.distanceMeters ?: 0.0,
        elapsedMillis = (nowMillis - startMillis).coerceAtLeast(0),
        currentPaceMillisPerKm = WalkMath.currentPaceMillisPerKm(points),
        averagePaceMillisPerKm = WalkMath.averagePaceMillisPerKm(points),
        splits = WalkMath.splits(points),
        speedProfile = WalkMath.speedProfile(points),
        pointCount = points.size,
    )
}

object StrideCalibrator {
    const val MIN_DISTANCE_METERS = 300.0
    const val MIN_STEPS = 300
    private const val SMOOTHING = 0.3f
    private val SPEED_RANGE = 0.6..4.5

    // Moves the calibration toward what GPS measured; null when the walk is too short or odd to trust.
    fun updated(profile: Profile, steps: Int, movingMillis: Long, gpsMeters: Double): Float? {
        if (profile.manualStrideCm != null) return null
        if (steps < MIN_STEPS || gpsMeters < MIN_DISTANCE_METERS || movingMillis <= 0) return null
        if (gpsMeters / (movingMillis / 1000.0) !in SPEED_RANGE) return null
        val cadence = StrideModel.cadence(steps, movingMillis)
        val modelled = StrideModel.distanceMeters(profile, steps, cadence)
        val ratio = (gpsMeters / modelled).toFloat().coerceIn(0.7f, 1.3f)
        return (profile.strideCalibration * ((1 - SMOOTHING) + SMOOTHING * ratio)).coerceIn(0.7f, 1.4f)
    }
}
