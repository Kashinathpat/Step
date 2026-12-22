package com.step.ui.walk

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.step.domain.Formatters
import com.step.domain.SpeedPoint
import com.step.ui.components.AnimatedCount
import com.step.ui.components.DayTile
import com.step.ui.components.HoldButton
import com.step.ui.components.MorphCard
import com.step.ui.components.RadarBackground
import com.step.ui.components.RouteView
import com.step.ui.components.SectionCard
import com.step.ui.components.SplitsCard
import com.step.ui.components.charts.LineChart
import com.step.ui.shell.PulseDot
import com.step.ui.theme.card
import com.step.walk.LocationReadiness
import com.step.walk.WalkState
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun WalkContent(
    state: WalkUiState,
    readiness: LocationReadiness,
    onPrimary: () -> Unit,
    onTurnOnLocation: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onOpenWalk: (Long) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val active = state.active
        if (active != null) {
            cockpit(active, state, onTurnOnLocation, onPause, onResume, onStop)
        } else {
            item { IdleCard(state, readiness, onPrimary) }
            if (state.recent.isNotEmpty()) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Recent walks", style = MaterialTheme.typography.titleMedium)
                        Text("Tap for route", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(state.recent.size) { index -> WalkRow(state.recent[index], onOpenWalk) }
            }
        }
    }
}

@Composable
private fun IdleCard(state: WalkUiState, readiness: LocationReadiness, onPrimary: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val entry = readiness.entry()
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.card,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Box {
            RadarBackground(Modifier.matchParentSize().alpha(0.32f))
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(entry.pill, pulsing = readiness == LocationReadiness.READY, warn = entry.warn)
                    Text(
                        if (state.manualStride) "Custom stride" else "Stride x%.2f".format(state.calibration),
                        Modifier.clip(CircleShape).background(scheme.primary.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.primary,
                    )
                }
                Text("Track a walk with GPS", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Get exact distance and a time for every kilometer. Each walk also fine tunes your step length, " +
                        "so the all-day distance gets more accurate.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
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
                        color = scheme.onSurfaceVariant,
                    )
                }
                entry.hint?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = scheme.error) }
                Button(
                    onClick = onPrimary,
                    enabled = readiness != LocationReadiness.NO_GPS,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(entry.button, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

private data class IdleEntry(val pill: String, val button: String, val hint: String?, val warn: Boolean)

private fun LocationReadiness.entry() = when (this) {
    LocationReadiness.READY -> IdleEntry("GPS Ready", "Start walk", null, false)
    LocationReadiness.NEEDS_PERMISSION -> IdleEntry("Location needed", "Allow location", null, false)
    LocationReadiness.NEEDS_PRECISE -> IdleEntry(
        "Precise location needed", "Allow precise location",
        "Step needs exact GPS location. Choose Precise, or switch it on in the app's location settings.", true,
    )
    LocationReadiness.PERMISSION_BLOCKED -> IdleEntry(
        "Location blocked", "Open app settings", "Location is turned off for Step. Allow it in the app settings to track walks.", true,
    )
    LocationReadiness.SERVICES_OFF -> IdleEntry("Location is off", "Start walk", "Location is off on your phone. You will be asked to turn it on.", true)
    LocationReadiness.NO_GPS -> IdleEntry("No GPS", "GPS not available", "This phone has no GPS, so walks cannot be tracked.", true)
}

@Composable
private fun StatusPill(text: String, pulsing: Boolean, warn: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.clip(CircleShape).background(if (warn) scheme.errorContainer else scheme.background).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pulsing) PulseDot(scheme.primary)
        Text(text, style = MaterialTheme.typography.labelSmall, color = if (warn) scheme.onErrorContainer else scheme.onSurface)
    }
}

