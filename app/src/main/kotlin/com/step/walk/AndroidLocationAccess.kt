package com.step.walk

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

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

    fun gpsEnabledChanges(context: Context): Flow<Boolean> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                trySend(gpsEnabled(context))
            }
        }
        val filter = IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION).apply { addAction(LocationManager.MODE_CHANGED_ACTION) }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        trySend(gpsEnabled(context))
        awaitClose { context.unregisterReceiver(receiver) }
    }.distinctUntilChanged()

    private fun granted(context: Context, permission: String) =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    private fun manager(context: Context) = context.getSystemService(LocationManager::class.java)

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
