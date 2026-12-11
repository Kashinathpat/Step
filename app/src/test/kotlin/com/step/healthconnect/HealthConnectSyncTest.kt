package com.step.healthconnect

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@RunWith(AndroidJUnit4::class)
class HealthConnectSyncTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 3, 11)
    private val now = today.atTime(12, 30).atZone(zone).toInstant().toEpochMilli()
    private lateinit var db: StepDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var source: FakeHealthDataSource
    private lateinit var sync: HealthConnectSync

    private fun hour(date: LocalDate, h: Int) = date.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    @Before
    fun setUp() {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        profiles = tempProfileRepository(folder.root)
        source = FakeHealthDataSource()
        sync = HealthConnectSync(source, db.healthDao(), db.stepDao(), profiles, { zone }, { now })
    }

    @After
    fun tearDown() = db.close()

    private suspend fun storedHours() = db.healthDao().hours(0, Long.MAX_VALUE).associate { it.hourStart to it.steps }

    @Test
    fun statusReflectsAvailabilityAndPermissions() = runTest {
        source.availability = HealthAvailability.UNAVAILABLE
        assertEquals(HealthStatus.Unavailable, sync.status())
        source.availability = HealthAvailability.UPDATE_REQUIRED
        assertEquals(HealthStatus.UpdateRequired, sync.status())
        source.availability = HealthAvailability.AVAILABLE
        source.granted = setOf(HealthPermissions.WRITE_STEPS)
        assertEquals(HealthStatus.NotConnected, sync.status())
        source.granted = setOf(HealthPermissions.READ_STEPS)
        assertEquals(HealthStatus.Connected(canWrite = false, hasHistory = false), sync.status())
        source.granted = HealthPermissions.ALL
        assertEquals(HealthStatus.Connected(canWrite = true, hasHistory = true), sync.status())
    }

    @Test
    fun syncDoesNothingWhenNotConnected() = runTest {
        source.granted = emptySet()
        assertNull(sync.sync())
        assertTrue(source.reads.isEmpty())
        assertNull(profiles.lastHealthSync.first())
    }

    @Test
    fun firstSyncImportsAYearInChunksUpToTheNextHour() = runTest {
        source.stepsByHour[hour(today.minusDays(200), 8)] = 900
        source.stepsByHour[hour(today, 9)] = 400
        source.stepsByHour[hour(today, 10)] = 0
        val report = sync.sync()!!
        assertEquals(2, report.importedHours)
        assertEquals(today.minusDays(365).atStartOfDay(zone).toInstant(), source.reads.first().first)
        assertEquals(hour(today, 13), source.reads.last().second.toEpochMilli())
        assertTrue(source.reads.all { java.time.Duration.between(it.first, it.second).toDays() <= 30 })
        assertEquals(mapOf(hour(today.minusDays(200), 8) to 900, hour(today, 9) to 400), storedHours())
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
        assertEquals(today.minusDays(365).atStartOfDay(zone).toInstant(), source.reads.first().first)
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
    fun finishedOwnHoursAreWrittenButNotTheCurrentOne() = runTest {
        val dao = db.stepDao()
        dao.addToMinute(hour(today, 9) + 5 * 60_000, 120, 60_000)
        dao.addToMinute(hour(today, 9) + 40 * 60_000, 80, 60_000)
        dao.addToMinute(hour(today, 11) + 10 * 60_000, 50, 60_000)
        dao.addToMinute(hour(today, 12) + 10 * 60_000, 999, 60_000)
        val report = sync.sync()!!
        assertEquals(2, report.writtenHours)
        assertEquals(listOf(HourSteps(hour(today, 9), 200), HourSteps(hour(today, 11), 50)), source.written)
        assertEquals(listOf(0, 0), source.offsets)
    }

    @Test
    fun writesUseLocalHourAndZoneOffset() = runTest {
        val ist = ZoneId.of("Asia/Kolkata")
        val istNow = today.atTime(18, 0).atZone(ist).toInstant().toEpochMilli()
        val istSync = HealthConnectSync(source, db.healthDao(), db.stepDao(), profiles, { ist }, { istNow })
        val tenIst = today.atTime(10, 0).atZone(ist).toInstant().toEpochMilli()
        db.stepDao().addToMinute(tenIst + 15 * 60_000, 60, 30_000)
        istSync.sync()
        assertEquals(listOf(HourSteps(tenIst, 60)), source.written)
        assertEquals(listOf(19_800), source.offsets)
    }

    @Test
    fun nothingIsWrittenWithoutWritePermission() = runTest {
        source.granted = setOf(HealthPermissions.READ_STEPS)
        db.stepDao().addToMinute(hour(today, 9), 100, 30_000)
        assertEquals(0, sync.sync()!!.writtenHours)
        assertTrue(source.written.isEmpty())
    }

    @Test
    fun readFailureLeavesLastSyncUntouched() = runTest {
        source.failReads = true
        val result = runCatching { sync.sync() }
        assertTrue(result.isFailure)
        assertNull(profiles.lastHealthSync.first())
        assertNotNull(sync.status())
    }
}
