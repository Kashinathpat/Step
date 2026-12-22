package com.step.ui.walk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.ui.components.DayTile
import com.step.ui.components.RoundIconButton
import com.step.ui.components.RouteView
import com.step.ui.components.SectionCard
import com.step.ui.components.SplitsCard

@Composable
fun ColumnScope.WalkDetailSheet(
    state: WalkDetailState,
    onClose: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    val session = state.session
    val locale = LocalConfiguration.current.locales[0]
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (session == null) "Walk" else "${Formatters.kilometers(session.distanceMeters)} km walk",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                if (session == null) (if (state.loading) "Loading..." else "This walk no longer exists.") else formatWalkDate(session.startMillis, locale = locale),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (session != null) RoundIconButton(Icons.Filled.Delete, "Delete walk", { confirming = true }, size = 40.dp)
            RoundIconButton(Icons.Filled.Close, "Close", onClose, size = 40.dp)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    if (session != null) {
        val summary = session.toSummary()
        Column(
            Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp, top = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PaddedRow {
                RouteView(state.route, Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh))
            }
            PaddedRow {
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DayTile("Duration", Formatters.clock(summary.durationMillis), "", Modifier.weight(1f))
                    DayTile("Avg pace", Formatters.pace(summary.paceMillisPerKm), "/km", Modifier.weight(1f))
                }
            }
            PaddedRow {
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DayTile("Distance", Formatters.kilometers(session.distanceMeters), "km", Modifier.weight(1f))
                    DayTile("Steps", Formatters.steps(session.steps), "", Modifier.weight(1f))
                }
            }
            if (state.splits.isNotEmpty()) SplitsCard(state.splits)
            if (state.speed.size >= 2) SpeedCard(state.speed)
            StrideNote(session.distanceMeters, session.steps, session.calibratedTo)
        }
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
private fun PaddedRow(content: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) { content() }
}

@Composable
private fun StrideNote(distanceMeters: Double, steps: Int, calibratedTo: Float?) {
    SectionCard("Stride") {
        if (steps > 0) {
            Text("Measured stride: %.0f cm".format(distanceMeters / steps * 100), style = MaterialTheme.typography.labelLarge)
        }
        Text(
            if (calibratedTo != null) "Your stride calibration was updated to x%.2f.".format(calibratedTo)
            else "This walk was too short or irregular to adjust your stride calibration.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
