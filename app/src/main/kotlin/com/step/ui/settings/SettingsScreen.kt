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
import com.step.domain.Profile
import com.step.healthconnect.HealthUiState
import com.step.domain.StrideModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsContent(
    profile: Profile,
    onChange: (Profile) -> Unit,
    health: HealthUiState,
    onConnectHealth: () -> Unit,
    onSyncHealth: () -> Unit,
    onReimportHealth: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.verticalScroll(rememberScrollState()).padding(contentPadding).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp))
        Card("Profile") { ProfileForm(profile, onChange) }
        Card("Stride") { StrideSection(profile, onChange) }
        Card("Health Connect") { HealthSection(health, onConnectHealth, onSyncHealth, onReimportHealth) }
    }
}

@Composable
private fun StrideSection(profile: Profile, onChange: (Profile) -> Unit) {
    var manual by rememberSaveable { mutableStateOf(profile.manualStrideCm?.let(::formatNumber).orEmpty()) }
    val stride = StrideModel.baseStrideMeters(profile) * 100
    Text(
        "Walking stride: %.1f cm".format(stride),
        style = MaterialTheme.typography.titleMedium,
    )
    Text(
        if (profile.manualStrideCm != null) "Using your custom stride."
        else "Estimated from your height, adjusted by GPS walks (x%.2f).".format(profile.strideCalibration),
        style = MaterialTheme.typography.bodyMedium,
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
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
            onClick = { onChange(profile.copy(strideCalibration = 1f)) },
            enabled = profile.strideCalibration != 1f,
        ) { Text("Reset calibration") }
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
                "Import your past steps from other apps and share the steps counted here.",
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
            if (!state.canWrite) {
                Text(
                    "Write access is off, so steps counted here are not shared.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = onConnect) { Text("Grant access") }
            }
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
