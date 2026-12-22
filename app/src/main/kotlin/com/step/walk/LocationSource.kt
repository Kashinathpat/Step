package com.step.walk

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.step.domain.GpsFix
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

interface LocationSource {
    val gpsEnabled: Flow<Boolean>

    fun fixes(): Flow<GpsFix>
}

class AndroidLocationSource(private val context: Context) : LocationSource {
    override val gpsEnabled: Flow<Boolean> = AndroidLocationAccess.gpsEnabledChanges(context)

    @SuppressLint("MissingPermission")
    override fun fixes(): Flow<GpsFix> = callbackFlow {
        val manager = context.getSystemService(LocationManager::class.java)
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                val accuracy = if (location.hasAccuracy()) location.accuracy else UNKNOWN_ACCURACY
                trySend(GpsFix(location.time, location.latitude, location.longitude, accuracy))
            }

            @Deprecated("Required on older API levels")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit
        }
        try {
            manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, listener, Looper.getMainLooper())
        } catch (e: SecurityException) {
            close(e)
        } catch (e: IllegalArgumentException) {
            close(e)
        }
        awaitClose { manager.removeUpdates(listener) }
    }

    private companion object {
        const val UNKNOWN_ACCURACY = 100f
    }
}
