package com.step.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.CounterReading
import com.step.domain.DeltaResult
import com.step.domain.MinuteAllocation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StepDaoTest {
    private lateinit var db: StepDatabase
    private lateinit var dao: StepDao

    @Before
    fun setUp() {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        dao = db.stepDao()
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun addToMinuteAccumulates() = runTest {
        dao.addToMinute(60_000, 10, 5_000)
        dao.addToMinute(60_000, 5, 2_000)
        dao.addToMinute(120_000, 7, 1_000)
        val rows = dao.observeMinutes(0, 1_000_000).first()
        assertEquals(listOf(MinuteBucketEntity(60_000, 15, 7_000), MinuteBucketEntity(120_000, 7, 1_000)), rows)
    }

    @Test
    fun rangeIsHalfOpen() = runTest {
        dao.addToMinute(60_000, 1, 0)
        dao.addToMinute(120_000, 1, 0)
        assertEquals(listOf(60_000L), dao.observeMinutes(60_000, 120_000).first().map { it.minuteStart })
    }

    @Test
    fun applyWritesBucketsAndBaselineTogether() = runTest {
        val baseline = CounterReading(500, 3, 1_000, 99)
        dao.apply(DeltaResult(baseline, listOf(MinuteAllocation(0, 4, 3_000), MinuteAllocation(60_000, 6, 5_000))))
        assertEquals(2, dao.observeMinutes(0, 120_001).first().size)
        assertEquals(CounterStateEntity(0, 500, 3, 1_000, 99), dao.counterState())
    }

    @Test
    fun counterStateIsNullInitiallyAndReplaced() = runTest {
        assertNull(dao.counterState())
        dao.putCounterState(CounterStateEntity(counter = 1, bootCount = 1, timeMillis = 1, sinceBootMillis = 1))
        dao.putCounterState(CounterStateEntity(counter = 2, bootCount = 1, timeMillis = 2, sinceBootMillis = 2))
        assertEquals(2L, dao.counterState()?.counter)
    }

    @Test
    fun offsetsAreReplacedPerDay() = runTest {
        dao.putOffset(DailyOffsetEntity(100, 50))
        dao.putOffset(DailyOffsetEntity(100, 80))
        dao.putOffset(DailyOffsetEntity(101, 10))
        assertEquals(listOf(80, 10), dao.observeOffsets(100, 101).first().sortedBy { it.epochDay }.map { it.steps })
        assertEquals(1, dao.observeOffsets(101, 101).first().size)
    }
}
