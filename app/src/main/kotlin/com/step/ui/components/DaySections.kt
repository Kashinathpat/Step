package com.step.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.step.domain.DayStats
import com.step.domain.Formatters
import com.step.ui.theme.card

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
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val pick = (if (selected >= 0) selected else defaultHour ?: EqualizerMath.peakIndex(hourly) ?: 0).coerceIn(0, hourly.lastIndex)
    SectionCard(
        title = "Steps by hour",
        trailing = {
            Text(
                "Scrub",
                modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 9.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    ) {
        Text(
            EqualizerMath.callout(pick, hourly.getOrElse(pick) { 0 }),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
        )
        HourlyEqualizer(hourly, pick, onSelect = { selected = it }, modifier = Modifier.fillMaxWidth())
        HourAxisLabels()
    }
}

@Composable
fun SectionCard(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.card,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (subtitle != null) {
                        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                trailing?.invoke()
            }
            content()
        }
    }
}
