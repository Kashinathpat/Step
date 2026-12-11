package com.step.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.step.domain.DayStats
import com.step.domain.Formatters
import com.step.domain.Split
import com.step.ui.components.charts.BarChart

@Composable
fun StatGrid(stats: DayStats) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                Icons.Filled.DirectionsWalk, "Distance", Formatters.kilometers(stats.distanceMeters), "km",
                scheme.primaryContainer, scheme.onPrimaryContainer, scheme.primary.copy(alpha = 0.18f),
                Modifier.weight(1f).fillMaxWidth(),
            )
            StatTile(
                Icons.Filled.LocalFireDepartment, "Active calories", stats.activeKcal.toInt().toString(), "kcal",
                scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary.copy(alpha = 0.18f),
                Modifier.weight(1f).fillMaxWidth(),
            )
        }
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                Icons.Filled.Timer, "Active time", Formatters.duration(stats.activeMillis), "",
                scheme.secondaryContainer, scheme.onSecondaryContainer, scheme.secondary.copy(alpha = 0.18f),
                Modifier.weight(1f).fillMaxWidth(),
            )
            StatTile(
                Icons.Filled.Speed, "Avg pace", Formatters.pace(stats.paceMillisPerKm), "/km",
                scheme.surfaceContainerHigh, scheme.onSurface, scheme.primary.copy(alpha = 0.18f),
                Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
fun HourlyCard(hourly: List<Int>, defaultHour: Int?) {
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    val labels = List(24) { if (it % 6 == 0) "%02d".format(it) else "" }
    val pick = selected ?: defaultHour?.coerceIn(0, 23)
    SectionCard("Steps by hour") {
        Text(
            if (pick == null) "Tap a bar for details"
            else "%02d:00 - %s steps".format(pick, Formatters.steps(hourly.getOrElse(pick) { 0 })),
            style = MaterialTheme.typography.titleMedium,
        )
        BarChart(
            values = hourly.map { it.toFloat() },
            xLabels = labels,
            contentDescription = "Hourly steps chart, ${Formatters.steps(hourly.sum())} steps in total",
            modifier = Modifier.fillMaxWidth().height(160.dp).padding(top = 12.dp),
            selectedIndex = pick,
            onSelect = { selected = it },
        )
    }
}

@Composable
fun SplitsCard(splits: List<Split>) {
    SectionCard("Time per km") {
        if (splits.isEmpty()) {
            Text(
                "Walk a full kilometer to see your split times.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@SectionCard
        }
        val fastest = splits.filter { it.complete }.minByOrNull { it.durationMillis }
        val slowestPace = splits.maxOf { it.paceMillisPerKm }.coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            splits.forEach { split ->
                SplitRow(split, isFastest = split == fastest, fraction = split.paceMillisPerKm.toFloat() / slowestPace)
            }
        }
    }
}

@Composable
private fun SplitRow(split: Split, isFastest: Boolean, fraction: Float) {
    val scheme = MaterialTheme.colorScheme
    val label = if (split.complete) "Km ${split.index}" else "${Formatters.kilometers(split.distanceMeters)} km"
    val time = Formatters.clock(split.durationMillis)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.width(76.dp), style = MaterialTheme.typography.labelLarge)
        Box(
            Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(14.dp)).background(scheme.surfaceContainerHighest)
        ) {
            Box(
                Modifier.fillMaxWidth(fraction.coerceIn(0.08f, 1f)).height(28.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (isFastest) scheme.tertiary else scheme.primary)
            )
        }
        Text(
            time,
            Modifier.width(64.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (isFastest) FontWeight.Bold else FontWeight.Normal,
        )
    }
}

@Composable
fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}