private fun LazyListScope.cockpit(
    active: WalkState.Active,
    state: WalkUiState,
    onTurnOnLocation: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
) {
    val snapshot = active.snapshot
    item { RouteCard(active, state.calibration) }
    if (!active.locationOn) item { LocationOffBanner(onTurnOnLocation) }
    if (active.locationOn && !active.hasFix && !snapshot.paused && snapshot.elapsedMillis > SEARCH_HINT_MILLIS) {
        item {
            Text(
                "Still searching for GPS. Go outdoors or near a window for a better signal.",
                Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    item {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DayTile("Time", Formatters.clock(snapshot.elapsedMillis), "", Modifier.weight(1f))
                DayTile("Pace", snapshot.currentPaceMillisPerKm?.let(Formatters::pace) ?: "--:--", "/km", Modifier.weight(1f))
            }
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DayTile("Avg pace", Formatters.pace(snapshot.averagePaceMillisPerKm), "/km", Modifier.weight(1f))
                DayTile("Steps", Formatters.steps(active.steps), "", Modifier.weight(1f))
            }
        }
    }
    if (snapshot.speedProfile.size >= 2) item { SpeedCard(snapshot.speedProfile) }
    item { SplitsCard(snapshot.splits) }
    item {
        Row(
            Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Surface(
                onClick = if (snapshot.paused) onResume else onPause,
                modifier = Modifier.weight(2f).height(52.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (snapshot.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(if (snapshot.paused) "Resume" else "Pause", style = MaterialTheme.typography.labelLarge)
                }
            }
            HoldButton("Hold to stop and save", onStop, Modifier.weight(3f), icon = Icons.Filled.Stop)
        }
    }
}

@Composable
private fun RouteCard(active: WalkState.Active, calibration: Float) {
    val scheme = MaterialTheme.colorScheme
    val snapshot = active.snapshot
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = scheme.card,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(158.dp).background(scheme.surfaceContainer)) {
                RouteView(snapshot.route, live = !snapshot.paused)
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    when {
                        snapshot.paused -> Chip("PAUSED", pulsing = false)
                        !active.locationOn -> Chip("GPS OFF", pulsing = false, warn = true)
                        active.hasFix -> Chip("LIVE GPS", pulsing = true)
                        else -> Chip("SEARCHING GPS", pulsing = true)
                    }
                    snapshot.accuracyMeters?.let { Chip("±${it}m", pulsing = false) }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    AnimatedCount(Formatters.kilometers(snapshot.distanceMeters), MaterialTheme.typography.displayLarge.copy(fontSize = 46.sp, lineHeight = 48.sp))
                    Text("kilometers", Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                }
                Text("x%.2f".format(calibration), Modifier.padding(bottom = 6.dp), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Chip(text: String, pulsing: Boolean, warn: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.clip(CircleShape).background(if (warn) scheme.errorContainer else scheme.card.copy(alpha = 0.86f)).padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (pulsing) PulseDot(scheme.primary)
        Text(text, style = MaterialTheme.typography.labelSmall, color = if (warn) scheme.onErrorContainer else scheme.onSurface)
    }
}

@Composable
private fun LocationOffBanner(onTurnOn: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = scheme.errorContainer) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Location is off. Distance and pace stop updating until you turn it back on.",
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = scheme.onErrorContainer,
            )
            TextButton(onClick = onTurnOn) { Text("Turn on", color = scheme.onErrorContainer, fontWeight = FontWeight.ExtraBold) }
        }
    }
}

@Composable
fun SpeedCard(profile: List<SpeedPoint>) {
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val pick = if (selected in profile.indices) selected else profile.lastIndex
    val point = profile.getOrNull(pick)
    SectionCard("Speed", subtitle = "km/h by kilometer") {
        Text(
            if (point == null) "" else "%s km · %.1f km/h".format(Formatters.kilometers(point.distanceMeters), point.speedKmh),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        LineChart(
            values = profile.map { it.speedKmh.toFloat() },
            xLabels = speedLabels(profile),
            contentDescription = "Speed over distance chart",
            modifier = Modifier.fillMaxWidth().height(120.dp),
            selectedIndex = pick,
            onSelect = { selected = it },
        )
    }
}

fun speedLabels(profile: List<SpeedPoint>): List<String> = profile.mapIndexed { i, p ->
    when (i) {
        0, profile.lastIndex, profile.size / 2 -> Formatters.kilometers(p.distanceMeters)
        else -> ""
    }
}

@Composable
private fun WalkRow(walk: WalkSummary, onOpen: (Long) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    MorphCard(
        modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "Walk ${Formatters.kilometers(walk.distanceMeters)} km"
        },
        onClick = { onOpen(walk.id) },
        restRadius = 28.dp,
        pressedRadius = 20.dp,
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(formatWalkDate(walk.startMillis, locale = locale), style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text(
                    "${Formatters.clock(walk.durationMillis)} · ${Formatters.pace(walk.paceMillisPerKm)} /km",
                    style = MaterialTheme.typography.labelMedium,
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
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("EEE, d MMM · HH:mm", locale))

private const val SEARCH_HINT_MILLIS = 20_000L
