package com.step.ui.walk

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.TrackPoint
import com.step.domain.WalkTarget
import com.step.domain.WalkTargets
import com.step.ui.components.CardSurface
import com.step.ui.components.FitText
import com.step.ui.components.RouteThumbnail
import com.step.ui.components.rememberTick
import com.step.ui.theme.card
import com.step.ui.theme.groupedShape
import com.step.walk.LocationReadiness

class WalkActions(
    val onPrimary: () -> Unit,
    val onTarget: (WalkTarget) -> Unit,
    val onTurnOnLocation: () -> Unit,
    val onPause: () -> Unit,
    val onResume: () -> Unit,
    val onStop: () -> Unit,
    val onOpenWalk: (Long) -> Unit,
)

@Composable
fun WalkContent(
    state: WalkUiState,
    readiness: LocationReadiness,
    actions: WalkActions,
    loadRoute: suspend (Long) -> List<TrackPoint>,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val active = state.active
    Column(modifier) {
        LazyColumn(Modifier.weight(1f), contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (active != null) {
                liveWalk(active, state, actions.onTurnOnLocation)
            } else {
                item { StartCard(state, readiness, actions) }
                item {
                    StrideCard(
                        state.strideCm,
                        if (state.manualStride) "Your own setting, so walks do not change it." else calibrationSource(state.calibrationInfo),
                        state.calibrationInfo.confidence.takeUnless { state.manualStride },
                    )
                }
                item { RecentHeading(state.recent) }
                if (state.recent.isEmpty()) {
                    item {
                        CardSurface {
                            Column {
                                Text("No walks yet", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Tracked walks show up here with their route.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.recent.forEachIndexed { index, walk ->
                            key(walk.id) { WalkRow(walk, index == 0, index == state.recent.lastIndex, loadRoute, actions.onOpenWalk) }
                        }
                    }
                }
            }
        }
        if (active != null) LiveControls(active.snapshot.paused, actions.onPause, actions.onResume, actions.onStop)
    }
}

private data class StartEntry(val pill: String, val button: String, val hint: String?)

private fun LocationReadiness.entry() = when (this) {
    LocationReadiness.READY -> StartEntry("GPS ready", "Start walk", null)
    LocationReadiness.NEEDS_PERMISSION -> StartEntry("Location needed", "Allow location", "Step uses GPS to measure your walk. Nothing leaves your phone.")
    LocationReadiness.NEEDS_PRECISE -> StartEntry(
        "Precise location needed", "Allow precise location",
        "Step needs exact GPS location. Choose Precise, or switch it on in the app's location settings.",
    )
    LocationReadiness.PERMISSION_BLOCKED -> StartEntry(
        "Location blocked", "Open app settings", "Location is turned off for Step. Allow it in the app settings to track walks.",
    )
    LocationReadiness.SERVICES_OFF -> StartEntry("Location is off", "Start walk", "Location is off on your phone. You will be asked to turn it on.")
    LocationReadiness.NO_GPS -> StartEntry("No GPS", "GPS not available", "This phone has no GPS, so walks cannot be tracked.")
}

@Composable
private fun StartCard(state: WalkUiState, readiness: LocationReadiness, actions: WalkActions) {
    val scheme = MaterialTheme.colorScheme
    val entry = readiness.entry()
    val ready = readiness == LocationReadiness.READY
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(40.dp),
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            StatusPill(entry.pill, if (ready) PillTone.ACTIVE else PillTone.WARNING, pulsing = ready)
            Text("How far today?", style = MaterialTheme.typography.headlineMedium)
            TargetGrid(state, actions.onTarget)
            entry.hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Button(onClick = actions.onPrimary, enabled = readiness != LocationReadiness.NO_GPS, modifier = Modifier.fillMaxWidth().height(72.dp)) {
                if (entry.button == "Start walk") {
                    Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = null, modifier = Modifier.padding(end = 10.dp).size(24.dp))
                }
                Text(entry.button, style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun TargetGrid(state: WalkUiState, onTarget: (WalkTarget) -> Unit) {
    val targets = WalkTarget.entries.filter { it.orNoneIfMet(state.goal) == it }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        targets.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { target ->
                    TargetChip(
                        WalkTargets.title(target), WalkTargets.estimate(target, state.goal, state.usualPace),
                        target == state.target, Modifier.weight(1f),
                    ) { onTarget(target) }
                }
            }
        }
    }
}

@Composable
private fun TargetChip(title: String, estimate: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val tick = rememberTick()
    val corner by animateDpAsState(if (selected) 32.dp else 16.dp, motion.fastSpatialSpec(), label = "chipCorner")
    val container by animateColorAsState(if (selected) scheme.primary else scheme.background, motion.defaultEffectsSpec(), label = "chip")
    val content = if (selected) scheme.onPrimary else scheme.onSurface
    Column(
        modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(corner.coerceAtLeast(0.dp)))
            .background(container)
            .selectable(selected, role = Role.RadioButton) { tick(); onClick() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        FitText(title, MaterialTheme.typography.titleMedium, color = content)
        FitText(estimate, MaterialTheme.typography.bodySmall, color = content)
    }
}

@Composable
private fun RecentHeading(walks: List<WalkSummary>) {
    val locale = LocalConfiguration.current.locales[0]
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Text("Recent walks", style = MaterialTheme.typography.titleLarge)
        if (walks.isNotEmpty()) {
            Text(
                "${walks.size} tracked, ${Formatters.kilometers(walks.sumOf { it.distanceMeters }, locale)} km",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WalkRow(walk: WalkSummary, first: Boolean, last: Boolean, loadRoute: suspend (Long) -> List<TrackPoint>, onOpen: (Long) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    val tick = rememberTick()
    val route by produceState(emptyList<TrackPoint>(), walk.id) { value = loadRoute(walk.id) }
    val date = walkTime(walk.startMillis, "EEE, d MMM, HH:mm", locale = locale)
    val distance = "${Formatters.kilometers(walk.distanceMeters, locale)} km"
    val shape = groupedShape(first, first, last, last)
    Surface(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(shape)
            .clickable(role = Role.Button) { tick(); onOpen(walk.id) }
            .semantics(mergeDescendants = true) { contentDescription = "Walk on $date, $distance" },
        shape = shape,
        color = scheme.card,
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 18.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(72.dp, 56.dp).background(scheme.secondaryContainer, RoundedCornerShape(18.dp))) {
                RouteThumbnail(route, Modifier.matchParentSize())
            }
            Column(Modifier.weight(1f)) {
                FitText(date, MaterialTheme.typography.titleSmall)
                Text(
                    "${Formatters.clock(walk.durationMillis)} \u00B7 ${Formatters.pace(walk.paceMillisPerKm)} /km",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            Text(distance, style = MaterialTheme.typography.titleLarge, color = scheme.primary)
        }
    }
}
