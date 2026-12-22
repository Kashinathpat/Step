package com.step.healthconnect

import kotlinx.coroutines.yield
import java.time.Instant

class FakeHealthDataSource(
    var availability: HealthAvailability = HealthAvailability.AVAILABLE,
    var granted: Set<String> = HealthPermissions.ALL,
) : HealthDataSource {
    val stepsByHour = mutableMapOf<Long, Int>()
    val reads = mutableListOf<Pair<Instant, Instant>>()
    var failReads = false
    var backgroundSupported = true
    var overlapped = false
    private var reading = false

    override fun availability() = availability

    override fun backgroundReadSupported() = backgroundSupported

    override suspend fun grantedPermissions() = granted

    override suspend fun readHourlySteps(from: Instant, to: Instant): List<HourSteps> {
        if (failReads) error("read failed")
        reads += from to to
        if (reading) overlapped = true
        reading = true
        yield()
        reading = false
        return stepsByHour.filterKeys { it >= from.toEpochMilli() && it < to.toEpochMilli() }
            .map { HourSteps(it.key, it.value) }
            .sortedBy { it.hourStart }
    }
}
