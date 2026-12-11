package com.step.miui

import com.step.data.MiuiDao
import com.step.data.MiuiHourEntity
import com.step.data.ProfileRepository
import com.step.domain.IntervalHours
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
    fun availability(): MiuiAvailability = source.availability()

    suspend fun sync(full: Boolean = false): Int? {
        if (source.availability() != MiuiAvailability.READY) return null
        val z = zone()
        val today = Instant.ofEpochMilli(nowMillis()).atZone(z).toLocalDate()
        val earliest = ALL_HISTORY_START
        val latest = dao.latestHour()
        val startDay = if (full || latest == null) {
            earliest
        } else {
            maxOf(earliest, Instant.ofEpochMilli(latest).atZone(z).toLocalDate().minusDays(RESYNC_DAYS))
        }
        val from = startDay.atStartOfDay(z).toInstant().toEpochMilli()

        val hours = IntervalHours.toHours(source.read(from), z)
            .filter { it.key >= from && it.value > 0 }
            .map { MiuiHourEntity(it.key, it.value) }
        dao.replaceFrom(from, hours)
        profiles.setLastMiuiSync(nowMillis())
        return hours.size
    }

    private companion object {
        val ALL_HISTORY_START: LocalDate = LocalDate.of(2010, 1, 1)
        const val RESYNC_DAYS = 3L
    }
}
