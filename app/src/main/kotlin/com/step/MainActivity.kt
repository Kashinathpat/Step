package com.step

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import android.graphics.Color
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.step.domain.Appearance
import com.step.tracking.TrackingStarter
import com.step.ui.StepRoot
import com.step.ui.theme.StepTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var permissionGranted by mutableStateOf(false)
    private var openWalkRequest by mutableStateOf(false)

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshPermission()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        openWalkRequest = intent?.action == ACTION_OPEN_WALK
        val container = (application as StepApp).container
        setContent {
            val appearance by container.profiles.appearance.collectAsStateWithLifecycle(initialValue = Appearance())
            val dark = appearance.theme.isDark(isSystemInDarkTheme())
            DisposableEffect(dark) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose { }
            }
            StepTheme(appearance) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    StepRoot(
                        container = container,
                        permissionGranted = permissionGranted,
                        onRequestPermission = ::requestPermissions,
                        openWalkRequest = openWalkRequest,
                        onOpenWalkHandled = { openWalkRequest = false },
                        onOnboardingFinished = { TrackingStarter.start(this) },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openWalkRequest = intent.action == ACTION_OPEN_WALK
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

    companion object {
        const val ACTION_OPEN_WALK = "com.step.action.OPEN_WALK"
    }
}
