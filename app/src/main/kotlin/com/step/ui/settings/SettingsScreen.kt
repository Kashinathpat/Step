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
import com.step.domain.StrideModel

@Composable
fun SettingsContent(
    profile: Profile,
    onChange: (Profile) -> Unit,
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
private fun Card(title: String, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}
