package com.step.tracking

import com.step.domain.CounterReading
import com.step.sensor.StepSensorSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

class FakeStepSensorSource(override val available: Boolean = true) : StepSensorSource {
    val events = MutableSharedFlow<CounterReading>(extraBufferCapacity = 64)
    var current: CounterReading? = null

    override fun readings(): Flow<CounterReading> = events

    override suspend fun readOnce(): CounterReading? = current
}
