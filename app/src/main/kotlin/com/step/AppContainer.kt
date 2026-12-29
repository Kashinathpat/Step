package com.step

import android.content.Context
import android.content.Intent
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.data.WalkRepository
import com.step.data.broadcastTicks
import com.step.domain.TodaySummary
import com.step.healthconnect.AndroidHealthDataSource
import com.step.healthconnect.HealthConnectSync
import com.step.miui.AndroidMiuiStepSource
import com.step.miui.MiuiStepSync
import com.step.sensor.AndroidStepSensorSource
import com.step.sensor.StepSensorSource
import com.step.tracking.TrackingController
import com.step.walk.AndroidLocationSource
import com.step.walk.GoogleLocationPrompt
import com.step.walk.LocationPrompt
import com.step.walk.StrideCalibrationUpdater
import com.step.walk.WalkRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class AppContainer(
    val profiles: ProfileRepository,
    val steps: StepRepository,
    val sensor: StepSensorSource,
    val tracking: TrackingController,
    val healthSync: HealthConnectSync,
    val walks: WalkRepository,
    val walkRecorder: WalkRecorder,
    val strideCalibration: StrideCalibrationUpdater,
    val miuiSync: MiuiStepSync,
    val locationPrompt: LocationPrompt,
) {
    fun todaySummary(): Flow<TodaySummary> =
        combine(steps.observeToday(), steps.observeTodayHourly(), profiles.dailyGoal) { stats, hourly, goal ->
            TodaySummary.from(stats, goal, hourly)
        }

    companion object {
        fun create(context: Context): AppContainer {
            val db = StepDatabase.create(context)
            val profiles = ProfileRepository(context)
            val steps = StepRepository(
                db.stepDao(), db.healthDao(), db.miuiDao(), profiles,
                clockChanges = context.broadcastTicks(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED),
            )
            val sensor = AndroidStepSensorSource(context)
            val healthSync = HealthConnectSync(AndroidHealthDataSource(context), db.healthDao(), profiles)
            val walks = WalkRepository(db.walkDao())
            val calibration = StrideCalibrationUpdater(walks, profiles)
            val recorder = WalkRecorder(
                AndroidLocationSource(context), sensor, walks, profiles, calibration, CoroutineScope(SupervisorJob() + Dispatchers.Default),
            )
            return AppContainer(profiles, steps, sensor, TrackingController(sensor, steps), healthSync, walks, recorder, calibration, MiuiStepSync(AndroidMiuiStepSource(context), db.miuiDao(), profiles), GoogleLocationPrompt(context))
        }
    }
}
