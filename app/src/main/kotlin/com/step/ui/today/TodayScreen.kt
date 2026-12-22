package com.step.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.step.domain.DayStats
import com.step.domain.Formatters
import com.step.ui.components.HourlyCard
import com.step.ui.components.SplitsCard
import com.step.ui.components.StatTile
import com.step.ui.components.TileColors
import com.step.ui.theme.LobedShape
import com.step.ui.theme.groupedShape
import java.time.LocalDate

@Composable
fun TodayContent(
    state: TodayState,
    permissionGranted: Boolean,
    sensorAvailable: Boolean,
    sensorStalled: Boolean,
    onGrantPermission: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onStartWalk: (() -> Unit)?,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val list = rememberLazyListState()
    val threshold = with(LocalDensity.current) { 24.dp.toPx() }
    val scrolled by remember(threshold) { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > threshold } }
    Box(modifier) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = list,
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding() + if (onStartWalk != null) 76.dp else 0.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!sensorAvailable) {
                item { Notice("This phone has no step counter sensor, so steps cannot be tracked.", null, {}) }
            } else if (!permissionGranted) {
                item { Notice("Allow physical activity access to count your steps.", "Allow", onGrantPermission) }
            } else if (sensorStalled) {
                item { Notice("The step sensor is not responding, so your count is on hold. Step keeps trying.", null, {}) }
            }
            item { GoalHero(state.stats.steps, state.goal, state.loaded, Modifier.padding(horizontal = 16.dp)) }
            item { StatTiles(state.stats, Modifier.padding(horizontal = 16.dp)) }
            if (state.week.isNotEmpty()) item { WeekCard(state.week, state.goal, onOpenDay) }
            item { HourlyCard(state.hourly) }
            if (state.stats.splits.any { it.complete }) item { SplitsCard(state.stats.splits) }
        }
        if (onStartWalk != null) {
            ExtendedFloatingActionButton(
                text = { Text("Start walk", style = MaterialTheme.typography.titleMedium) },
                icon = {
                    Icon(Icons.AutoMirrored.Filled.DirectionsWalk, contentDescription = "Start walk", modifier = Modifier.size(26.dp))
                },
                onClick = onStartWalk,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).height(64.dp),
                expanded = !scrolled,
                shape = RoundedCornerShape(22.dp),
                containerColor = MaterialTheme.colorScheme.tertiary,
                contentColor = MaterialTheme.colorScheme.onTertiary,
            )
        }
    }
}

@Composable
private fun StatTiles(stats: DayStats, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StatTile(
            "${Formatters.kilometers(stats.distanceMeters)} km", "distance", Icons.Filled.LocationOn, LobedShape.COOKIE,
            TileColors(scheme.secondaryContainer, scheme.onSecondaryContainer, scheme.primary, scheme.onPrimary),
            groupedShape(topStart = true, bottomStart = true), Modifier.weight(1f),
        )
        StatTile(
            Formatters.steps(stats.activeKcal.toInt()), "calories", Icons.Filled.LocalFireDepartment, LobedShape.FLOWER,
            TileColors(scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary, scheme.onTertiary),
            groupedShape(), Modifier.weight(1f),
        )
        StatTile(
            Formatters.duration(stats.activeMillis), "active", Icons.Filled.Timer, LobedShape.CLOVER,
            TileColors(scheme.surfaceContainerHigh, scheme.onSurface, scheme.primary, scheme.onPrimary),
            groupedShape(topEnd = true, bottomEnd = true), Modifier.weight(1f),
        )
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
