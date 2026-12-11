package com.step

import android.content.Context
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.healthconnect.AndroidHealthDataSource
import com.step.healthconnect.HealthConnectSync
import com.step.sensor.AndroidStepSensorSource
import com.step.sensor.StepSensorSource
import com.step.tracking.TrackingController

class AppContainer(
    val profiles: ProfileRepository,
    val steps: StepRepository,
    val sensor: StepSensorSource,
    val tracking: TrackingController,
    val healthSync: HealthConnectSync,
) {
    companion object {
        fun create(context: Context): AppContainer {
            val db = StepDatabase.create(context)
            val profiles = ProfileRepository(context)
            val steps = StepRepository(db.stepDao(), db.healthDao(), profiles)
            val sensor = AndroidStepSensorSource(context)
            val healthSync = HealthConnectSync(AndroidHealthDataSource(context), db.healthDao(), db.stepDao(), profiles)
            return AppContainer(profiles, steps, sensor, TrackingController(sensor, steps), healthSync)
        }
    }
}
