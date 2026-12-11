package com.step.ui.walk

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.SpeedPoint
import com.step.ui.components.AnimatedCount
import com.step.ui.components.SectionCard
import com.step.ui.components.SplitsCard
import com.step.ui.components.StatTile
import com.step.ui.components.charts.LineChart
import com.step.walk.WalkState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WalkContent(
    state: WalkUiState,
    locationGranted: Boolean,
    onRequestLocation: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenWalk: (Long) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                "Walk",
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
        }
        val active = state.active
        if (active != null) {
            activeItems(active, onStop)
        } else {
            item { StartCard(state, locationGranted, onRequestLocation, onStart) }
            if (state.recent.isNotEmpty()) {
                item {
                    Text(
                        "Recent walks",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                }
                items(state.recent.size) { index -> WalkRow(state.recent[index], onOpenWalk) }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.activeItems(active: WalkState.Active, onStop: () -> Unit) {
    val snapshot = active.snapshot
    item {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!active.hasFix) {
                Text(
                    "Waiting for a GPS signal. Step outside for the best accuracy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedCount(
                Formatters.kilometers(snapshot.distanceMeters),
                MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
            )
            Text("kilometers", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    item {
        val scheme = MaterialTheme.colorScheme
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Filled.Timer, "Time", Formatters.clock(snapshot.elapsedMillis), "",
                    scheme.primaryContainer, scheme.onPrimaryContainer, scheme.primary.copy(alpha = 0.18f),
                    Modifier.weight(1f).fillMaxWidth(),
                )
                StatTile(
                    Icons.Filled.Speed, "Pace", snapshot.currentPaceMillisPerKm?.let(Formatters::pace) ?: "--:--", "/km",
                    scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary.copy(alpha = 0.18f),
                    Modifier.weight(1f).fillMaxWidth(),
                )
            }
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    Icons.Filled.Speed, "Avg pace", Formatters.pace(snapshot.averagePaceMillisPerKm), "/km",
                    scheme.secondaryContainer, scheme.onSecondaryContainer, scheme.secondary.copy(alpha = 0.18f),
                    Modifier.weight(1f).fillMaxWidth(),
                )
                StatTile(
                    Icons.Filled.DirectionsWalk, "Steps", Formatters.steps(active.steps), "",
                    scheme.surfaceContainerHigh, scheme.onSurface, scheme.primary.copy(alpha = 0.18f),
                    Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }
    }
    item { SplitsCard(snapshot.splits) }
    if (snapshot.speedProfile.size >= 2) item { SpeedCard(snapshot.speedProfile) }
    item {
        Button(
            onClick = onStop,
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(64.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
            ),
        ) {
            Icon(Icons.Filled.Stop, contentDescription = null)
            Text("Stop and save", Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun StartCard(state: WalkUiState, locationGranted: Boolean, onRequestLocation: () -> Unit, onStart: () -> Unit) {
    SectionCard("Track a walk with GPS") {
        Text(
            "Get exact distance and a time for every kilometer. Each walk also fine tunes your step length, " +
                "so the all-day distance gets more accurate.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.manualStride) {
            Text("Using your custom stride, so walks will not change it.", style = MaterialTheme.typography.labelLarge)
        } else {
            Text(
                "Stride calibration x%.2f - %s".format(state.calibration, calibrationHeadline(state.calibrationInfo)),
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                calibrationDetail(state.calibrationInfo),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (locationGranted) {
            Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Start walk") }
        } else {
            Button(onClick = onRequestLocation, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Allow location") }
        }
    }
}

@Composable
fun SpeedCard(profile: List<SpeedPoint>) {
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val pick = selected ?: profile.lastIndex
    val point = profile.getOrNull(pick)
    SectionCard("Speed") {
        Text(
            if (point == null) "" else "%s km - %.1f km/h".format(Formatters.kilometers(point.distanceMeters), point.speedKmh),
            style = MaterialTheme.typography.titleMedium,
        )
        LineChart(
            values = profile.map { it.speedKmh.toFloat() },
            xLabels = speedLabels(profile),
            contentDescription = "Speed over distance chart",
            modifier = Modifier.fillMaxWidth().height(160.dp),
            selectedIndex = pick,
            onSelect = { selected = it },
        )
    }
}

fun speedLabels(profile: List<SpeedPoint>): List<String> = profile.mapIndexed { i, p ->
    when (i) {
        0, profile.lastIndex -> Formatters.kilometers(p.distanceMeters)
        profile.size / 2 -> Formatters.kilometers(p.distanceMeters)
        else -> ""
    }
}

@Composable
private fun WalkRow(walk: WalkSummary, onOpen: (Long) -> Unit) {
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable { onOpen(walk.id) },
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(formatWalkDate(walk.startMillis), style = MaterialTheme.typography.titleMedium)
                Text(
                    "${Formatters.clock(walk.durationMillis)}  |  ${Formatters.pace(walk.paceMillisPerKm)} /km",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "${Formatters.kilometers(walk.distanceMeters)} km",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

fun formatWalkDate(millis: Long, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("EEE, d MMM  HH:mm", locale))
