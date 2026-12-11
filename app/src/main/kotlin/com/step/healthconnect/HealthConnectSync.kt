package com.step.healthconnect

import com.step.data.HcHourEntity
import com.step.data.HealthDao
import com.step.data.ProfileRepository
import com.step.data.StepDao
import com.step.domain.HistoryMerger
import com.step.domain.MinuteSample
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

sealed interface HealthStatus {
    data object Unavailable : HealthStatus
    data object UpdateRequired : HealthStatus
    data object NotConnected : HealthStatus
    data class Connected(val canWrite: Boolean, val hasHistory: Boolean) : HealthStatus
}

data class SyncReport(val importedHours: Int, val writtenHours: Int)

class HealthConnectSync(
    private val source: HealthDataSource,
    private val health: HealthDao,
    private val steps: StepDao,
    private val profiles: ProfileRepository,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend fun status(): HealthStatus {
        when (source.availability()) {
            HealthAvailability.UNAVAILABLE -> return HealthStatus.Unavailable
            HealthAvailability.UPDATE_REQUIRED -> return HealthStatus.UpdateRequired
            HealthAvailability.AVAILABLE -> Unit
        }
        val granted = source.grantedPermissions()
        if (HealthPermissions.READ_STEPS !in granted) return HealthStatus.NotConnected
        return HealthStatus.Connected(
            canWrite = HealthPermissions.WRITE_STEPS in granted,
            hasHistory = HealthPermissions.READ_HISTORY in granted,
        )
    }

    suspend fun sync(full: Boolean = false): SyncReport? {
        val status = status() as? HealthStatus.Connected ?: return null
        val imported = importHours(status, full)
        val written = if (status.canWrite) writeOwnHours() else 0
        profiles.setLastHealthSync(nowMillis())
        return SyncReport(imported, written)
    }

    private suspend fun importHours(status: HealthStatus.Connected, full: Boolean): Int {
        val z = zone()
        val today = Instant.ofEpochMilli(nowMillis()).atZone(z).toLocalDate()
        val maxBackDays = if (status.hasHistory) MAX_HISTORY_DAYS else FREE_HISTORY_DAYS
        val earliest = today.minusDays(maxBackDays)
        val latest = health.latestHour()
        val startDay = if (full || latest == null) {
            earliest
        } else {
            maxOf(earliest, Instant.ofEpochMilli(latest).atZone(z).toLocalDate().minusDays(RESYNC_DAYS))
        }
        val end = Instant.ofEpochMilli(nowMillis()).atZone(z).truncatedTo(ChronoUnit.HOURS).plusHours(1).toInstant()

        var imported = 0
        var cursor: LocalDate = startDay
        while (true) {
            val chunkStart = cursor.atStartOfDay(z).toInstant()
            if (!chunkStart.isBefore(end)) break
            val chunkEnd = minOf(cursor.plusDays(CHUNK_DAYS).atStartOfDay(z).toInstant(), end)
            val rows = source.readHourlySteps(chunkStart, chunkEnd)
                .filter { it.steps > 0 }
                .map { HcHourEntity(it.hourStart, it.steps) }
            health.replaceRange(chunkStart.toEpochMilli(), chunkEnd.toEpochMilli(), rows)
            imported += rows.size
            cursor = cursor.plusDays(CHUNK_DAYS)
        }
        return imported
    }

    private suspend fun writeOwnHours(): Int {
        val z = zone()
        val now = Instant.ofEpochMilli(nowMillis()).atZone(z)
        val from = now.toLocalDate().minusDays(WRITE_DAYS).atStartOfDay(z).toInstant().toEpochMilli()
        val currentHour = now.truncatedTo(ChronoUnit.HOURS).toInstant().toEpochMilli()
        val samples = steps.minutes(from, currentHour).map { MinuteSample(it.minuteStart, it.steps, it.activeMillis) }
        val hours = HistoryMerger.ownByHour(samples, z)
            .filter { it.value > 0 }
            .map { HourSteps(it.key, it.value) }
            .sortedBy { it.hourStart }
        if (hours.isEmpty()) return 0
        source.writeHourlySteps(hours) { z.rules.getOffset(Instant.ofEpochMilli(it)).totalSeconds }
        return hours.size
    }

    private companion object {
        const val MAX_HISTORY_DAYS = 365L
        const val FREE_HISTORY_DAYS = 30L
        const val RESYNC_DAYS = 3L
        const val CHUNK_DAYS = 30L
        const val WRITE_DAYS = 7L
    }
}
