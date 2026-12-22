package com.step.miui

import com.step.domain.StepInterval

class FakeMiuiStepSource(var availability: MiuiAvailability = MiuiAvailability.READY) : MiuiStepSource {
    val intervals = mutableListOf<StepInterval>()
    val reads = mutableListOf<Long>()
    var failReads = false

    override fun availability() = availability

    override suspend fun read(endedAfterMillis: Long, endedByMillis: Long): List<StepInterval> {
        if (failReads) error("read failed")
        reads += endedAfterMillis
        return intervals.filter { it.end > endedAfterMillis && it.end <= endedByMillis }.sortedBy { it.start }
    }
}
