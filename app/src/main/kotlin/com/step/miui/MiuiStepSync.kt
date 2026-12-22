package com.step.miui

import com.step.data.MiuiDao
import com.step.data.MiuiHourEntity
import com.step.data.ProfileRepository
import com.step.domain.IntervalHours
import com.step.domain.SyncAge
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class MiuiStepSync(
    private val source: MiuiStepSource,
    private val dao: MiuiDao,
    private val profiles: ProfileRepository,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val running = Mutex()

    fun availability(): MiuiAvailability = source.availability()

    suspend fun sync(full: Boolean = false): Int? = running.withLock {
        if (source.availability() != MiuiAvailability.READY) return@withLock null
        val z = zone()
        val latest = dao.latestHour()
        val startDay = if (full || latest == null) {
            ALL_HISTORY_START
        } else {
            maxOf(ALL_HISTORY_START, Instant.ofEpochMilli(minOf(latest, nowMillis())).atZone(z).toLocalDate().minusDays(RESYNC_DAYS))
        }
        val from = startDay.atStartOfDay(z).toInstant().toEpochMilli()

        val hours = IntervalHours.toHours(source.read(from), z)
            .filter { it.key >= from && it.value > 0 }
            .map { MiuiHourEntity(it.key, it.value) }
        dao.replaceFrom(from, hours)
        profiles.setLastMiuiSync(nowMillis())
        hours.size
    }

    suspend fun syncIfStale() {
        if (!SyncAge.isFresh(profiles.lastMiuiSync.first(), nowMillis())) sync()
    }

    private companion object {
        val ALL_HISTORY_START: LocalDate = LocalDate.of(2010, 1, 1)
        const val RESYNC_DAYS = 3L
    }
}
