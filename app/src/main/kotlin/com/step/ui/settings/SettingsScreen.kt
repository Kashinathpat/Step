package com.step.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.step.domain.Appearance
import com.step.domain.CalibrationInfo
import com.step.domain.Profile
import com.step.healthconnect.HealthUiState
import com.step.miui.MiuiUiState
import com.step.ui.walk.calibrationDetail
import com.step.ui.walk.calibrationHeadline
import com.step.domain.StrideModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsContent(
    appearance: Appearance,
    onAppearanceChange: (Appearance) -> Unit,
    wallpaperAvailable: Boolean,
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
        modifier.verticalScroll(rememberScrollState()).padding(contentPadding).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card("Appearance") { AppearanceSection(appearance, onAppearanceChange, wallpaperAvailable) }
        Card("Profile") { ProfileForm(profile, onChange) }
        Card("Stride") { StrideSection(profile, calibration, onChange, onResetCalibration) }
        if (miui != MiuiUiState.Hidden) Card("Xiaomi step history") { MiuiSection(miui, onReimportMiui) }
        Card("Health Connect") { HealthSection(health, onConnectHealth, onSyncHealth, onReimportHealth) }
        Card("Keep the live count fresh") { BackgroundSection(manufacturer, onOpenBackgroundSetting) }
    }
}

@Composable
private fun StrideSection(
    profile: Profile,
    calibration: CalibrationInfo,
    onChange: (Profile) -> Unit,
    onReset: () -> Unit,
) {
    var manual by rememberSaveable { mutableStateOf(profile.manualStrideCm?.let(::formatNumber).orEmpty()) }
    val stride = StrideModel.strideMeters(profile, StrideModel.DEFAULT_CADENCE) * 100
    Text(
        "Walking stride: %.1f cm".format(stride),
        style = MaterialTheme.typography.titleMedium,
    )
    if (profile.manualStrideCm != null) {
        Text(
            "Using your custom stride.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        Text(
            "Calibration x%.2f - %s".format(profile.strideCalibration, calibrationHeadline(calibration)),
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            calibrationDetail(calibration),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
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
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
            onClick = onReset,
            enabled = profile.strideCalibration != 1f || profile.strideSlope != 0f || calibration.walks > 0,
        ) { Text("Reset calibration") }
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
    BackgroundGuidance.steps(manufacturer).forEach { step ->
        Text(step.title, style = MaterialTheme.typography.titleMedium)
        Text(step.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedButton(onClick = { onOpen(step.action) }) { Text(step.button) }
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
            style = MaterialTheme.typography.titleMedium,
        )
        is MiuiUiState.Ready -> {
            Text(
                when {
                    state.syncing -> "Importing..."
                    state.failed -> "Import failed. Try again."
                    state.lastSyncMillis != null -> "Last imported " + formatSyncTime(state.lastSyncMillis)
                    else -> "Ready"
                },
                style = MaterialTheme.typography.titleMedium,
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
                style = MaterialTheme.typography.titleMedium,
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

@Composable
private fun Card(title: String, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}
