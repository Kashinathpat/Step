package com.step.healthconnect

import java.time.Instant

class FakeHealthDataSource(
    var availability: HealthAvailability = HealthAvailability.AVAILABLE,
    var granted: Set<String> = HealthPermissions.ALL,
) : HealthDataSource {
    val stepsByHour = mutableMapOf<Long, Int>()
    val reads = mutableListOf<Pair<Instant, Instant>>()
    val written = mutableListOf<HourSteps>()
    val offsets = mutableListOf<Int>()
    var failReads = false

    override fun availability() = availability

    override suspend fun grantedPermissions() = granted

    override suspend fun readHourlySteps(from: Instant, to: Instant): List<HourSteps> {
        if (failReads) error("read failed")
        reads += from to to
        return stepsByHour.filterKeys { it >= from.toEpochMilli() && it < to.toEpochMilli() }
            .map { HourSteps(it.key, it.value) }
            .sortedBy { it.hourStart }
    }

    override suspend fun writeHourlySteps(hours: List<HourSteps>, zoneOffsetSeconds: (Long) -> Int) {
        written += hours
        hours.forEach { offsets += zoneOffsetSeconds(it.hourStart) }
    }
}
