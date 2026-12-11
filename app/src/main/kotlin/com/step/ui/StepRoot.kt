package com.step.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.step.AppContainer
import com.step.domain.Profile
import com.step.healthconnect.AndroidHealthDataSource
import com.step.healthconnect.HealthConnectViewModel
import com.step.healthconnect.HealthPermissions
import com.step.miui.MiuiViewModel
import com.step.ui.history.DayDetailContent
import com.step.ui.history.DayDetailViewModel
import com.step.ui.history.HistoryContent
import com.step.ui.history.HistoryViewModel
import com.step.ui.onboarding.OnboardingContent
import com.step.ui.settings.BackgroundSettingsLauncher
import com.step.ui.settings.SettingsContent
import com.step.ui.settings.SettingsViewModel
import com.step.tracking.TrackingStarter
import com.step.ui.today.TodayContent
import com.step.ui.today.TodayViewModel
import com.step.ui.walk.WalkContent
import com.step.ui.walk.WalkDetailContent
import com.step.ui.walk.WalkDetailViewModel
import com.step.ui.walk.WalkViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

private enum class Tab(val label: String, val icon: ImageVector) {
    Today("Today", Icons.Filled.DirectionsWalk),
    History("History", Icons.Filled.BarChart),
    Walk("Walk", Icons.AutoMirrored.Filled.DirectionsRun),
    Settings("Settings", Icons.Filled.Settings),
}

@Composable
fun StepRoot(
    container: AppContainer,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    onOnboardingFinished: () -> Unit,
) {
    val onboarded by container.profiles.onboarded.collectAsStateWithLifecycle(initialValue = null)
    when (onboarded) {
        null -> Box(Modifier.fillMaxSize())
        false -> OnboardingRoute(container, permissionGranted, onRequestPermission, onOnboardingFinished)
        true -> MainShell(container, permissionGranted, onRequestPermission)
    }
}

@Composable
private fun OnboardingRoute(
    container: AppContainer,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    onFinished: () -> Unit,
) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var profile by remember { mutableStateOf(Profile()) }
    val scope = rememberCoroutineScope()
    val health = viewModel<HealthConnectViewModel>(factory = viewModelFactory {
        initializer { HealthConnectViewModel(container.healthSync, container.profiles) }
    })
    val healthState by health.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(AndroidHealthDataSource.permissionContract()) { health.refresh() }
    LaunchedEffect(page) { if (page == 1) health.refresh() }
    OnboardingContent(
        page = page,
        permissionGranted = permissionGranted,
        profile = profile,
        health = healthState,
        onConnectHealth = { launcher.launch(HealthPermissions.ALL) },
        onRequestPermission = onRequestPermission,
        onProfileChange = { profile = it },
        onNext = { page += 1 },
        onBack = { page -= 1 },
        onFinish = {
            scope.launch {
                container.profiles.save(profile)
                container.profiles.markOnboarded()
                onFinished()
            }
        },
    )
}

@Composable
private fun MainShell(container: AppContainer, permissionGranted: Boolean, onRequestPermission: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it,
                        onClick = { tab = it },
                        icon = { Icon(it.icon, contentDescription = null) },
                        label = { Text(it.label) },
                    )
                }
            }
        },
    ) { padding ->
        when (tab) {
            Tab.Today -> TodayRoute(container, permissionGranted, onRequestPermission, padding)
            Tab.History -> HistoryRoute(container, padding)
            Tab.Walk -> WalkRoute(container, padding)
            Tab.Settings -> SettingsRoute(container, padding)
        }
    }
}

