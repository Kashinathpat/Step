package com.step.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.CounterReading
import com.step.domain.DeltaResult
import com.step.domain.MinuteAllocation
import com.step.domain.Profile
import com.step.domain.Sex
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class StepRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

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
        profiles = tempProfileRepository(folder.root)
        profiles.save(Profile(heightCm = 180f, weightKg = 70f, sex = Sex.MALE))
        repo = StepRepository(db.stepDao(), profiles, zone = { zone })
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
}
