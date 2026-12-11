package com.step.data

import com.step.domain.CounterReading
import com.step.domain.DayStats
import com.step.domain.DayStatsCalculator
import com.step.domain.DeltaResult
import com.step.domain.MinuteSample
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DayTotal(val date: LocalDate, val stats: DayStats)

class StepRepository(
    private val dao: StepDao,
    private val profiles: ProfileRepository,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    suspend fun lastReading(): CounterReading? = dao.counterState()?.let {
        CounterReading(it.counter, it.bootCount, it.timeMillis, it.sinceBootMillis)
    }

    suspend fun record(result: DeltaResult) = dao.apply(result)

    suspend fun addOffset(day: LocalDate, steps: Int) {
        dao.putOffset(DailyOffsetEntity(day.toEpochDay(), steps))
    }

    fun today(): LocalDate = Instant.ofEpochMilli(nowMillis()).atZone(zone()).toLocalDate()

    private fun todayFlow(): Flow<LocalDate> = flow {
        while (true) {
            val day = today()
            emit(day)
            delay(startMillis(day.plusDays(1), zone()) - nowMillis() + 1)
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeToday(): Flow<DayStats> = todayFlow().flatMapLatest { observeDay(it) }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTodayHourly(): Flow<List<Int>> = todayFlow().flatMapLatest { observeHourly(it) }

    fun observeDay(day: LocalDate): Flow<DayStats> =
        observeDays(day, day).map { it.single().stats }

    fun observeHourly(day: LocalDate): Flow<List<Int>> {
        val z = zone()
        return dao.observeMinutes(startMillis(day, z), startMillis(day.plusDays(1), z)).map { minutes ->
            val hours = IntArray(24)
            minutes.forEach { hours[Instant.ofEpochMilli(it.minuteStart).atZone(z).hour] += it.steps }
            hours.toList()
        }
    }

    fun observeDays(from: LocalDate, to: LocalDate): Flow<List<DayTotal>> {
        val z = zone()
        return combine(
            profiles.profile,
            dao.observeMinutes(startMillis(from, z), startMillis(to.plusDays(1), z)),
            dao.observeOffsets(from.toEpochDay(), to.toEpochDay()),
        ) { profile, minutes, offsets ->
            val byDay = minutes.groupBy { Instant.ofEpochMilli(it.minuteStart).atZone(z).toLocalDate() }
            val offsetByDay = offsets.associate { it.epochDay to it.steps }
            generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { date ->
                val samples = byDay[date].orEmpty().map { MinuteSample(it.minuteStart, it.steps, it.activeMillis) }
                DayTotal(date, DayStatsCalculator.calculate(samples, profile, offsetByDay[date.toEpochDay()] ?: 0))
            }.toList()
        }
    }

    private fun startMillis(day: LocalDate, zone: ZoneId) = day.atStartOfDay(zone).toInstant().toEpochMilli()
}
