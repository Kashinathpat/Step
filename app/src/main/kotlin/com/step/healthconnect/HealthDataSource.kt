package com.step.healthconnect

import java.time.Instant

data class HourSteps(val hourStart: Long, val steps: Int)

enum class HealthAvailability { AVAILABLE, UPDATE_REQUIRED, UNAVAILABLE }

object HealthPermissions {
    const val READ_STEPS = "android.permission.health.READ_STEPS"
    const val WRITE_STEPS = "android.permission.health.WRITE_STEPS"
    const val READ_HISTORY = "android.permission.health.READ_HEALTH_DATA_HISTORY"
    const val READ_BACKGROUND = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

    val ALL = setOf(READ_STEPS, WRITE_STEPS, READ_HISTORY, READ_BACKGROUND)
}

interface HealthDataSource {
    fun availability(): HealthAvailability
    suspend fun grantedPermissions(): Set<String>
    suspend fun readHourlySteps(from: Instant, to: Instant): List<HourSteps>
    suspend fun writeHourlySteps(hours: List<HourSteps>, zoneOffsetSeconds: (Long) -> Int)
}
