package com.step.ui

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.step.AppContainer
import com.step.domain.Formatters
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
import com.step.ui.settings.BackgroundGuidance
import com.step.ui.settings.BackgroundSettingsLauncher
import com.step.ui.settings.GuidanceAction
import com.step.ui.settings.SettingsActions
import com.step.ui.settings.SettingsState
import com.step.ui.settings.SettingsContent
import com.step.ui.settings.SettingsViewModel
import com.step.ui.settings.SystemSettings
import com.step.tracking.TrackingStarter
import com.step.ui.shell.SettingsSheet
import com.step.ui.shell.StepShell
import com.step.ui.shell.Tab
import com.step.ui.today.TodayContent
import com.step.ui.today.TodayViewModel
import com.step.ui.walk.WalkContent
import com.step.ui.walk.WalkActions
import com.step.ui.walk.WalkDetailContent
import com.step.ui.walk.WalkDetailViewModel
import com.step.ui.walk.WalkViewModel
import com.step.walk.AndroidLocationAccess
import com.step.walk.LocationReadiness
import com.step.walk.WalkState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Composable
fun StepRoot(
    container: AppContainer,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    onOnboardingFinished: () -> Unit,
    openTodayRequest: Boolean = false,
    onOpenTodayHandled: () -> Unit = {},
) {
    val onboarded by container.profiles.onboarded.collectAsStateWithLifecycle(initialValue = null)
    when (onboarded) {
        null -> Box(Modifier.fillMaxSize())
        false -> OnboardingRoute(container, permissionGranted, onRequestPermission, onOnboardingFinished)
        true -> MainShell(container, permissionGranted, onRequestPermission, openTodayRequest, onOpenTodayHandled)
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
    var finishing by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf(Profile()) }
    BackHandler(enabled = page > 0) { page -= 1 }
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
            if (!finishing) scope.launch {
                finishing = true
                container.profiles.save(profile)
                container.profiles.markOnboarded()
                onFinished()
            }
        },
    )
}

@Composable
private fun MainShell(
    container: AppContainer,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    openTodayRequest: Boolean,
    onOpenTodayHandled: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(Tab.Today) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    var openDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var openWalk by rememberSaveable { mutableStateOf<Long?>(null) }
    LaunchedEffect(openTodayRequest) {
        if (openTodayRequest) {
            tab = Tab.Today
            settingsOpen = false
            openDay = null
            openWalk = null
            onOpenTodayHandled()
        }
    }
    val walk by container.walkRecorder.state.collectAsStateWithLifecycle()
    val banner = (walk as? WalkState.Active)?.takeIf { tab != Tab.Walk }?.let { walkBannerText(it) }
    val now by produceMinuteClock()
    val today = now.toLocalDate()
    val locale = LocalConfiguration.current.locales[0]
    val pages = rememberSaveableStateHolder()
    val fullPage = openDay != null || openWalk != null
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val recoveredWalk by container.walkRecorder.recoveredWalk.collectAsStateWithLifecycle()
    LaunchedEffect(recoveredWalk) {
        val id = recoveredWalk ?: return@LaunchedEffect
        val result = snackbar.showSnackbar("Your last walk was cut short, but it is saved", "View", duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) {
            openDay = null
            openWalk = id
        }
        container.walkRecorder.recoveredWalkShown()
    }
    Box(Modifier.fillMaxSize()) {
        StepShell(
            tab = tab,
            onTabChange = { tab = it; openDay = null; openWalk = null },
            title = tab.label.takeUnless { fullPage || (tab == Tab.Walk && walk is WalkState.Active) },
            showNav = !fullPage,
            subtitle = if (tab == Tab.Today) today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)) else null,
            onOpenSettings = { settingsOpen = true },
            walkBanner = banner,
            onBannerClick = { tab = Tab.Walk; openDay = null; openWalk = null },
            snackbar = snackbar,
        ) { padding ->
            val day = openDay?.let(LocalDate::ofEpochDay)
            val walkId = openWalk
            if (walkId != null) {
                WalkDetailRoute(container, walkId, padding, onBack = { openWalk = null }) {
                    openWalk = null
                    scope.launch { deleteWithUndo(container, walkId, snackbar) }
                }
            } else if (day != null) {
                DayRoute(container, day, day == today, padding) { openDay = null }
            } else {
                pages.SaveableStateProvider(tab) {
                    when (tab) {
                        Tab.Today -> TodayRoute(
                            container, permissionGranted, onRequestPermission, padding,
                            onOpenDay = { openDay = it.toEpochDay() },
                            onStartWalk = if (walk is WalkState.Active) null else ({ tab = Tab.Walk }),
                        )
                        Tab.History -> HistoryRoute(container, padding) { openDay = it.toEpochDay() }
                        Tab.Walk -> WalkRoute(container, padding, { openWalk = it }) { scope.launch { snackbar.showSnackbar("Too short to save") } }
                    }
                }
            }
        }
        val settingsSnackbar = remember { SnackbarHostState() }
        SettingsSheet(settingsOpen, { settingsOpen = false }, snackbar = settingsSnackbar) { padding ->
            SettingsRoute(container, padding, settingsSnackbar)
        }
    }
}

