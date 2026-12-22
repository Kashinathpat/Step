package com.step.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.domain.Appearance
import com.step.domain.CalibrationInfo
import com.step.domain.Profile
import com.step.domain.StrideModel
import com.step.domain.WidgetOptions
import com.step.healthconnect.HealthUiState
import com.step.miui.MiuiUiState
import com.step.ui.components.CardSurface
import com.step.ui.components.rememberTick
import com.step.ui.theme.LobedShape
import com.step.ui.walk.calibrationDetail
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class SettingsState(
    val profile: Profile = Profile(),
    val appearance: Appearance = Appearance(),
    val stepNotification: Boolean = true,
    val widgetOptions: WidgetOptions = WidgetOptions(),
    val autoPause: Boolean = true,
    val calibration: CalibrationInfo = CalibrationInfo.NONE,
    val health: HealthUiState = HealthUiState.Loading,
    val miui: MiuiUiState = MiuiUiState.Hidden,
    val guidance: List<GuidanceStep> = emptyList(),
    val finished: Set<GuidanceAction> = emptySet(),
)

class SettingsActions(
    val onProfile: (Profile) -> Unit,
    val onAppearance: (Appearance) -> Unit,
    val onStepNotification: (Boolean) -> Unit,
    val onWidgetOptions: (WidgetOptions) -> Unit,
    val onAutoPause: (Boolean) -> Unit,
    val onResetCalibration: () -> Unit,
    val onConnectHealth: () -> Unit,
    val onSyncHealth: () -> Unit,
    val onReimportHealth: () -> Unit,
    val onReimportMiui: () -> Unit,
    val onOpenGuidance: (GuidanceAction) -> Unit,
    val onFinishGuidance: (GuidanceAction, Boolean) -> Unit,
)

