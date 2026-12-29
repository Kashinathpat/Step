package com.step.walk

import android.content.Context
import android.content.IntentSender
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

fun interface LocationPrompt {
    // Opens a pop-up that turns location on, or null when the phone cannot show one.
    suspend fun sender(): IntentSender?
}

class GoogleLocationPrompt(private val context: Context) : LocationPrompt {
    override suspend fun sender(): IntentSender? = withTimeoutOrNull(TIMEOUT_MILLIS) {
        suspendCancellableCoroutine { waiting ->
            LocationServices.getSettingsClient(context).checkLocationSettings(settings()).addOnCompleteListener {
                waiting.resume((it.exception as? ResolvableApiException)?.resolution?.intentSender)
            }
        }
    }

    // Always-show leaves out Google's "Never" choice, which would stop the pop-up from ever coming back.
    private fun settings() = LocationSettingsRequest.Builder()
        .addLocationRequest(LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, INTERVAL_MILLIS).build())
        .setAlwaysShow(true)
        .build()

    private companion object {
        const val TIMEOUT_MILLIS = 2_000L
        const val INTERVAL_MILLIS = 1_000L
    }
}
