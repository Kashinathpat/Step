package com.step.ui.history

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.step.domain.Formatters
import com.step.domain.GoalProgress
import com.step.ui.components.HourlyCard
import com.step.ui.components.Metric
import com.step.ui.components.MetricGrid
import com.step.ui.components.RoundIconButton
import com.step.ui.components.SplitsCard
import com.step.ui.components.WavyLine
import com.step.ui.today.TodayState
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun DayDetailContent(
    date: LocalDate,
    isToday: Boolean,
    state: TodayState,
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val stats = state.stats
    LazyColumn(modifier = modifier, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, size = 48.dp)
                Column {
                    Text(if (isToday) "Today" else date.format(DateTimeFormatter.ofPattern("EEEE", locale)), style = MaterialTheme.typography.headlineSmall)
                    Text(
                        date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", locale)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { DayHero(GoalProgress(stats.steps, state.goal)) }
        item {
            MetricGrid(
                listOf(
                    Metric("${Formatters.kilometers(stats.distanceMeters, locale)} km", "distance"),
                    Metric("${Formatters.steps(stats.activeKcal.toInt(), locale)} kcal", "calories"),
                    Metric(Formatters.duration(stats.activeMillis), "active time"),
                    Metric("${Formatters.pace(stats.paceMillisPerKm)} /km", "average pace"),
                ),
                Modifier.padding(horizontal = 16.dp),
            )
        }
        item { HourlyCard(state.hourly) }
        if (stats.splits.any { it.complete }) item { SplitsCard(stats.splits) }
    }
}

@Composable
private fun DayHero(progress: GoalProgress) {
    val scheme = MaterialTheme.colorScheme
    val fill = animateFloatAsState(progress.ratio.toFloat(), MaterialTheme.motionScheme.slowEffectsSpec(), label = "dayProgress")
    val summary = "${Formatters.steps(progress.steps)} of ${Formatters.steps(progress.goal)} steps. ${progress.dayBadge()}"
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = summary },
        shape = RoundedCornerShape(36.dp),
        color = scheme.primaryContainer,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        Formatters.steps(progress.steps),
                        style = MaterialTheme.typography.displayLarge,
                        maxLines = 1,
                        autoSize = TextAutoSize.StepBased(32.sp, 56.sp, 1.sp),
                    )
                    Text("of ${Formatters.steps(progress.goal)} steps", style = MaterialTheme.typography.bodyLarge)
                }
                Surface(
                    shape = CircleShape,
                    color = if (progress.reached) scheme.tertiary else scheme.primary,
                    contentColor = if (progress.reached) scheme.onTertiary else scheme.onPrimary,
                ) {
                    Text(progress.dayBadge(), Modifier.padding(horizontal = 14.dp, vertical = 8.dp), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
            WavyLine({ fill.value })
        }
    }
}
