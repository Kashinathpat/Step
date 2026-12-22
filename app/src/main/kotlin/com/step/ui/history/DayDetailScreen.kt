package com.step.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.GoalProgress
import com.step.ui.components.DayTile
import com.step.ui.components.HourlyCard
import com.step.ui.components.RoundIconButton
import com.step.ui.components.SplitsCard
import com.step.ui.today.TodayState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun DayDetailContent(
    date: LocalDate,
    state: TodayState,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val stats = state.stats
    val progress = GoalProgress(stats.steps, state.goal)
    val scheme = MaterialTheme.colorScheme
    LazyColumn(
        modifier = modifier,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, size = 40.dp)
                Column {
                    Text(
                        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)),
                        style = MaterialTheme.typography.labelMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${Formatters.steps(stats.steps)} steps", style = MaterialTheme.typography.headlineMedium)
                        Surface(
                            shape = CircleShape,
                            color = if (progress.reached) scheme.tertiaryContainer else scheme.surfaceContainerHigh,
                            contentColor = if (progress.reached) scheme.onTertiaryContainer else scheme.onSurfaceVariant,
                        ) {
                            Text(
                                progress.dayBadge(),
                                Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DayTile("Distance", Formatters.kilometers(stats.distanceMeters), "km", Modifier.weight(1f))
                    DayTile("Calories", stats.activeKcal.toInt().toString(), "kcal", Modifier.weight(1f))
                }
                Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DayTile("Active time", Formatters.duration(stats.activeMillis), "", Modifier.weight(1f))
                    DayTile("Avg pace", Formatters.pace(stats.paceMillisPerKm), "/km", Modifier.weight(1f))
                }
            }
        }
        item { HourlyCard(state.hourly, defaultHour = state.hourly.indices.maxByOrNull { state.hourly[it] }?.takeIf { state.hourly[it] > 0 }) }
        item { SplitsCard(stats.splits) }
    }
}
