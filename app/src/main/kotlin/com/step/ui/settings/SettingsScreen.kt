package com.step.ui.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.domain.Appearance
import com.step.domain.CalibrationInfo
import com.step.domain.Confidence
import com.step.domain.Profile
import com.step.domain.StrideModel
import com.step.domain.WidgetOptions
import com.step.healthconnect.HealthUiState
import com.step.miui.MiuiUiState
import com.step.ui.components.SectionCard
import com.step.ui.walk.calibrationDetail
import com.step.ui.walk.calibrationHeadline
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsContent(
    appearance: Appearance,
    onAppearanceChange: (Appearance) -> Unit,
    widgetOptions: WidgetOptions,
    onWidgetOptionsChange: (WidgetOptions) -> Unit,
    stepNotification: Boolean,
    onStepNotificationChange: (Boolean) -> Unit,
    autoPause: Boolean,
    onAutoPauseChange: (Boolean) -> Unit,
    profile: Profile,
    onChange: (Profile) -> Unit,
    calibration: CalibrationInfo,
    onResetCalibration: () -> Unit,
    health: HealthUiState,
    onConnectHealth: () -> Unit,
    onSyncHealth: () -> Unit,
    onReimportHealth: () -> Unit,
    miui: MiuiUiState,
    onReimportMiui: () -> Unit,
    manufacturer: String,
    onOpenBackgroundSetting: (GuidanceAction) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        SectionCard("Appearance") { AppearanceSection(appearance, onAppearanceChange) }
        SectionCard("Notification") {
            SwitchRow(
                "Step notification",
                "Today's steps in the notification shade. Off stops the always-on step service; your phone still counts steps and catches up when you open Step.",
                stepNotification,
                onStepNotificationChange,
            )
        }
        SectionCard("Walks") {
            SwitchRow("Auto-pause", "Pauses a tracked walk when you stop moving.", autoPause, onAutoPauseChange)
        }
        SectionCard("Home screen widget") { WidgetSection(widgetOptions, onWidgetOptionsChange) }
        SectionCard("You") {
            GoalControl(profile.dailyGoal, { onChange(profile.copy(dailyGoal = it)) })
            BodyStats(profile, onChange)
            SexSelector(profile.sex, { onChange(profile.copy(sex = it)) })
        }
        SectionCard("Stride", trailing = {
            if (profile.manualStrideCm == null) {
                FilledTonalButton(
                    onClick = onResetCalibration,
                    enabled = profile.strideCalibration != 1f || profile.strideSlope != 0f || calibration.walks > 0,
                    modifier = Modifier.semantics { contentDescription = "Reset calibration" },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                ) { Text("Reset", style = MaterialTheme.typography.labelLarge) }
            }
        }) { StrideSection(profile, calibration, onChange) }
        if (miui != MiuiUiState.Hidden) SectionCard("Xiaomi step history") { MiuiSection(miui, onReimportMiui) }
        SectionCard("Health Connect", trailing = { ReadOnlyChip() }) {
            HealthSection(health, onConnectHealth, onSyncHealth, onReimportHealth)
        }
        SectionCard("Keep the live count fresh") { BackgroundSection(manufacturer, onOpenBackgroundSetting) }
    }
}

@Composable
private fun WidgetSection(options: WidgetOptions, onChange: (WidgetOptions) -> Unit) {
    SwitchRow("Hourly pulse strip", "Shown on the 4x2 widget", options.pulseStrip) { onChange(options.copy(pulseStrip = it)) }
}

