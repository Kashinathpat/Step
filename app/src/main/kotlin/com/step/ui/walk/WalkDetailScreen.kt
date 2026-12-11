package com.step.ui.walk

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.ui.components.SectionCard
import com.step.ui.components.SplitsCard
import com.step.ui.components.StatTile

@Composable
fun WalkDetailContent(
    state: WalkDetailState,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var confirming by remember { mutableStateOf(false) }
    val session = state.session
    LazyColumn(modifier = modifier, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
                    Text(
                        if (session == null) "Walk" else formatWalkDate(session.startMillis),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
                if (session != null) {
                    IconButton(onClick = { confirming = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete walk") }
                }
            }
        }
        if (session == null) {
            item {
                Text(
                    if (state.loading) "Loading..." else "This walk no longer exists.",
                    modifier = Modifier.padding(horizontal = 24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            return@LazyColumn
        }
        item {
            val scheme = MaterialTheme.colorScheme
            val summary = session.toSummary()
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        Icons.Filled.DirectionsWalk, "Distance", Formatters.kilometers(session.distanceMeters), "km",
                        scheme.primaryContainer, scheme.onPrimaryContainer, scheme.primary.copy(alpha = 0.18f),
                        Modifier.weight(1f).fillMaxWidth(),
                    )
                    StatTile(
                        Icons.Filled.Timer, "Time", Formatters.clock(summary.durationMillis), "",
                        scheme.secondaryContainer, scheme.onSecondaryContainer, scheme.secondary.copy(alpha = 0.18f),
                        Modifier.weight(1f).fillMaxWidth(),
                    )
                }
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(
                        Icons.Filled.Speed, "Avg pace", Formatters.pace(summary.paceMillisPerKm), "/km",
                        scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary.copy(alpha = 0.18f),
                        Modifier.weight(1f).fillMaxWidth(),
                    )
                    StatTile(
                        Icons.Filled.DirectionsWalk, "Steps", Formatters.steps(session.steps), "",
                        scheme.surfaceContainerHigh, scheme.onSurface, scheme.primary.copy(alpha = 0.18f),
                        Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
        item { StrideNote(session.distanceMeters, session.steps, session.calibratedTo) }
        item { SplitsCard(state.splits) }
        if (state.speed.size >= 2) item { SpeedCard(state.speed) }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text("Delete this walk?") },
            text = { Text("The route and split times will be removed. Your step counts are not affected.") },
            confirmButton = { TextButton(onClick = { confirming = false; onDelete() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StrideNote(distanceMeters: Double, steps: Int, calibratedTo: Float?) {
    SectionCard("Stride") {
        if (steps > 0) {
            Text(
                "Measured stride: %.0f cm".format(distanceMeters / steps * 100),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Text(
            if (calibratedTo != null) "Your stride calibration was updated to x%.2f.".format(calibratedTo)
            else "This walk was too short or irregular to adjust your stride calibration.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
