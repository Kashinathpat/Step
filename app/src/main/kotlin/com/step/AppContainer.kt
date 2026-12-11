package com.step

import android.content.Context
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.sensor.AndroidStepSensorSource
import com.step.sensor.StepSensorSource
import com.step.tracking.TrackingController

class AppContainer(
    val profiles: ProfileRepository,
    val steps: StepRepository,
    val sensor: StepSensorSource,
    val tracking: TrackingController,
) {
    companion object {
        fun create(context: Context): AppContainer {
            val db = StepDatabase.create(context)
            val profiles = ProfileRepository(context)
            val steps = StepRepository(db.stepDao(), profiles)
            val sensor = AndroidStepSensorSource(context)
            return AppContainer(profiles, steps, sensor, TrackingController(sensor, steps))
        }
    }
}
