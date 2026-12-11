package com.step.walk

import com.step.data.ProfileRepository
import com.step.data.WalkRepository
import com.step.domain.Calibration
import com.step.domain.CalibrationInfo
import com.step.domain.StrideCalibrator
import com.step.domain.WalkSample
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class StrideCalibrationUpdater(
    private val walks: WalkRepository,
    private val profiles: ProfileRepository,
) {
    suspend fun apply(extra: WalkSample? = null): Calibration {
        val profile = profiles.current()
        if (profile.manualStrideCm != null) return Calibration(profile.strideCalibration, profile.strideSlope)
        val since = profiles.calibrationSince.first()
        val saved = walks.recentSessions(since, RECENT_WALKS).map { WalkSample(it.steps, it.movingMillis, it.distanceMeters) }
        val calibration = StrideCalibrator.fit(profile, listOfNotNull(extra) + saved) ?: Calibration.NEUTRAL
        profiles.setCalibration(calibration)
        return calibration
    }

    fun observeInfo(): Flow<CalibrationInfo> =
        combine(profiles.profile, walks.observeSessions(), profiles.calibrationSince) { profile, sessions, since ->
            val samples = sessions.filter { it.startMillis >= since }.take(RECENT_WALKS)
                .map { WalkSample(it.steps, it.movingMillis, it.distanceMeters) }
            StrideCalibrator.info(profile, samples)
        }

    private companion object {
        const val RECENT_WALKS = 20
    }
}
