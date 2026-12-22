package com.step.walk

import org.junit.Assert.assertEquals
import org.junit.Test

class LocationReadinessTest {
    private fun of(fine: Boolean = true, coarse: Boolean = true, blocked: Boolean = false, gps: Boolean = true, hasGps: Boolean = true) =
        LocationReadiness.of(fine, coarse, blocked, gps, hasGps)

    @Test
    fun everythingOnIsReady() {
        assertEquals(LocationReadiness.READY, of())
    }

    @Test
    fun noPermissionAtAllNeedsAPermission() {
        assertEquals(LocationReadiness.NEEDS_PERMISSION, of(fine = false, coarse = false))
    }

    @Test
    fun onlyApproximateNeedsPrecise() {
        assertEquals(LocationReadiness.NEEDS_PRECISE, of(fine = false, coarse = true))
    }

    @Test
    fun approximateOnlyStaysPreciseNeededEvenWhenBlocked() {
        assertEquals(LocationReadiness.NEEDS_PRECISE, of(fine = false, coarse = true, blocked = true))
    }

    @Test
    fun deniedForGoodIsBlocked() {
        assertEquals(LocationReadiness.PERMISSION_BLOCKED, of(fine = false, coarse = false, blocked = true))
    }

    @Test
    fun locationSwitchedOffIsServicesOff() {
        assertEquals(LocationReadiness.SERVICES_OFF, of(gps = false))
    }

    @Test
    fun aMissingPermissionComesBeforeLocationBeingOff() {
        assertEquals(LocationReadiness.NEEDS_PERMISSION, of(fine = false, coarse = false, gps = false))
    }

    @Test
    fun grantedPermissionIgnoresAStaleBlockedFlag() {
        assertEquals(LocationReadiness.READY, of(blocked = true))
    }

    @Test
    fun aPhoneWithoutGpsOverridesEverything() {
        assertEquals(LocationReadiness.NO_GPS, of(hasGps = false))
        assertEquals(LocationReadiness.NO_GPS, of(fine = false, coarse = false, hasGps = false))
    }
}
