package com.step.walk

enum class LocationReadiness {
    READY, NEEDS_PERMISSION, NEEDS_PRECISE, PERMISSION_BLOCKED, SERVICES_OFF, NO_GPS;

    companion object {
        fun of(fineGranted: Boolean, coarseGranted: Boolean, blocked: Boolean, gpsEnabled: Boolean, hasGps: Boolean): LocationReadiness = when {
            !hasGps -> NO_GPS
            !fineGranted && coarseGranted -> NEEDS_PRECISE
            !fineGranted && blocked -> PERMISSION_BLOCKED
            !fineGranted -> NEEDS_PERMISSION
            !gpsEnabled -> SERVICES_OFF
            else -> READY
        }
    }
}
