package com.step.tracking

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.domain.CounterReading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class TrackingControllerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val zone = ZoneId.of("UTC")
    private val day = LocalDate.of(2026, 3, 10)
    private val noon = day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private lateinit var db: StepDatabase
    private lateinit var steps: StepRepository
    private lateinit var source: FakeStepSensorSource
    private lateinit var controller: TrackingController

    private fun reading(counter: Long, time: Long, boot: Int = 1, sinceBoot: Long = 3 * 3_600_000L) =
        CounterReading(counter, boot, time, sinceBoot)

    @Before
    fun setUp() {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        steps = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), tempProfileRepository(folder.root), { zone }, { noon })
        source = FakeStepSensorSource()
        controller = TrackingController(source, steps) { zone }
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun firstReadingBootedTodayBecomesOffset() = runTest {
        source.current = reading(4_000, noon, sinceBoot = 3 * 3_600_000L)
        controller.sync()
        assertEquals(4_000, steps.observeDay(day).first().steps)
        assertEquals(4_000L, steps.lastReading()?.counter)
    }

    @Test
    fun firstReadingBootedBeforeTodayHasNoOffset() = runTest {
        source.current = reading(40_000, noon, sinceBoot = 20 * 3_600_000L)
        controller.sync()
        assertEquals(0, steps.observeDay(day).first().steps)
        assertEquals(40_000L, steps.lastReading()?.counter)
    }

    @Test
    fun laterReadingsAddStepsToTheirMinute() = runTest {
        source.current = reading(1_000, noon)
        controller.sync()
        source.current = reading(1_040, noon + 30_000)
        controller.sync()
        val hourly = steps.observeHourly(day).first()
        assertEquals(40, hourly[12])
        assertEquals(1_040, steps.observeDay(day).first().steps)
    }

    @Test
    fun runCollectsStreamedReadings() = runTest {
        source.current = null
        val job = launch { controller.run() }
        advanceUntilIdle()
        yield()
        source.events.emit(reading(100, noon))
        source.events.emit(reading(110, noon + 6_000))
        source.events.emit(reading(125, noon + 12_000))
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { while (steps.lastReading()?.counter != 125L) delay(10) }
        }
        job.cancel()
        assertEquals(25, steps.observeHourly(day).first()[12])
    }

    @Test
    fun rebootKeepsCountingFromZero() = runTest {
        source.current = reading(5_000, noon, boot = 1)
        controller.sync()
        source.current = reading(60, noon + 5 * 60_000L, boot = 2, sinceBoot = 4 * 60_000L)
        controller.sync()
        assertEquals(5_060, steps.observeDay(day).first().steps)
    }

    @Test
    fun missingSensorDoesNothing() = runTest {
        val none = TrackingController(FakeStepSensorSource(available = false), steps) { zone }
        none.sync()
        assertFalse(none.available)
        assertNull(steps.lastReading())
    }

    @Test
    fun duplicateReadingChangesNothing() = runTest {
        source.current = reading(1_000, noon)
        controller.sync()
        controller.sync()
        assertEquals(1_000, steps.observeDay(day).first().steps)
    }
}
