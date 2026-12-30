package com.step.data

import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableSharedFlow
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Calibration
import com.step.domain.CounterReading
import com.step.domain.DeltaResult
import com.step.domain.MinuteAllocation
import com.step.domain.Profile
import com.step.domain.Sex
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class StepRepositoryTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val day = LocalDate.of(2026, 3, 10)
    private lateinit var db: StepDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var repo: StepRepository

    private fun at(date: LocalDate, hour: Int, minute: Int = 0) =
        date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun result(vararg allocations: MinuteAllocation) =
        DeltaResult(CounterReading(1, 1, 0, 0), allocations.toList())

    @Before
    fun setUp() = runTest {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        profiles = memoryProfileRepository { day }
        profiles.save(Profile(heightCm = 180f, weightKg = 70f, sex = Sex.MALE))
        repo = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), profiles, zone = { zone })
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun lastReadingRoundTrips() = runTest {
        assertNull(repo.lastReading())
        val reading = CounterReading(900, 2, 5_000, 777)
        repo.record(DeltaResult(reading, emptyList()))
        assertEquals(reading, repo.lastReading())
    }

    @Test
    fun dayStatsSumMinutesInLocalDay() = runTest {
        repo.record(result(MinuteAllocation(at(day, 8), 100, 60_000), MinuteAllocation(at(day, 9), 200, 90_000)))
        val stats = repo.observeDay(day).first()
        assertEquals(300, stats.steps)
        assertEquals(150_000, stats.activeMillis)
    }

    @Test
    fun dayBoundaryUsesLocalMidnight() = runTest {
        repo.record(
            result(
                MinuteAllocation(at(day, 23, 59), 10, 1_000),
                MinuteAllocation(at(day.plusDays(1), 0, 0), 20, 1_000),
                MinuteAllocation(at(day.minusDays(1), 23, 59), 5, 1_000),
            )
        )
        assertEquals(10, repo.observeDay(day).first().steps)
        assertEquals(20, repo.observeDay(day.plusDays(1)).first().steps)
    }

    @Test
    fun offsetIsAddedToDay() = runTest {
        repo.addOffset(day, 1200)
        repo.record(result(MinuteAllocation(at(day, 10), 50, 30_000)))
        assertEquals(1250, repo.observeDay(day).first().steps)
    }

    @Test
    fun hourlyBucketsByLocalHour() = runTest {
        repo.record(
            result(
                MinuteAllocation(at(day, 7, 5), 30, 1_000),
                MinuteAllocation(at(day, 7, 50), 40, 1_000),
                MinuteAllocation(at(day, 18, 0), 100, 1_000),
            )
        )
        val hours = repo.observeHourly(day).first()
        assertEquals(24, hours.size)
        assertEquals(70, hours[7])
        assertEquals(100, hours[18])
        assertEquals(170, hours.sum())
    }

    @Test
    fun daysRangeIncludesEmptyDays() = runTest {
        repo.record(result(MinuteAllocation(at(day, 12), 500, 60_000)))
        val totals = repo.observeDays(day.minusDays(2), day.plusDays(1)).first()
        assertEquals(4, totals.size)
        assertEquals(listOf(0, 0, 500, 0), totals.map { it.stats.steps })
        assertEquals(day.minusDays(2), totals.first().date)
    }

    @Test
    fun profileChangeRecomputesDistance() = runTest {
        repo.record(result(MinuteAllocation(at(day, 12), 1000, 600_000)))
        val before = repo.observeDay(day).first().distanceMeters
        profiles.save(Profile(heightCm = 200f, weightKg = 70f, sex = Sex.MALE))
        val after = repo.observeDay(day).first().distanceMeters
        assertEquals(before * 200 / 180, after, 0.5)
    }

    @Test
    fun aNewStrideChangesTodayButNotFinishedDays() = runTest {
        profiles.markOnboarded()
        val yesterday = day.minusDays(1)
        repo.record(result(MinuteAllocation(at(yesterday, 12), 1000, 600_000), MinuteAllocation(at(day, 12), 1000, 600_000)))
        putHc(day.minusDays(10), 9, 2000)
        suspend fun totals() = repo.observeDays(day.minusDays(10), day).first().map { it.stats }
        val before = totals()
        profiles.setCalibration(Calibration(0.9f, 0f))
        profiles.save(profiles.current().copy(weightKg = 90f))
        val after = totals()
        assertEquals("finished days stay the same", before.dropLast(1), after.dropLast(1))
        assertEquals(before.last().distanceMeters * 0.9, after.last().distanceMeters, 0.5)
        assertTrue(after.last().activeKcal > before.last().activeKcal)
    }

    private suspend fun putHc(date: LocalDate, hour: Int, steps: Int) {
        db.healthDao().insertAll(listOf(HcHourEntity(at(date, hour), steps)))
    }

    @Test
    fun healthOnlyDaysAppearWithDerivedStats() = runTest {
        putHc(day, 8, 1500)
        putHc(day, 18, 2500)
        val stats = repo.observeDay(day).first()
        assertEquals(4000, stats.steps)
        assertEquals(3048.0, stats.distanceMeters, 2.0)
        assertEquals(3, stats.splits.count { it.complete })
    }

    @Test
    fun healthHourAndOwnHourAreNotDoubleCounted() = runTest {
        repo.record(result(MinuteAllocation(at(day, 9, 5), 300, 120_000)))
        putHc(day, 9, 280)
        putHc(day, 10, 100)
        assertEquals(400, repo.observeDay(day).first().steps)
        putHc(day, 9, 450)
        assertEquals(550, repo.observeDay(day).first().steps)
    }

    @Test
    fun importedHistoryReducesInstallOffset() = runTest {
        repo.addOffset(day, 1200)
        putHc(day, 7, 900)
        assertEquals(1200, repo.observeDay(day).first().steps)
    }

    @Test
    fun hourlyChartUsesLargerSource() = runTest {
        repo.record(result(MinuteAllocation(at(day, 9, 5), 300, 120_000)))
        putHc(day, 9, 500)
        putHc(day, 20, 60)
        val hours = repo.observeHourly(day).first()
        assertEquals(500, hours[9])
        assertEquals(60, hours[20])
    }

    @Test
    fun healthDataOutsideRangeIsIgnored() = runTest {
        putHc(day.minusDays(1), 12, 700)
        assertEquals(0, repo.observeDay(day).first().steps)
        assertEquals(700, repo.observeDay(day.minusDays(1)).first().steps)
    }

    private suspend fun putMiui(date: LocalDate, hour: Int, steps: Int) {
        db.miuiDao().insertAll(listOf(MiuiHourEntity(at(date, hour), steps)))
    }

    @Test
    fun xiaomiHistoryShowsLikeOwnData() = runTest {
        putMiui(day.minusDays(20), 8, 1200)
        putMiui(day.minusDays(20), 17, 3000)
        val stats = repo.observeDay(day.minusDays(20)).first()
        assertEquals(4200, stats.steps)
        assertTrue(stats.distanceMeters > 3000.0)
    }

    @Test
    fun largerOfHealthConnectAndXiaomiWinsPerHour() = runTest {
        putHc(day, 9, 300)
        putMiui(day, 9, 450)
        putHc(day, 10, 800)
        putMiui(day, 10, 700)
        assertEquals(1250, repo.observeDay(day).first().steps)
        assertEquals(450, repo.observeHourly(day).first()[9])
    }

    @Test
    fun xiaomiAndOwnCountsAreNotDoubleCounted() = runTest {
        repo.record(result(MinuteAllocation(at(day, 9, 5), 300, 120_000)))
        putMiui(day, 9, 320)
        assertEquals(320, repo.observeDay(day).first().steps)
    }

    @Test
    fun xiaomiHistoryReducesInstallOffset() = runTest {
        repo.addOffset(day, 1500)
        putMiui(day, 7, 1000)
        assertEquals(1500, repo.observeDay(day).first().steps)
    }

    @Test
    fun aClockChangeMovesTheDayWithoutWaitingForTheTimer() = runTest {
        val zone = java.time.ZoneId.of("UTC")
        var clock = LocalDate.of(2026, 3, 10).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        val repo = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), memoryProfileRepository(), { zone }, { clock }, changes)
        val seen = mutableListOf<LocalDate>()
        val job = launch(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)) { repo.observeTodayDate().collect { seen += it } }
        clock += 86_400_000
        changes.emit(Unit)
        changes.emit(Unit)
        assertEquals(listOf(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 11)), seen)
        job.cancel()
    }
}
