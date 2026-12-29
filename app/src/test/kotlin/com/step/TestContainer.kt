package com.step

import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.data.WalkRepository
import com.step.healthconnect.FakeHealthDataSource
import com.step.healthconnect.HealthConnectSync
import com.step.miui.FakeMiuiStepSource
import com.step.miui.MiuiStepSync
import com.step.tracking.FakeStepSensorSource
import com.step.tracking.TrackingController
import com.step.walk.FakeLocationSource
import com.step.walk.LocationPrompt
import com.step.walk.StrideCalibrationUpdater
import com.step.walk.WalkRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

fun testContainer(
    db: StepDatabase,
    profiles: ProfileRepository,
    sensor: FakeStepSensorSource = FakeStepSensorSource(),
    location: FakeLocationSource = FakeLocationSource(),
    locationPrompt: LocationPrompt = LocationPrompt { null },
): AppContainer {
    val steps = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), profiles)
    val walks = WalkRepository(db.walkDao())
    val calibration = StrideCalibrationUpdater(walks, profiles)
    val recorder = WalkRecorder(location, sensor, walks, profiles, calibration, CoroutineScope(Dispatchers.Default))
    return AppContainer(
        profiles, steps, sensor, TrackingController(sensor, steps),
        HealthConnectSync(FakeHealthDataSource(), db.healthDao(), profiles), walks, recorder, calibration,
        MiuiStepSync(FakeMiuiStepSource(), db.miuiDao(), profiles),
        locationPrompt,
    )
}
