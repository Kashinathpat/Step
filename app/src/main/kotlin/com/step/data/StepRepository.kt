package com.step.data

import com.step.domain.CounterReading
import com.step.domain.DayTotal
import com.step.domain.DayStats
import com.step.domain.DayStatsCalculator
import com.step.domain.DeltaResult
import com.step.domain.HistoryMerger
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

class StepRepository(
    private val dao: StepDao,
    private val health: HealthDao,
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
        val from = startMillis(day, z)
        val to = startMillis(day.plusDays(1), z)
        return combine(dao.observeMinutes(from, to), health.observeHours(from, to)) { minutes, hc ->
            HistoryMerger.hourlySteps(minutes.map { it.toSample() }, hc.associate { it.hourStart to it.steps }, z)
        }
    }

    fun observeDays(from: LocalDate, to: LocalDate): Flow<List<DayTotal>> {
        val z = zone()
        val fromMillis = startMillis(from, z)
        val toMillis = startMillis(to.plusDays(1), z)
        return combine(
            profiles.profile,
            dao.observeMinutes(fromMillis, toMillis),
            dao.observeOffsets(from.toEpochDay(), to.toEpochDay()),
            health.observeHours(fromMillis, toMillis),
        ) { profile, minutes, offsets, hcHours ->
            val ownByDay = minutes.groupBy { dayOf(it.minuteStart, z) }
            val hcByDay = hcHours.groupBy { dayOf(it.hourStart, z) }
            val offsetByDay = offsets.associate { it.epochDay to it.steps }
            generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.map { date ->
                val merged = HistoryMerger.merge(
                    own = ownByDay[date].orEmpty().map { it.toSample() },
                    hc = hcByDay[date].orEmpty().associate { it.hourStart to it.steps },
                    offsetSteps = offsetByDay[date.toEpochDay()] ?: 0,
                    zone = z,
                )
                DayTotal(date, DayStatsCalculator.calculate(merged.minutes, profile, merged.offsetSteps))
            }.toList()
        }
    }

    private fun dayOf(millis: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun MinuteBucketEntity.toSample() = MinuteSample(minuteStart, steps, activeMillis)

    private fun startMillis(day: LocalDate, zone: ZoneId) = day.atStartOfDay(zone).toInstant().toEpochMilli()
}
