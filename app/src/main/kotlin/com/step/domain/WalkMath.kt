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
    val route: List<TrackPoint> = emptyList(),
    val accuracyMeters: Int? = null,
    val paused: Boolean = false,
)

class WalkTracker(
    val startMillis: Long,
    private val newFilter: () -> GpsTrackFilter = { GpsTrackFilter() },
) {
    private var filter = newFilter()
    private val points = ArrayList<TrackPoint>()
    private var pausedSince: Long? = null
    private var pausedTotal = 0L
    private var distanceBase = 0.0
    private var lastAccuracy: Float? = null

    val track: List<TrackPoint> get() = points
    val paused: Boolean get() = pausedSince != null

    fun pause(nowMillis: Long) {
        if (pausedSince == null) pausedSince = nowMillis
    }

    // A fresh filter after a pause keeps whatever distance was covered while paused out of the walk.
    fun resume(nowMillis: Long) {
        val since = pausedSince ?: return
        pausedTotal += (nowMillis - since).coerceAtLeast(0)
        pausedSince = null
        filter = newFilter()
        distanceBase = points.lastOrNull()?.distanceMeters ?: 0.0
    }

    fun activeMillis(nowMillis: Long): Long = ((pausedSince ?: nowMillis) - startMillis - pausedTotal).coerceAtLeast(0)

    fun onFix(fix: GpsFix): Boolean {
        if (pausedSince != null) return false
        lastAccuracy = fix.accuracyMeters
        val point = filter.accept(fix) ?: return false
        points += TrackPoint(point.timeMillis - pausedTotal, point.latitude, point.longitude, distanceBase + point.distanceMeters)
        return true
    }

    fun snapshot(nowMillis: Long): WalkSnapshot = WalkSnapshot(
        distanceMeters = points.lastOrNull()?.distanceMeters ?: 0.0,
        elapsedMillis = activeMillis(nowMillis),
        currentPaceMillisPerKm = WalkMath.currentPaceMillisPerKm(points),
        averagePaceMillisPerKm = WalkMath.averagePaceMillisPerKm(points),
        splits = WalkMath.splits(points),
        speedProfile = WalkMath.speedProfile(points),
        route = points.toList(),
        accuracyMeters = lastAccuracy?.let { Math.round(it) },
        paused = paused,
    )
}