private suspend fun deleteWithUndo(container: AppContainer, id: Long, snackbar: SnackbarHostState) {
    val removed = container.walks.remove(id) ?: return
    container.strideCalibration.apply()
    if (snackbar.showSnackbar("Walk deleted", "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
        container.walks.restore(removed)
        container.strideCalibration.apply()
    }
}

fun walkBannerText(walk: WalkState.Active): String {
    val text = "${Formatters.kilometers(walk.snapshot.distanceMeters)} km \u00B7 ${Formatters.clock(walk.snapshot.elapsedMillis)}"
    return if (walk.snapshot.paused) "Paused \u00B7 $text" else text
}

@Composable
private fun TodayRoute(
    container: AppContainer,
    permissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    padding: PaddingValues,
    onOpenDay: (LocalDate) -> Unit,
    onStartWalk: (() -> Unit)?,
) {
    val viewModel = viewModel<TodayViewModel>(factory = viewModelFactory {
        initializer { TodayViewModel(container.steps, container.profiles) }
    })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val sensorStalled by container.sensor.stalled.collectAsStateWithLifecycle()
    TodayContent(
        state = state,
        permissionGranted = permissionGranted,
        sensorAvailable = container.sensor.available,
        sensorStalled = sensorStalled,
        onGrantPermission = onRequestPermission,
        onOpenDay = onOpenDay,
        onStartWalk = onStartWalk,
        contentPadding = padding,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun HistoryRoute(container: AppContainer, padding: PaddingValues, onOpenDay: (LocalDate) -> Unit) {
    val viewModel = viewModel<HistoryViewModel>(factory = viewModelFactory {
        initializer { HistoryViewModel(container.steps, container.profiles) }
    })
    val state by viewModel.state.collectAsStateWithLifecycle()
    HistoryContent(
        state = state,
        onPeriodChange = viewModel::setPeriod,
        onPrevious = viewModel::previous,
        onNext = viewModel::next,
        onOpenDay = onOpenDay,
        contentPadding = padding,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun DayRoute(container: AppContainer, day: LocalDate, isToday: Boolean, padding: PaddingValues, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val viewModel = viewModel<DayDetailViewModel>(key = day.toString(), factory = viewModelFactory {
        initializer { DayDetailViewModel(day, container.steps, container.profiles) }
    })
    val state by viewModel.state.collectAsStateWithLifecycle()
    DayDetailContent(day, isToday, state, onBack = onBack, contentPadding = padding, modifier = Modifier.fillMaxSize())
}

private const val GPS_ON_TIMEOUT_MILLIS = 5_000L

@Composable
internal fun WalkRoute(container: AppContainer, padding: PaddingValues, onOpenWalk: (Long) -> Unit, onTooShort: () -> Unit) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    var blocked by rememberSaveable { mutableStateOf(false) }
    var askToTurnOn by rememberSaveable { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh++ }
    val gpsOn by remember(context) { AndroidLocationAccess.gpsEnabledChanges(context) }
        .collectAsStateWithLifecycle(AndroidLocationAccess.gpsEnabled(context))
    val readiness = remember(refresh, gpsOn, blocked) { AndroidLocationAccess.readiness(context, blocked, gpsOn) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        blocked = AndroidLocationAccess.permissionBlocked(context)
        refresh++
    }
    val viewModel = viewModel<WalkViewModel>(factory = viewModelFactory {
        initializer { WalkViewModel(container.walkRecorder, container.walks, container.profiles, container.strideCalibration, container.steps) }
    })
    val state by viewModel.state.collectAsStateWithLifecycle()
    val openLocationSettings = { SystemSettings.open(context, SystemSettings.locationSource()) }
    val scope = rememberCoroutineScope()
    var prompting by remember { mutableStateOf(false) }
    var startAfterPrompt by rememberSaveable { mutableStateOf(false) }
    val startWalk = { if (viewModel.start()) TrackingStarter.startWalkService(context) }
    val prompt = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        refresh++
        val start = startAfterPrompt && result.resultCode == Activity.RESULT_OK
        startAfterPrompt = false
        // GPS can come on a moment after the pop-up closes.
        if (start) scope.launch {
            val on = withTimeoutOrNull(GPS_ON_TIMEOUT_MILLIS) { AndroidLocationAccess.gpsEnabledChanges(context).first { it } }
            if (on == true) startWalk()
        }
    }
    fun turnOnLocation(thenStart: Boolean, withoutPrompt: () -> Unit) {
        if (prompting) return
        prompting = true
        scope.launch {
            val sender = container.locationPrompt.sender()
            if (sender != null) {
                startAfterPrompt = thenStart
                prompt.launch(IntentSenderRequest.Builder(sender).build())
            } else {
                withoutPrompt()
            }
            prompting = false
        }
    }
    WalkContent(
        state = state,
        readiness = readiness,
        loadRoute = viewModel::route,
        actions = WalkActions(
            onPrimary = {
                when (readiness) {
                    LocationReadiness.READY -> startWalk()
                    LocationReadiness.SERVICES_OFF -> turnOnLocation(thenStart = true) { askToTurnOn = true }
                    LocationReadiness.NEEDS_PERMISSION -> launcher.launch(AndroidLocationAccess.permissions)
                    LocationReadiness.NEEDS_PRECISE ->
                        if (blocked) SystemSettings.open(context, SystemSettings.appDetails(context)) else launcher.launch(AndroidLocationAccess.permissions)
                    LocationReadiness.PERMISSION_BLOCKED -> SystemSettings.open(context, SystemSettings.appDetails(context))
                    LocationReadiness.NO_GPS -> Unit
                }
            },
            onTarget = viewModel::setTarget,
            onTurnOnLocation = { turnOnLocation(thenStart = false, openLocationSettings) },
            onPause = { viewModel.pause() },
            onResume = { viewModel.resume() },
            onStop = { viewModel.stop { saved -> if (saved != null) onOpenWalk(saved) else onTooShort() } },
            onOpenWalk = onOpenWalk,
        ),
        contentPadding = padding,
        modifier = Modifier.fillMaxSize(),
    )
    if (askToTurnOn) {
        LocationOffDialog(onTurnOn = { askToTurnOn = false; openLocationSettings() }, onDismiss = { askToTurnOn = false })
    }
}

@Composable
private fun LocationOffDialog(onTurnOn: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Turn on location?") },
        text = {
            Text(
                "Step needs your phone's location (GPS) to track a walk's distance, pace and route. " +
                    "Location is off, or set to a mode that does not use GPS."
            )
        },
        confirmButton = { TextButton(onClick = onTurnOn) { Text("Turn on") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}

@Composable
private fun WalkDetailRoute(container: AppContainer, id: Long, padding: PaddingValues, onBack: () -> Unit, onDelete: () -> Unit) {
    BackHandler(onBack = onBack)
    val viewModel = viewModel<WalkDetailViewModel>(key = "walk-$id", factory = viewModelFactory {
        initializer { WalkDetailViewModel(id, container.walks, container.profiles) }
    })
    val state by viewModel.state.collectAsStateWithLifecycle()
    WalkDetailContent(state, onBack, onDelete, contentPadding = padding, modifier = Modifier.fillMaxSize())
}

@Composable
private fun SettingsRoute(container: AppContainer, padding: PaddingValues, snackbar: SnackbarHostState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel = viewModel<SettingsViewModel>(factory = viewModelFactory {
        initializer { SettingsViewModel(container.profiles, container.strideCalibration) }
    })
    val health = viewModel<HealthConnectViewModel>(factory = viewModelFactory {
        initializer { HealthConnectViewModel(container.healthSync, container.profiles) }
    })
    val miui = viewModel<MiuiViewModel>(factory = viewModelFactory {
        initializer { MiuiViewModel(container.miuiSync, container.profiles) }
    })
    val launcher = rememberLauncherForActivityResult(AndroidHealthDataSource.permissionContract()) { health.refresh() }
    LaunchedEffect(Unit) {
        health.refresh()
        miui.refresh()
    }
    var detected by remember { mutableStateOf(BackgroundGuidance.detect(context, Build.MANUFACTURER)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { detected = BackgroundGuidance.detect(context, Build.MANUFACTURER) }
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val calibration by viewModel.calibrationInfo.collectAsStateWithLifecycle()
    val miuiState by miui.state.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val widgetOptions by viewModel.widgetOptions.collectAsStateWithLifecycle()
    val stepNotification by viewModel.stepNotification.collectAsStateWithLifecycle()
    val autoPause by viewModel.autoPause.collectAsStateWithLifecycle()
    val healthState by health.state.collectAsStateWithLifecycle()
    val finished by viewModel.finishedSetup.collectAsStateWithLifecycle()
    val saved = profile ?: return
    SettingsContent(
        state = SettingsState(
            saved, appearance, stepNotification, widgetOptions, autoPause, calibration, healthState, miuiState,
            guidance = BackgroundGuidance.steps(Build.MANUFACTURER, detected.keys),
            finished = finished - detected.keys + detected.filterValues { it }.keys,
            detected = detected.keys,
        ),
        actions = SettingsActions(
            onProfile = viewModel::update,
            onAppearance = viewModel::setAppearance,
            onStepNotification = viewModel::setStepNotification,
            onWidgetOptions = viewModel::setWidgetOptions,
            onAutoPause = viewModel::setAutoPause,
            onResetCalibration = {
                scope.launch {
                    val before = viewModel.resetCalibration()
                    val result = snackbar.showSnackbar("Stride calibration reset", "Undo", duration = SnackbarDuration.Long)
                    if (result == SnackbarResult.ActionPerformed) viewModel.restoreCalibration(before)
                }
            },
            onConnectHealth = { launcher.launch(HealthPermissions.ALL) },
            onSyncHealth = { health.syncNow() },
            onReimportHealth = { health.syncNow(full = true) },
            onReimportMiui = { miui.syncNow(full = true) },
            onOpenGuidance = { BackgroundSettingsLauncher.open(context, it) },
            onFinishGuidance = viewModel::setSetupFinished,
        ),
        contentPadding = padding,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun produceMinuteClock() = produceState(LocalDateTime.now()) {
    while (true) {
        delay(30_000)
        value = LocalDateTime.now()
    }
}
