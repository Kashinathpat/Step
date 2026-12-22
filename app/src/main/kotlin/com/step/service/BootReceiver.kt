package com.step.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.step.tracking.TrackingStarter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                TrackingStarter.startIfEnabled(context)
            } finally {
                pending.finish()
            }
        }
    }
}
