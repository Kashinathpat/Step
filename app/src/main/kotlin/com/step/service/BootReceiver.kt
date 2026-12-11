package com.step.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.step.tracking.TrackingStarter

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        TrackingStarter.start(context)
    }
}
