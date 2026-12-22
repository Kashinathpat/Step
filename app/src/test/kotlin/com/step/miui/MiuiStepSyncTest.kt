package com.step.miui

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.step.data.MiuiHourEntity
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.memoryProfileRepository
import com.step.domain.SyncAge
import com.step.domain.StepInterval
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class MiuiStepSyncTest {
    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 3, 11)
    private var now = today.atTime(12, 30).atZone(zone).toInstant().toEpochMilli()
    private lateinit var db: StepDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var source: FakeMiuiStepSource
    private lateinit var sync: MiuiStepSync

    private fun at(date: LocalDate, hour: Int, minute: Int = 0) = date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun interval(date: LocalDate, hour: Int, steps: Int) = StepInterval(at(date, hour, 5), at(date, hour, 25), steps)

    @Before
    fun setUp() {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        profiles = memoryProfileRepository()
        source = FakeMiuiStepSource()
        sync = MiuiStepSync(source, db.miuiDao(), profiles, { zone }, { now })
    }

    @After
    fun tearDown() = db.close()

    private suspend fun stored() = db.miuiDao().observeHours(0, Long.MAX_VALUE).first().associate { it.hourStart to it.steps }

    @Test
    fun notReadyDoesNothing() = runTest {
        source.availability = MiuiAvailability.NEEDS_PERMISSION
        assertNull(sync.sync())
        source.availability = MiuiAvailability.UNAVAILABLE
        assertNull(sync.sync())
        assertTrue(source.reads.isEmpty())
        assertNull(profiles.lastMiuiSync.first())
    }

    @Test
    fun firstSyncImportsTheWholeHistory() = runTest {
        source.intervals += interval(today.minusDays(1100), 8, 700)
        source.intervals += interval(today.minusDays(60), 8, 900)
        source.intervals += interval(today, 9, 400)
        assertEquals(3, sync.sync())
        assertEquals(LocalDate.of(2010, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli(), source.reads.first())
        assertEquals("one read a year, 2010 to 2026", 17, source.reads.size)
        assertEquals(mapOf(at(today.minusDays(1100), 8) to 700, at(today.minusDays(60), 8) to 900, at(today, 9) to 400), stored())
        assertEquals(now, profiles.lastMiuiSync.first())
    }

    @Test
    fun laterSyncOnlyRereadsRecentDays() = runTest {
        source.intervals += interval(today.minusDays(1), 18, 500)
        sync.sync()
        source.reads.clear()
        sync.sync()
        assertEquals(today.minusDays(4).atStartOfDay(zone).toInstant().toEpochMilli(), source.reads.single())
    }

    @Test
    fun fullSyncRereadsEverything() = runTest {
        source.intervals += interval(today.minusDays(1), 18, 500)
        sync.sync()
        source.reads.clear()
        sync.sync(full = true)
        assertEquals(LocalDate.of(2010, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli(), source.reads.first())
    }

    @Test
    fun revisedRowsReplaceStoredHoursAndOldOnesStay() = runTest {
        source.intervals += interval(today.minusDays(30), 7, 111)
        source.intervals += interval(today, 8, 100)
        source.intervals += interval(today, 9, 200)
        sync.sync()
        source.intervals.clear()
        source.intervals += interval(today, 8, 150)
        sync.sync()
        assertEquals(mapOf(at(today.minusDays(30), 7) to 111, at(today, 8) to 150), stored())
    }

    @Test
    fun intervalCrossingTheStartBoundaryOnlyKeepsHoursInRange() = runTest {
        source.intervals += StepInterval(at(today.minusDays(1), 23, 30), at(today, 0, 30), 100)
        sync.sync()
        source.reads.clear()
        source.intervals += interval(today, 9, 40)
        sync.sync()
        assertEquals(40, stored()[at(today, 9)])
    }

    @Test
    fun readFailureKeepsStoredDataAndLastSync() = runTest {
        source.intervals += interval(today, 9, 400)
        sync.sync()
        val before = profiles.lastMiuiSync.first()
        source.failReads = true
        assertTrue(runCatching { sync.sync() }.isFailure)
        assertEquals(mapOf(at(today, 9) to 400), stored())
        assertEquals(before, profiles.lastMiuiSync.first())
    }

    @Test
    fun availabilityPassesThrough() {
        source.availability = MiuiAvailability.NEEDS_PERMISSION
        assertEquals(MiuiAvailability.NEEDS_PERMISSION, sync.availability())
    }

    @Test
    fun hoursStreamUpdatesAfterSync() = runTest {
        db.miuiDao().observeHours(0, Long.MAX_VALUE).test {
            assertEquals(0, awaitItem().size)
            source.intervals += interval(today, 9, 400)
            sync.sync()
            assertEquals(1, awaitItem().size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun hoursStoredWithAClockSetAheadDoNotBlockLaterImports() = runTest {
        db.miuiDao().replaceFrom(0, listOf(MiuiHourEntity(at(today.plusDays(40), 9), 700)))
        source.intervals += interval(today, 9, 500)
        assertEquals(1, sync.sync())
    }

    @Test
    fun comingBackSoonDoesNotSyncAgain() = runTest {
        sync.syncIfStale()
        assertTrue(source.reads.isNotEmpty())
        source.reads.clear()
        now += SyncAge.FRESH_MILLIS - 1
        sync.syncIfStale()
        assertTrue(source.reads.isEmpty())
        now += 1
        sync.syncIfStale()
        assertTrue(source.reads.isNotEmpty())
    }

    @Test
    fun aClockSetBackDoesNotBlockSyncing() = runTest {
        sync.syncIfStale()
        source.reads.clear()
        now -= 3_600_000
        sync.syncIfStale()
        assertTrue(source.reads.isNotEmpty())
    }

    @Test
    fun anEmptyAnswerNeverErasesWhatWasImported() = runTest {
        source.intervals += interval(today.minusDays(400), 7, 111)
        source.intervals += interval(today, 8, 100)
        sync.sync()
        val before = stored()
        source.intervals.clear()
        assertEquals(0, sync.sync(full = true))
        assertEquals(before, stored())
    }

    @Test
    fun daysXiaomiHasDroppedAreKeptByAFullImport() = runTest {
        source.intervals += interval(today.minusDays(400), 7, 111)
        source.intervals += interval(today, 8, 100)
        sync.sync()
        source.intervals.clear()
        source.intervals += interval(today, 8, 150)
        sync.sync(full = true)
        assertEquals(mapOf(at(today.minusDays(400), 7) to 111, at(today, 8) to 150), stored())
    }

    @Test
    fun anHourSharedByTwoReadsKeepsAllItsSteps() = runTest {
        val newYear = LocalDate.of(2026, 1, 1)
        source.intervals += StepInterval(at(newYear.minusDays(1), 23, 0), at(newYear, 0, 0), 60)
        source.intervals += StepInterval(at(newYear.minusDays(1), 23, 30), at(newYear, 0, 30), 100)
        sync.sync()
        assertEquals(mapOf(at(newYear.minusDays(1), 23) to 110, at(newYear, 0) to 50), stored())
    }
}