@Composable
private fun SwitchRow(title: String, caption: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun ReadOnlyChip() {
    Text(
        "Read-only",
        modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onTertiaryContainer,
    )
}

@Composable
private fun StrideSection(profile: Profile, calibration: CalibrationInfo, onChange: (Profile) -> Unit) {
    var advanced by rememberSaveable { mutableStateOf(profile.manualStrideCm != null) }
    var manual by rememberSaveable { mutableStateOf(profile.manualStrideCm?.let(::formatNumber).orEmpty()) }
    val stride = StrideModel.strideMeters(profile, StrideModel.DEFAULT_CADENCE) * 100
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("%.1f".format(Locale.US, stride), style = MaterialTheme.typography.headlineMedium)
        Text(
            "cm walking stride",
            modifier = Modifier.padding(bottom = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (profile.manualStrideCm != null) {
        Text(
            "Using your custom stride.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            ConfidenceBars(calibration.confidence)
            Text(
                "Calibration x%.2f - %s".format(Locale.US, profile.strideCalibration, calibrationHeadline(calibration)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            calibrationDetail(calibration),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val turn by animateFloatAsState(if (advanced) 180f else 0f, MaterialTheme.motionScheme.defaultSpatialSpec(), label = "chevron")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClickLabel = "Toggle advanced") { advanced = !advanced }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Advanced", style = MaterialTheme.typography.titleSmall)
        Icon(Icons.Filled.ExpandMore, contentDescription = null, modifier = Modifier.rotate(turn))
    }
    AnimatedVisibility(advanced) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Set your own step length in centimeters. It replaces the learned calibration, so walks stop changing it. Clear it to go back.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NumberField(
                value = manual,
                label = "Custom stride (cm, optional)",
                valid = manual.isEmpty() || parseInRange(manual, ProfileLimits.stride) != null,
                modifier = Modifier.fillMaxWidth(),
            ) {
                manual = it
                if (it.isEmpty()) onChange(profile.copy(manualStrideCm = null))
                else parseInRange(it, ProfileLimits.stride)?.let { v -> onChange(profile.copy(manualStrideCm = v)) }
            }
        }
    }
}

@Composable
private fun ConfidenceBars(confidence: Confidence) {
    val filled = confidence.ordinal
    Row(Modifier.semantics { contentDescription = "Confidence $filled of 3" }, horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
        repeat(3) { index ->
            Box(
                Modifier
                    .width(5.dp)
                    .height((8 + index * 5).dp)
                    .clip(CircleShape)
                    .background(if (index < filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
            )
        }
    }
}

@Composable
private fun BackgroundSection(manufacturer: String, onOpen: (GuidanceAction) -> Unit) {
    Text(
        "Your phone's step sensor always counts, even if Step is closed. " +
            "These settings keep the notification and widget updating.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    BackgroundGuidance.steps(manufacturer).forEachIndexed { index, step ->
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${index + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary)
                }
                Text(step.title, style = MaterialTheme.typography.titleSmall)
            }
            Text(step.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { onOpen(step.action) }) { Text(step.button) }
        }
    }
}

@Composable
private fun MiuiSection(state: MiuiUiState, onReimport: () -> Unit) {
    Text(
        "Imports the daily steps your phone's own step counter has recorded, including days before Step was installed.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    when (state) {
        MiuiUiState.Hidden -> Unit
        MiuiUiState.NeedsPermission -> Text(
            "Allow physical activity access to import your history.",
            style = MaterialTheme.typography.titleSmall,
        )
        is MiuiUiState.Ready -> {
            Text(
                when {
                    state.syncing -> "Importing..."
                    state.failed -> "Import failed. Try again."
                    state.lastSyncMillis != null -> "Last imported " + formatSyncTime(state.lastSyncMillis)
                    else -> "Ready"
                },
                style = MaterialTheme.typography.titleSmall,
            )
            OutlinedButton(onClick = onReimport, enabled = !state.syncing) { Text("Re-import all") }
        }
    }
}

@Composable
private fun HealthSection(state: HealthUiState, onConnect: () -> Unit, onSync: () -> Unit, onReimport: () -> Unit) {
    when (state) {
        HealthUiState.Loading -> Text("Checking Health Connect...", style = MaterialTheme.typography.bodyMedium)
        HealthUiState.Unavailable -> Text(
            "Health Connect is not available on this phone.",
            style = MaterialTheme.typography.bodyMedium,
        )
        HealthUiState.UpdateRequired -> Text(
            "Update Health Connect from the Play Store to import your step history.",
            style = MaterialTheme.typography.bodyMedium,
        )
        HealthUiState.NotConnected -> {
            Text(
                "Import your past steps from other apps. Step only reads this data and never changes it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onConnect) { Text("Connect") }
        }
        is HealthUiState.Connected -> {
            Text(
                when {
                    state.syncing -> "Syncing..."
                    state.failed -> "Last sync failed. Try again."
                    state.lastSyncMillis != null -> "Last synced " + formatSyncTime(state.lastSyncMillis)
                    else -> "Connected"
                },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                "Step only reads your Health Connect data. It never changes or adds anything there.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onSync, enabled = !state.syncing) { Text("Sync now") }
                OutlinedButton(onClick = onReimport, enabled = !state.syncing) { Text("Re-import all") }
            }
        }
    }
}

fun formatSyncTime(millis: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM, HH:mm", locale))