@Composable
fun SettingsContent(state: SettingsState, actions: SettingsActions, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val profile = state.profile
    Column(modifier.verticalScroll(rememberScrollState()).padding(contentPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GroupTitle("Goal and profile")
        GoalControl(profile) { actions.onProfile(profile.copy(dailyGoal = it)) }
        BodyStats(profile, actions.onProfile, Modifier.padding(horizontal = 16.dp))
        SexSelector(profile.sex, { actions.onProfile(profile.copy(sex = it)) }, Modifier.padding(horizontal = 16.dp))

        GroupTitle("Look and feel")
        CardSurface { AppearanceSection(state.appearance, actions.onAppearance) }

        GroupTitle("Notification and widget")
        RowGroup {
            SwitchRow(
                Icons.Filled.Notifications, "Step notification", "Live count in the shade. When off, steps still catch up on opening.",
                state.stepNotification, rowShape(first = true, last = false), actions.onStepNotification,
            )
            SwitchRow(Icons.Filled.Widgets, "Hourly chart on 4\u00D72 widget", null, state.widgetOptions.hourlyChart, rowShape(first = false, last = true)) {
                actions.onWidgetOptions(state.widgetOptions.copy(hourlyChart = it))
            }
        }

        GroupTitle("Walks")
        RowGroup {
            SwitchRow(
                Icons.Filled.Pause, "Auto-pause", "Pauses a tracked walk when you stop moving.",
                state.autoPause, rowShape(first = true, last = false), actions.onAutoPause,
            )
            StrideRow(profile, state.calibration, actions.onResetCalibration)
            CustomStrideRow(profile, actions.onProfile)
        }

        GroupTitle("Step history")
        RowGroup {
            HealthRow(state.health, state.miui == MiuiUiState.Hidden, actions)
            if (state.miui != MiuiUiState.Hidden) MiuiRow(state.miui, actions.onReimportMiui)
        }

        val done = state.guidance.count { it.action in state.finished }
        GroupTitle("Keep the live count running", "$done of ${state.guidance.size} done")
        RowGroup {
            state.guidance.forEachIndexed { index, step ->
                GuidanceRow(step, step.action in state.finished, rowShape(index == 0, index == state.guidance.lastIndex), actions)
            }
        }
    }
}

@Composable
private fun quietButton(): ButtonColors =
    ButtonDefaults.buttonColors(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.colorScheme.onSurface)

@Composable
private fun SmallButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    colors: ButtonColors = quietButton(),
) {
    val tick = rememberTick()
    Button(onClick = { tick(); onClick() }, modifier = Modifier.height(48.dp), enabled = enabled, colors = colors, contentPadding = PaddingValues(horizontal = 18.dp)) {
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

@Composable
private fun StrideRow(profile: Profile, calibration: CalibrationInfo, onReset: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val stride = String.format(locale, "Stride %.1f cm", StrideModel.strideMeters(profile, StrideModel.DEFAULT_CADENCE) * 100)
    val manual = profile.manualStrideCm != null
    SettingRow(
        stride, rowShape(first = false, last = false), { RowIcon(Icons.Filled.Straighten) },
        caption = when {
            manual -> "Your own setting, so walks do not change it."
            calibration.walks == 0 -> calibrationDetail(calibration)
            else -> String.format(locale, "Calibration \u00D7%.2f. %s", profile.strideCalibration, calibrationDetail(calibration))
        },
        trailing = if (manual) null else ({
            SmallButton("Reset", onReset, enabled = profile.strideCalibration != 1f || profile.strideSlope != 0f || calibration.walks > 0)
        }),
    )
}

@Composable
private fun CustomStrideRow(profile: Profile, onChange: (Profile) -> Unit) {
    var open by rememberSaveable { mutableStateOf(profile.manualStrideCm != null) }
    var text by rememberSaveable { mutableStateOf(profile.manualStrideCm?.let(::formatNumber).orEmpty()) }
    val turn by animateFloatAsState(if (open) 180f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "chevron")
    SettingRow(
        "Custom stride", rowShape(first = false, last = true), { RowIcon(Icons.Filled.Tune) },
        Modifier.clickable(role = Role.Button) { open = !open },
        caption = "Use your own step length instead of the learned one.",
        trailing = { Icon(Icons.Filled.ExpandMore, contentDescription = null, modifier = Modifier.rotate(turn)) },
    )
    AnimatedVisibility(open) {
        CardSurface(horizontalPadding = 0.dp) {
            NumberField(
                value = text,
                label = "Step length in cm, empty for automatic",
                valid = text.isEmpty() || parseInRange(text, ProfileLimits.stride) != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                text = it
                if (it.isEmpty()) onChange(profile.copy(manualStrideCm = null))
                else parseInRange(it, ProfileLimits.stride)?.let { v -> onChange(profile.copy(manualStrideCm = v)) }
            }
        }
    }
}

@Composable
private fun HealthRow(state: HealthUiState, last: Boolean, actions: SettingsActions) {
    val connected = state as? HealthUiState.Connected
    SettingRow(
        "Health Connect", rowShape(first = true, last = last), { RowIcon(Icons.Filled.Favorite) },
        caption = when (state) {
            HealthUiState.Loading -> "Checking\u2026"
            HealthUiState.Unavailable -> "Not available on this phone."
            HealthUiState.UpdateRequired -> "Update Health Connect from the Play Store to import your steps."
            HealthUiState.NotConnected -> "Import past steps from other apps. Read-only: Step never changes your data."
            is HealthUiState.Connected -> "${syncText(state.syncing, state.failed, state.lastSyncMillis, "Synced", "Connected")} Read-only: Step never changes your data." +
                (if (state.hasHistory) "" else " Only the last 30 days can be imported until you allow access to past data.") +
                if (state.backgroundMissing) " It syncs only while Step is open until you allow background access." else ""
        },
        below = when {
            state == HealthUiState.NotConnected -> ({ SmallButton("Connect", actions.onConnectHealth, colors = ButtonDefaults.buttonColors()) })
            connected != null -> ({
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallButton("Sync now", actions.onSyncHealth, enabled = !connected.syncing, colors = ButtonDefaults.buttonColors())
                    SmallButton("Re-import", actions.onReimportHealth, enabled = !connected.syncing)
                    if (!connected.hasHistory) SmallButton("Allow past data", actions.onConnectHealth)
                    if (connected.backgroundMissing) SmallButton("Allow in background", actions.onConnectHealth)
                }
            })
            else -> null
        },
    )
}

@Composable
private fun MiuiRow(state: MiuiUiState, onReimport: () -> Unit) {
    val ready = state as? MiuiUiState.Ready
    SettingRow(
        "Xiaomi step history", rowShape(first = false, last = true), { RowIcon(Icons.Filled.PhoneAndroid) },
        caption = if (ready == null) "Allow physical activity access to import your history."
        else "${syncText(ready.syncing, ready.failed, ready.lastSyncMillis, "Imported", "Ready to import")} Includes days before Step was installed.",
        below = if (ready == null) null else ({ SmallButton("Re-import", onReimport, enabled = !ready.syncing) }),
    )
}

private fun syncText(running: Boolean, failed: Boolean, lastMillis: Long?, done: String, never: String): String = when {
    running -> "Working on it\u2026"
    failed -> "The last try failed."
    lastMillis != null -> "$done ${formatSyncTime(lastMillis)}."
    else -> "$never."
}

@Composable
private fun GuidanceRow(step: GuidanceStep, done: Boolean, shape: Shape, actions: SettingsActions) {
    val scheme = MaterialTheme.colorScheme
    val tick = rememberTick()
    // Android reports only the battery setting, so the other steps are ticked off by hand.
    val byHand = step.action != GuidanceAction.BATTERY
    val icon = when (step.action) {
        GuidanceAction.BATTERY -> Icons.Filled.BatteryFull
        GuidanceAction.AUTOSTART -> Icons.Filled.Autorenew
        GuidanceAction.APP_DETAILS -> Icons.Filled.Settings
    }
    SettingRow(
        step.title, shape,
        leading = {
            val badge = if (done) LobedShape.COOKIE else CircleShape
            Box(
                Modifier
                    .size(40.dp)
                    .clip(badge)
                    .background(if (done) scheme.primary else scheme.secondaryContainer)
                    .then(
                        if (byHand) Modifier.toggleable(done, role = Role.Checkbox) { tick(); actions.onFinishGuidance(step.action, it) }
                        else Modifier
                    )
                    .semantics { contentDescription = "${step.title}: ${if (done) "done" else "not done"}" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (done) Icons.Filled.Check else icon, contentDescription = null,
                    tint = if (done) scheme.onPrimary else scheme.onSecondaryContainer, modifier = Modifier.size(22.dp),
                )
            }
        },
        modifier = Modifier.clickable(role = Role.Button) { tick(); actions.onOpenGuidance(step.action) },
        caption = if (byHand && !done) "${step.body} Tap the circle once it is set." else step.body,
        trailing = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
    )
}

fun formatSyncTime(millis: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM, HH:mm", locale))
