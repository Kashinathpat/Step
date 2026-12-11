package com.step.healthconnect

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class AndroidHealthDataSource(private val context: Context) : HealthDataSource {
    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    override fun availability(): HealthAvailability = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HealthAvailability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthAvailability.UPDATE_REQUIRED
        else -> HealthAvailability.UNAVAILABLE
    }

    override suspend fun grantedPermissions(): Set<String> = client.permissionController.getGrantedPermissions()

    override suspend fun readHourlySteps(from: Instant, to: Instant): List<HourSteps> {
        val request = AggregateGroupByDurationRequest(
            metrics = setOf(StepsRecord.COUNT_TOTAL),
            timeRangeFilter = TimeRangeFilter.between(from, to),
            timeRangeSlicer = Duration.ofHours(1),
        )
        return client.aggregateGroupByDuration(request).mapNotNull { bucket ->
            bucket.result[StepsRecord.COUNT_TOTAL]?.let { HourSteps(bucket.startTime.toEpochMilli(), it.toInt()) }
        }
    }

    override suspend fun writeHourlySteps(hours: List<HourSteps>, zoneOffsetSeconds: (Long) -> Int) {
        hours.chunked(WRITE_CHUNK).forEach { chunk ->
            val records = chunk.map { hour ->
                val start = Instant.ofEpochMilli(hour.hourStart)
                val offset = ZoneOffset.ofTotalSeconds(zoneOffsetSeconds(hour.hourStart))
                StepsRecord(
                    count = hour.steps.toLong(),
                    startTime = start,
                    startZoneOffset = offset,
                    endTime = start.plus(Duration.ofHours(1)),
                    endZoneOffset = offset,
                    metadata = Metadata.autoRecorded(
                        device = Device(type = Device.TYPE_PHONE),
                        clientRecordId = "step-${hour.hourStart}",
                        clientRecordVersion = hour.steps.toLong(),
                    ),
                )
            }
            client.insertRecords(records)
        }
    }

    companion object {
        private const val WRITE_CHUNK = 500

        fun permissionContract() = PermissionController.createRequestPermissionResultContract()
    }
}