@Composable
private fun TodayRoute(
    container: AppContainer,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    padding: PaddingValues,
) {
    val viewModel = viewModel<TodayViewModel>(factory = viewModelFactory {
        initializer { TodayViewModel(container.steps, container.profiles) }
    })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val now by produceMinuteClock()
    TodayContent(
        state = state,
        date = now.toLocalDate(),
        nowHour = now.hour,
        permissionGranted = permissionGranted,
        sensorAvailable = container.sensor.available,
        onGrantPermission = onRequestPermission,
        contentPadding = padding,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun HistoryRoute(container: AppContainer, padding: PaddingValues) {
    var openDay by rememberSaveable { mutableStateOf<Long?>(null) }
    val day = openDay?.let(LocalDate::ofEpochDay)
    if (day == null) {
        val viewModel = viewModel<HistoryViewModel>(factory = viewModelFactory {
            initializer { HistoryViewModel(container.steps, container.profiles) }
        })
        val state by viewModel.state.collectAsStateWithLifecycle()
        HistoryContent(
            state = state,
            onPeriodChange = viewModel::setPeriod,
            onPrevious = viewModel::previous,
            onNext = viewModel::next,
            onOpenDay = { openDay = it.toEpochDay() },
            contentPadding = padding,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        BackHandler { openDay = null }
        val viewModel = viewModel<DayDetailViewModel>(key = day.toString(), factory = viewModelFactory {
            initializer { DayDetailViewModel(day, container.steps, container.profiles) }
        })
        val state by viewModel.state.collectAsStateWithLifecycle()
        DayDetailContent(day, state, onBack = { openDay = null }, contentPadding = padding, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun WalkRoute(container: AppContainer, padding: PaddingValues) {
    val context = LocalContext.current
    var openWalk by rememberSaveable { mutableStateOf<Long?>(null) }
    var locationGranted by remember { mutableStateOf(TrackingStarter.hasLocationPermission(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        locationGranted = TrackingStarter.hasLocationPermission(context)
    }
    val id = openWalk
    if (id == null) {
        val viewModel = viewModel<WalkViewModel>(factory = viewModelFactory {
            initializer { WalkViewModel(container.walkRecorder, container.walks, container.profiles, container.strideCalibration) }
        })
        val state by viewModel.state.collectAsStateWithLifecycle()
        WalkContent(
            state = state,
            locationGranted = locationGranted,
            onRequestLocation = {
                launcher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            },
            onStart = { if (viewModel.start()) TrackingStarter.startWalkService(context) },
            onStop = { viewModel.stop { saved -> openWalk = saved } },
            onOpenWalk = { openWalk = it },
            contentPadding = padding,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        BackHandler { openWalk = null }
        val viewModel = viewModel<WalkDetailViewModel>(key = "walk-$id", factory = viewModelFactory {
            initializer { WalkDetailViewModel(id, container.walks, container.strideCalibration) }
        })
        val state by viewModel.state.collectAsStateWithLifecycle()
        WalkDetailContent(
            state = state,
            onBack = { openWalk = null },
            onDelete = { viewModel.delete { openWalk = null } },
            contentPadding = padding,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun SettingsRoute(container: AppContainer, padding: PaddingValues) {
    val viewModel = viewModel<SettingsViewModel>(factory = viewModelFactory {
        initializer { SettingsViewModel(container.profiles, container.strideCalibration) }
    })
    val health = viewModel<HealthConnectViewModel>(factory = viewModelFactory {
        initializer { HealthConnectViewModel(container.healthSync, container.profiles) }
    })
    val context = LocalContext.current
    val miui = viewModel<MiuiViewModel>(factory = viewModelFactory {
        initializer { MiuiViewModel(container.miuiSync, container.profiles) }
    })
    val launcher = rememberLauncherForActivityResult(AndroidHealthDataSource.permissionContract()) { health.refresh() }
    LaunchedEffect(Unit) {
        health.refresh()
        miui.refresh()
    }
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val calibration by viewModel.calibrationInfo.collectAsStateWithLifecycle()
    val miuiState by miui.state.collectAsStateWithLifecycle()
    val healthState by health.state.collectAsStateWithLifecycle()
    profile?.let {
        SettingsContent(
            profile = it,
            onChange = viewModel::update,
            calibration = calibration,
            onResetCalibration = viewModel::resetCalibration,
            health = healthState,
            onConnectHealth = { launcher.launch(HealthPermissions.ALL) },
            onSyncHealth = { health.syncNow() },
            onReimportHealth = { health.syncNow(full = true) },
            miui = miuiState,
            onReimportMiui = { miui.syncNow(full = true) },
            manufacturer = Build.MANUFACTURER,
            onOpenBackgroundSetting = { BackgroundSettingsLauncher.open(context, it) },
            contentPadding = padding,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun produceMinuteClock() = produceState(LocalDateTime.now()) {
    while (true) {
        delay(30_000)
        value = LocalDateTime.now()
    }
}
