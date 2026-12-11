package com.step.tracking

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.domain.CounterReading
import com.step.domain.DeltaResult
import com.step.domain.MinuteAllocation
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class ObserveTodayTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val zone = ZoneId.of("UTC")
    private val day = LocalDate.of(2026, 3, 10)
    private var now = day.atTime(23, 59).atZone(zone).toInstant().toEpochMilli()
    private lateinit var db: StepDatabase
    private lateinit var steps: StepRepository

    @Before
    fun setUp() {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        steps = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), tempProfileRepository(folder.root), { zone }, { now })
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun todayFollowsTheClock() {
        assertEquals(day, steps.today())
        now += 2 * 60_000
        assertEquals(day.plusDays(1), steps.today())
    }

    @Test
    fun emitsLiveUpdates() = runTest {
        steps.observeToday().test {
            assertEquals(0, awaitItem().steps)
            steps.record(DeltaResult(CounterReading(1, 1, now, 0), listOf(MinuteAllocation(now - now % 60_000, 12, 6_000))))
            assertEquals(12, awaitItem().steps)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
