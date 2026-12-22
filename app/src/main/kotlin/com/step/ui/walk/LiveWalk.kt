package com.step.ui.walk

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.WalkTargets
import com.step.ui.components.HoldButton
import com.step.ui.components.Metric
import com.step.ui.components.MetricGrid
import com.step.ui.components.RouteView
import com.step.ui.components.SplitsCard
import com.step.ui.components.WavyLine
import com.step.ui.components.rememberTick
import com.step.walk.WalkState

private const val SEARCH_HINT_MILLIS = 20_000L

fun LazyListScope.liveWalk(active: WalkState.Active, state: WalkUiState, onTurnOnLocation: () -> Unit) {
    val snapshot = active.snapshot
    item { LiveMap(active) }
    if (!active.locationOn) item { LocationOffBanner(onTurnOnLocation) }
    if (active.locationOn && !active.hasFix && !snapshot.paused && snapshot.elapsedMillis > SEARCH_HINT_MILLIS) {
        item {
            Text(
                "Still searching for GPS. Go outdoors or near a window for a better signal.",
                Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    item { BigDistance(snapshot.distanceMeters, 88, Modifier.padding(horizontal = 16.dp)) }
    item { TargetLine(active, state) }
    item {
        MetricGrid(
            listOf(
                Metric(Formatters.clock(snapshot.elapsedMillis), "time"),
                Metric(snapshot.currentPaceMillisPerKm?.let(Formatters::pace) ?: "\u2013", "pace now /km"),
                Metric(if (snapshot.averagePaceMillisPerKm > 0) Formatters.pace(snapshot.averagePaceMillisPerKm) else "\u2013", "average /km"),
                Metric(Formatters.steps(active.steps), "steps"),
            ),
            Modifier.padding(horizontal = 16.dp),
        )
    }
    if (snapshot.splits.isNotEmpty()) item { SplitsCard(snapshot.splits) }
    if (snapshot.speedProfile.size >= 2) item { SpeedCard(snapshot.speedProfile) }
}

@Composable
private fun LiveMap(active: WalkState.Active) {
    val snapshot = active.snapshot
    Box(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp)
            .fillMaxWidth()
            .height(236.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        RouteView(snapshot.route, live = !snapshot.paused, topInset = true)
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            when {
                active.autoPaused -> StatusPill("Auto-paused", PillTone.QUIET)
                snapshot.paused -> StatusPill("Paused", PillTone.QUIET)
                !active.locationOn -> StatusPill("GPS off", PillTone.WARNING)
                active.hasFix -> StatusPill("Walking", PillTone.ACTIVE, pulsing = true)
                else -> StatusPill("Searching GPS", PillTone.QUIET, pulsing = true)
            }
            snapshot.accuracyMeters?.let { StatusPill("GPS \u00B1$it m", PillTone.QUIET) }
        }
    }
}

@Composable
private fun TargetLine(active: WalkState.Active, state: WalkUiState) {
    val snapshot = active.snapshot
    val target = WalkTargets.progress(active.target, state.goal, snapshot.elapsedMillis, snapshot.distanceMeters)
    val fill = animateFloatAsState(target.fraction, MaterialTheme.motionScheme.slowEffectsSpec(), label = "target")
    Column(Modifier.padding(horizontal = 28.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        WavyLine({ fill.value }, background = MaterialTheme.colorScheme.background, moving = !snapshot.paused)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(target.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(target.status, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
fun LiveControls(paused: Boolean, onPause: () -> Unit, onResume: () -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val tick = rememberTick()
    val corner by animateDpAsState(if (paused) 22.dp else 32.dp, motion.fastSpatialSpec(), label = "pauseCorner")
    val weight by animateFloatAsState(if (paused) 1.15f else 1f, motion.defaultSpatialSpec(), label = "pauseWeight")
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            onClick = { tick(); if (paused) onResume() else onPause() },
            modifier = Modifier.weight(weight).height(64.dp),
            shape = RoundedCornerShape(corner.coerceAtLeast(0.dp)),
            color = scheme.primary,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(24.dp))
                Text(if (paused) "Resume" else "Pause", style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
        }
        HoldButton("Hold to finish", onStop, Modifier.weight(1.15f), icon = Icons.Filled.Stop)
    }
}

@Composable
private fun LocationOffBanner(onTurnOn: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = MaterialTheme.shapes.large, color = scheme.errorContainer) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Location is off. Distance and pace stop updating until you turn it back on.",
                Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = onTurnOn) { Text("Turn on", color = scheme.onErrorContainer, fontWeight = FontWeight.Bold) }
        }
    }
}
