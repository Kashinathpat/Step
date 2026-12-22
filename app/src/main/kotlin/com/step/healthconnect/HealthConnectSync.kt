package com.step.healthconnect

import com.step.data.HcHourEntity
import com.step.data.HealthDao
import com.step.data.ProfileRepository
import com.step.domain.SyncAge
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

sealed interface HealthStatus {
    data object Unavailable : HealthStatus
    data object UpdateRequired : HealthStatus
    data object NotConnected : HealthStatus
    data class Connected(val hasHistory: Boolean, val background: BackgroundRead) : HealthStatus
}

enum class BackgroundRead { ALLOWED, NOT_ALLOWED, UNSUPPORTED }

data class SyncReport(val importedHours: Int)

class HealthConnectSync(
    private val source: HealthDataSource,
    private val health: HealthDao,
    private val profiles: ProfileRepository,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val running = Mutex()

    suspend fun status(): HealthStatus {
        when (source.availability()) {
            HealthAvailability.UNAVAILABLE -> return HealthStatus.Unavailable
            HealthAvailability.UPDATE_REQUIRED -> return HealthStatus.UpdateRequired
            HealthAvailability.AVAILABLE -> Unit
        }
        val granted = source.grantedPermissions()
        if (HealthPermissions.READ_STEPS !in granted) return HealthStatus.NotConnected
        val background = when {
            HealthPermissions.READ_BACKGROUND in granted -> BackgroundRead.ALLOWED
            source.backgroundReadSupported() -> BackgroundRead.NOT_ALLOWED
            else -> BackgroundRead.UNSUPPORTED
        }
        return HealthStatus.Connected(HealthPermissions.READ_HISTORY in granted, background)
    }

    suspend fun sync(full: Boolean = false, inBackground: Boolean = false): SyncReport? = running.withLock {
        val status = status() as? HealthStatus.Connected ?: return@withLock null
        if (inBackground && status.background != BackgroundRead.ALLOWED) return@withLock null
        val imported = importHours(status, full)
        profiles.setLastHealthSync(nowMillis())
        SyncReport(imported)
    }

    suspend fun syncIfStale() {
        if (!SyncAge.isFresh(profiles.lastHealthSync.first(), nowMillis())) sync()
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
            maxOf(earliest, Instant.ofEpochMilli(minOf(latest, nowMillis())).atZone(z).toLocalDate().minusDays(RESYNC_DAYS))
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

    private companion object {
        const val MAX_HISTORY_DAYS = 3650L
        const val FREE_HISTORY_DAYS = 30L
        const val RESYNC_DAYS = 3L
        const val CHUNK_DAYS = 30L
    }
}
