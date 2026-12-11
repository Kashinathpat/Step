package com.step.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

data class WalkSample(val steps: Int, val movingMillis: Long, val distanceMeters: Double)

data class Calibration(val factor: Float, val slopePerSpm: Float) {
    companion object {
        val NEUTRAL = Calibration(1f, 0f)
    }
}

enum class Confidence { NONE, LOW, MEDIUM, HIGH }

data class CalibrationInfo(val walks: Int, val minCadence: Int, val maxCadence: Int, val confidence: Confidence) {
    companion object {
        val NONE = CalibrationInfo(0, 0, 0, Confidence.NONE)
    }
}

object StrideCalibrator {
    const val MIN_DISTANCE_METERS = 300.0
    const val MIN_STEPS = 300
    private const val PRIOR_WEIGHT = 1.5
    private const val MAX_WALK_KM = 3.0
    private const val RECENCY = 0.9
    private const val SLOPE_RIDGE_TOTAL = 60.0
    private const val MAX_SLOPE = 0.006
    private const val HIGH_CONFIDENCE_WALKS = 5
    private const val MEDIUM_CONFIDENCE_WALKS = 3
    private const val HIGH_CONFIDENCE_SPREAD = 0.06
    private val SPEED_RANGE = 0.6..4.5

    private class Point(val cadence: Double, val ratio: Double, val weight: Double)

    fun isValid(profile: Profile, sample: WalkSample): Boolean = point(profile, sample, 1.0) != null

    // Newest walk first. Each walk is compared with the uncalibrated stride at its own cadence, so
    // recomputing from saved walks always gives the same answer regardless of the current calibration.
    fun fit(profile: Profile, walksNewestFirst: List<WalkSample>): Calibration? {
        val points = points(profile, walksNewestFirst)
        if (points.isEmpty()) return null
        val total = points.sumOf { it.weight }
        val meanCadence = points.sumOf { it.weight * it.cadence } / total
        val meanRatio = points.sumOf { it.weight * it.ratio } / total
        val shrunkRatio = (meanRatio * total + PRIOR_WEIGHT) / (total + PRIOR_WEIGHT)

        var slope = 0.0
        if (points.size >= 2) {
            val variance = points.sumOf { it.weight * (it.cadence - meanCadence).pow(2) } / total
            val covariance = points.sumOf { it.weight * (it.cadence - meanCadence) * (it.ratio - meanRatio) } / total
            slope = (covariance / (variance + SLOPE_RIDGE_TOTAL / points.size)).coerceIn(-MAX_SLOPE, MAX_SLOPE)
        }
        val factor = (shrunkRatio - slope * (meanCadence - StrideModel.DEFAULT_CADENCE)).coerceIn(0.7, 1.4)
        return Calibration(factor.toFloat(), slope.toFloat())
    }

    fun info(profile: Profile, walksNewestFirst: List<WalkSample>): CalibrationInfo {
        val points = points(profile, walksNewestFirst)
        if (points.isEmpty()) return CalibrationInfo.NONE
        val total = points.sumOf { it.weight }
        val meanRatio = points.sumOf { it.weight * it.ratio } / total
        val spread = sqrt(points.sumOf { it.weight * (it.ratio - meanRatio).pow(2) } / total)
        val confidence = when {
            points.size >= HIGH_CONFIDENCE_WALKS && spread <= HIGH_CONFIDENCE_SPREAD -> Confidence.HIGH
            points.size >= MEDIUM_CONFIDENCE_WALKS -> Confidence.MEDIUM
            else -> Confidence.LOW
        }
        return CalibrationInfo(
            walks = points.size,
            minCadence = points.minOf { it.cadence }.toInt(),
            maxCadence = points.maxOf { it.cadence }.toInt(),
            confidence = confidence,
        )
    }

    private fun points(profile: Profile, walksNewestFirst: List<WalkSample>): List<Point> {
        val points = ArrayList<Point>()
        for (walk in walksNewestFirst) {
            val rank = points.size
            point(profile, walk, RECENCY.pow(rank))?.let { points += it }
        }
        return points
    }

    private fun point(profile: Profile, walk: WalkSample, recency: Double): Point? {
        if (profile.manualStrideCm != null) return null
        if (walk.steps < MIN_STEPS || walk.distanceMeters < MIN_DISTANCE_METERS || walk.movingMillis <= 0) return null
        if (walk.distanceMeters / (walk.movingMillis / 1000.0) !in SPEED_RANGE) return null
        val cadence = StrideModel.cadence(walk.steps, walk.movingMillis)
        val measured = walk.distanceMeters / walk.steps
        val ratio = (measured / StrideModel.priorStrideMeters(profile, cadence)).coerceIn(0.7, 1.3)
        val weight = min(walk.distanceMeters, MAX_WALK_KM * 1000) / 1000.0 * recency
        return Point(cadence, ratio, max(weight, 1e-6))
    }
}
