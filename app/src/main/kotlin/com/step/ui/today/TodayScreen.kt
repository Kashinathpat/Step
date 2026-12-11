package com.step.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.domain.DayStats
import com.step.domain.Formatters
import com.step.ui.components.HourlyCard
import com.step.ui.components.MorphCard
import com.step.ui.components.SplitsCard
import com.step.ui.components.rememberTick
import java.time.LocalDate

@Composable
fun TodayContent(
    state: TodayState,
    date: LocalDate,
    nowHour: Int,
    permissionGranted: Boolean,
    sensorAvailable: Boolean,
    onGrantPermission: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    var hintVisible by rememberSaveable { mutableStateOf(false) }
    var lens by rememberSaveable { mutableStateOf<Lens?>(null) }
    LazyColumn(
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!sensorAvailable) {
            item { Notice("This phone has no step counter sensor, so steps cannot be tracked.", null, {}) }
        } else if (!permissionGranted) {
            item { Notice("Allow physical activity access to count your steps.", "Allow", onGrantPermission) }
        }
        item {
            LiquidHero(
                steps = state.stats.steps,
                goal = state.goal,
                date = date,
                hintVisible = hintVisible,
                onToggleHint = { hintVisible = !hintVisible },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                BentoGrid(state.stats, lens) { picked -> lens = if (lens == picked) null else picked }
                LensDrawer(lens, state) { lens = null }
            }
        }
        item { HourlyCard(state.hourly, nowHour) }
        item { SplitsCard(state.stats.splits) }
    }
}

@Composable
private fun BentoGrid(stats: DayStats, lens: Lens?, onLens: (Lens) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BentoTile(
                "Distance", Formatters.kilometers(stats.distanceMeters), "km", Icons.Filled.DirectionsWalk,
                scheme.primaryContainer, scheme.onPrimaryContainer, lens == Lens.DISTANCE, { onLens(Lens.DISTANCE) }, Modifier.weight(1f),
            )
            BentoTile(
                "Active calories", stats.activeKcal.toInt().toString(), "kcal", Icons.Filled.LocalFireDepartment,
                scheme.tertiaryContainer, scheme.onTertiaryContainer, lens == Lens.CALORIES, { onLens(Lens.CALORIES) }, Modifier.weight(1f),
            )
        }
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BentoTile(
                "Active time", Formatters.duration(stats.activeMillis), "", Icons.Filled.Timer,
                scheme.secondaryContainer, scheme.onSecondaryContainer, lens == Lens.ACTIVE, { onLens(Lens.ACTIVE) }, Modifier.weight(1f),
            )
            BentoTile(
                "Avg pace", Formatters.pace(stats.paceMillisPerKm), "/km", Icons.Filled.Speed,
                scheme.surfaceContainer, scheme.onSurface, lens == Lens.PACE, { onLens(Lens.PACE) }, Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun BentoTile(
    label: String,
    value: String,
    unit: String,
    icon: ImageVector,
    chipContainer: Color,
    chipContent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val tick = rememberTick()
    MorphCard(
        modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value $unit".trim() },
        onClick = { tick(); onClick() },
        selected = selected,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(
                Modifier.size(30.dp).background(chipContainer, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = chipContent, modifier = Modifier.size(17.dp))
            }
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            if (unit.isNotEmpty()) {
                Text(unit, Modifier.padding(bottom = 3.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LensDrawer(lens: Lens?, state: TodayState, onClose: () -> Unit) {
    var last by remember { mutableStateOf(Lens.DISTANCE) }
    if (lens != null) last = lens
    val scheme = MaterialTheme.colorScheme
    AnimatedVisibility(
        visible = lens != null,
        enter = expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(),
        exit = shrinkVertically(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeOut(),
    ) {
        val copy = Insights.lens(last, state)
        Surface(
            Modifier.padding(top = 10.dp).fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = scheme.surfaceContainerLowest,
            border = BorderStroke(1.5.dp, scheme.primary),
        ) {
            Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(copy.title, style = MaterialTheme.typography.labelLarge, color = scheme.primary)
                    Text(copy.body, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                }
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = "Close insight", modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

@Composable
private fun Notice(text: String, action: String?, onAction: () -> Unit) {
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.errorContainer,
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            if (action != null) Button(onClick = onAction) { Text(action) }
        }
    }
}
