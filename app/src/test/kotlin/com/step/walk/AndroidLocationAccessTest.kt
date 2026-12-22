package com.step.walk

import android.Manifest
import android.app.Application
import android.location.LocationManager
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class AndroidLocationAccessTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = shadowOf(app.getSystemService(LocationManager::class.java))
    private val scope = CoroutineScope(Dispatchers.Default)

    @Before
    fun setUp() {
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
    }

    @After
    fun tearDown() = runBlocking { scope.coroutineContext.job.cancelAndJoin() }

    private fun waitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        assertTrue(condition())
    }

    @Test
    fun gpsEnabledFollowsTheProvider() {
        assertTrue(AndroidLocationAccess.gpsEnabled(app))
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        assertFalse(AndroidLocationAccess.gpsEnabled(app))
    }

    @Test
    fun aGpsProviderMeansThePhoneHasGps() {
        assertTrue(AndroidLocationAccess.hasGps(app))
    }

    @Test
    fun permissionsAreReadFromTheSystem() {
        assertFalse(AndroidLocationAccess.fineGranted(app))
        assertFalse(AndroidLocationAccess.coarseGranted(app))
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)
        assertTrue(AndroidLocationAccess.coarseGranted(app))
        assertFalse(AndroidLocationAccess.fineGranted(app))
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        assertTrue(AndroidLocationAccess.fineGranted(app))
    }

    @Test
    fun readinessCombinesPermissionAndProvider() {
        assertEquals(LocationReadiness.NEEDS_PERMISSION, AndroidLocationAccess.readiness(app, blocked = false))
        shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        assertEquals(LocationReadiness.READY, AndroidLocationAccess.readiness(app, blocked = false))
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        assertEquals(LocationReadiness.SERVICES_OFF, AndroidLocationAccess.readiness(app, blocked = false))
    }

    @Test
    fun blockedIsOnlyReportedWithAnActivityToAskFrom() {
        assertFalse(AndroidLocationAccess.permissionBlocked(app))
    }

    @Test
    fun theChangesFlowReportsTheCurrentStateThenEveryToggle() {
        val seen = CopyOnWriteArrayList<Boolean>()
        scope.launch { AndroidLocationAccess.gpsEnabledChanges(app).collect { seen += it } }
        waitUntil { seen.toList() == listOf(true) }
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, false)
        waitUntil { seen.toList() == listOf(true, false) }
        manager.setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        waitUntil { seen.toList() == listOf(true, false, true) }
    }
}
