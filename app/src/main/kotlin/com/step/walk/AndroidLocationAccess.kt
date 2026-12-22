package com.step.walk

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.step.data.broadcastTicks
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

object AndroidLocationAccess {
    val permissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun fineGranted(context: Context) = granted(context, Manifest.permission.ACCESS_FINE_LOCATION)

    fun coarseGranted(context: Context) = granted(context, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun hasGps(context: Context) = manager(context).allProviders.contains(LocationManager.GPS_PROVIDER)

    fun gpsEnabled(context: Context) = manager(context).isProviderEnabled(LocationManager.GPS_PROVIDER)

    fun readiness(context: Context, blocked: Boolean, gpsEnabled: Boolean = gpsEnabled(context)): LocationReadiness =
        LocationReadiness.of(fineGranted(context), coarseGranted(context), blocked, gpsEnabled, hasGps(context))

    fun permissionBlocked(context: Context): Boolean {
        val activity = context.findActivity() ?: return false
        return !fineGranted(context) && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun gpsEnabledChanges(context: Context): Flow<Boolean> =
        context.broadcastTicks(LocationManager.PROVIDERS_CHANGED_ACTION, LocationManager.MODE_CHANGED_ACTION)
            .map { gpsEnabled(context) }
            .distinctUntilChanged()

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun manager(context: Context) = context.getSystemService(LocationManager::class.java)

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
