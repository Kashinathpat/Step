package com.step.healthconnect

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.HcHourEntity
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.memoryProfileRepository
import com.step.domain.SyncAge
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class HealthConnectSyncTest {
    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 3, 11)
    private var now = today.atTime(12, 30).atZone(zone).toInstant().toEpochMilli()
    private lateinit var db: StepDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var source: FakeHealthDataSource
    private lateinit var sync: HealthConnectSync

    private fun hour(date: LocalDate, h: Int) = date.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        profiles = memoryProfileRepository()
        source = FakeHealthDataSource()
        sync = HealthConnectSync(source, db.healthDao(), profiles, { zone }, { now })
    }

    @After
    fun tearDown() = db.close()

    private suspend fun storedHours() = db.healthDao().observeHours(0, Long.MAX_VALUE).first().associate { it.hourStart to it.steps }

    @Test
    fun statusReflectsAvailabilityAndPermissions() = runTest {
        source.availability = HealthAvailability.UNAVAILABLE
        assertEquals(HealthStatus.Unavailable, sync.status())
        source.availability = HealthAvailability.UPDATE_REQUIRED
        assertEquals(HealthStatus.UpdateRequired, sync.status())
        source.availability = HealthAvailability.AVAILABLE
        source.granted = setOf(HealthPermissions.READ_HISTORY)
        assertEquals(HealthStatus.NotConnected, sync.status())
        source.granted = setOf(HealthPermissions.READ_STEPS)
        assertEquals(HealthStatus.Connected(hasHistory = false, BackgroundRead.NOT_ALLOWED), sync.status())
        source.granted = HealthPermissions.ALL
        assertEquals(HealthStatus.Connected(hasHistory = true, BackgroundRead.ALLOWED), sync.status())
    }

    @Test
    fun syncDoesNothingWhenNotConnected() = runTest {
        source.granted = emptySet()
        assertNull(sync.sync())
        assertTrue(source.reads.isEmpty())
        assertNull(profiles.lastHealthSync.first())
    }

    @Test
    fun firstSyncImportsTenYearsInChunksUpToTheNextHour() = runTest {
        source.stepsByHour[hour(today.minusDays(1100), 8)] = 900
        source.stepsByHour[hour(today, 9)] = 400
        source.stepsByHour[hour(today, 10)] = 0
        val report = sync.sync()!!
        assertEquals(2, report.importedHours)
        assertEquals(today.minusDays(3650).atStartOfDay(zone).toInstant(), source.reads.first().first)
        assertEquals(hour(today, 13), source.reads.last().second.toEpochMilli())
        assertTrue(source.reads.all { java.time.Duration.between(it.first, it.second).toDays() <= 30 })
        assertEquals(mapOf(hour(today.minusDays(1100), 8) to 900, hour(today, 9) to 400), storedHours())
        assertEquals(now, profiles.lastHealthSync.first())
    }

    @Test
    fun withoutHistoryPermissionOnlyThirtyDaysAreRead() = runTest {
        source.granted = setOf(HealthPermissions.READ_STEPS)
        sync.sync()
        assertEquals(today.minusDays(30).atStartOfDay(zone).toInstant(), source.reads.first().first)
    }

    @Test
    fun laterSyncOnlyRereadsTheRecentDays() = runTest {
        source.stepsByHour[hour(today.minusDays(1), 18)] = 500
        sync.sync()
        source.reads.clear()
        sync.sync()
        assertEquals(today.minusDays(1).minusDays(3).atStartOfDay(zone).toInstant(), source.reads.first().first)
        assertEquals(1, source.reads.size)
    }

    @Test
    fun fullSyncRereadsEverything() = runTest {
        source.stepsByHour[hour(today.minusDays(1), 18)] = 500
        sync.sync()
        source.reads.clear()
        sync.sync(full = true)
        assertEquals(today.minusDays(3650).atStartOfDay(zone).toInstant(), source.reads.first().first)
    }

    @Test
    fun revisedOrRemovedHoursReplaceStoredOnes() = runTest {
        source.stepsByHour[hour(today, 8)] = 100
        source.stepsByHour[hour(today, 9)] = 200
        sync.sync()
        source.stepsByHour[hour(today, 8)] = 150
        source.stepsByHour.remove(hour(today, 9))
        sync.sync()
        assertEquals(mapOf(hour(today, 8) to 150), storedHours())
    }

    @Test
    fun readFailureLeavesLastSyncUntouched() = runTest {
        source.failReads = true
        val result = runCatching { sync.sync() }
        assertTrue(result.isFailure)
        assertNull(profiles.lastHealthSync.first())
        assertNotNull(sync.status())
    }

    @Test
    fun twoSyncsAtOnceTakeTurns() = runTest {
        source.stepsByHour[hour(today, 9)] = 500
        val both = List(2) { async { sync.sync(full = true) } }.awaitAll()
        assertEquals(listOf(SyncReport(1), SyncReport(1)), both)
        assertFalse(source.overlapped)
        assertEquals(mapOf(hour(today, 9) to 500), storedHours())
    }

    @Test
    fun hoursStoredWithAClockSetAheadDoNotBlockLaterImports() = runTest {
        db.healthDao().replaceRange(0, Long.MAX_VALUE, listOf(HcHourEntity(hour(today.plusDays(40), 9), 700)))
        source.stepsByHour[hour(today, 9)] = 500
        assertEquals(SyncReport(1), sync.sync())
    }

    @Test
    fun aBackgroundSyncNeedsBackgroundAccess() = runTest {
        source.granted = setOf(HealthPermissions.READ_STEPS)
        assertNull(sync.sync(inBackground = true))
        assertTrue(source.reads.isEmpty())
        assertNotNull(sync.sync())
        source.reads.clear()
        source.granted = HealthPermissions.ALL
        assertNotNull(sync.sync(inBackground = true))
        assertTrue(source.reads.isNotEmpty())
    }

    @Test
    fun backgroundAccessIsOnlyMissingWhereThePhoneSupportsIt() = runTest {
        fun status(value: HealthStatus) = (value as HealthStatus.Connected).background
        source.granted = setOf(HealthPermissions.READ_STEPS)
        assertEquals(BackgroundRead.NOT_ALLOWED, status(sync.status()))
        source.backgroundSupported = false
        assertEquals(BackgroundRead.UNSUPPORTED, status(sync.status()))
        source.granted = HealthPermissions.ALL
        assertEquals(BackgroundRead.ALLOWED, status(sync.status()))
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
}
