package com.step

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.step.tracking.TrackingStarter
import com.step.ui.StepRoot
import com.step.ui.theme.StepTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var permissionGranted by mutableStateOf(false)

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshPermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as StepApp).container
        setContent {
            StepTheme {
                StepRoot(
                    container = container,
                    permissionGranted = permissionGranted,
                    onRequestPermission = ::requestPermissions,
                    onOnboardingFinished = { TrackingStarter.start(this) },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermission()
        val container = (application as StepApp).container
        lifecycleScope.launch {
            runCatching { container.miuiSync.sync() }
            runCatching { container.healthSync.sync() }
        }
    }

    private fun refreshPermission() {
        permissionGranted = TrackingStarter.hasPermission(this)
        if (permissionGranted) TrackingStarter.start(this)
    }

    private fun requestPermissions() {
        val wanted = buildList {
            add(Manifest.permission.ACTIVITY_RECOGNITION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissions.launch(wanted.toTypedArray())
    }
}
