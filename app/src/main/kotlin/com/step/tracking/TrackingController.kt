package com.step.tracking

import com.step.data.StepRepository
import com.step.domain.CounterReading
import com.step.domain.StepDeltaEngine
import com.step.sensor.StepSensorSource
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.ZoneId

class TrackingController(
    private val source: StepSensorSource,
    private val steps: StepRepository,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {
    private val mutex = Mutex()

    val available: Boolean get() = source.available

    suspend fun run() {
        source.readings().collect { handle(it) }
    }

    suspend fun sync() {
        source.readOnce()?.let { handle(it) }
    }

    private suspend fun handle(reading: CounterReading) = mutex.withLock {
        val previous = steps.lastReading()
        if (previous == null) recordPreInstallSteps(reading)
        steps.record(StepDeltaEngine.process(previous, reading))
    }

    // Steps counted since boot are today's only if the phone booted today.
    private suspend fun recordPreInstallSteps(reading: CounterReading) {
        val z = zone()
        val today = Instant.ofEpochMilli(reading.timeMillis).atZone(z).toLocalDate()
        val bootTime = reading.timeMillis - reading.sinceBootMillis
        val bootedToday = bootTime >= today.atStartOfDay(z).toInstant().toEpochMilli()
        if (bootedToday && reading.counter > 0) steps.addOffset(today, reading.counter.toInt())
    }
}
