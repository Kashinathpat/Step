package com.step.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.step.domain.Profile
import com.step.ui.settings.ProfileForm

@Composable
fun OnboardingContent(
    page: Int,
    permissionGranted: Boolean,
    profile: Profile,
    onRequestPermission: () -> Unit,
    onProfileChange: (Profile) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(24.dp))
        if (page == 0) {
            Text("Welcome to Step", style = MaterialTheme.typography.displayMedium)
            Text(
                "Count steps, distance, calories and the time for every kilometer. " +
                    "Step uses your phone's built-in step counter, so it keeps counting even when the app is closed.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(8.dp))
            if (permissionGranted) {
                Text("Activity access granted.", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            } else {
                Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) { Text("Allow activity access") }
            }
            Button(onClick = onNext, enabled = permissionGranted, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
            if (!permissionGranted) {
                TextButton(onClick = onNext, modifier = Modifier.fillMaxWidth()) { Text("Skip for now") }
            }
        } else {
            Text("About you", style = MaterialTheme.typography.displaySmall)
            Text(
                "Height and weight make distance and calories more accurate. You can change them later.",
                style = MaterialTheme.typography.bodyLarge,
            )
            ProfileForm(profile, onProfileChange)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onBack, modifier = Modifier.weight(1f)) { Text("Back") }
                Button(onClick = onFinish, modifier = Modifier.weight(1f)) { Text("Start") }
            }
        }
    }
}
