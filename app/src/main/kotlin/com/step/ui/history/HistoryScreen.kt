package com.step.ui.history

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.Period
import com.step.ui.components.SectionCard
import com.step.ui.components.StatTile
import com.step.ui.components.charts.BarChart
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

const val HISTORY_CONTENT_TAG = "history-content"

@Composable
fun HistoryContent(
    state: HistoryState,
    onPeriodChange: (Period) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val swipeThreshold = with(LocalDensity.current) { 80.dp.toPx() }
    Column(
        modifier
            .testTag(HISTORY_CONTENT_TAG)
            .pointerInput(state.range, state.canGoNext) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = {
                        if (total > swipeThreshold) onPrevious()
                        else if (total < -swipeThreshold && state.canGoNext) onNext()
                    },
                    onHorizontalDrag = { _, delta -> total += delta },
                )
            }
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("History", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        PeriodSelector(state.period, onPeriodChange)
        RangeHeader(state, onPrevious, onNext)
        SummaryGrid(state)
        ChartCard(state, onOpenDay)
    }
}

@Composable
private fun PeriodSelector(period: Period, onChange: (Period) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Period.entries.forEachIndexed { index, p ->
            SegmentedButton(
                selected = p == period,
                onClick = { onChange(p) },
                shape = SegmentedButtonDefaults.itemShape(index, Period.entries.size),
            ) { Text(if (p == Period.WEEK) "Week" else "Month") }
        }
    }
}

@Composable
private fun RangeHeader(state: HistoryState, onPrevious: () -> Unit, onNext: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(onClick = onPrevious) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous") }
        Text(rangeLabel(state), style = MaterialTheme.typography.titleLarge)
        IconButton(onClick = onNext, enabled = state.canGoNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next")
        }
    }
}

fun rangeLabel(state: HistoryState, locale: Locale = Locale.getDefault()): String {
    val range = state.range
    return when (state.period) {
        Period.MONTH -> range.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        Period.WEEK -> {
            val start = range.start.format(DateTimeFormatter.ofPattern("d MMM", locale))
            val end = range.end.format(DateTimeFormatter.ofPattern("d MMM", locale))
            "$start - $end"
        }
    }
}

@Composable
private fun SummaryGrid(state: HistoryState) {
    val summary = state.summary ?: return
    val scheme = MaterialTheme.colorScheme
    val best = summary.bestDay
    Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                Icons.Filled.DirectionsWalk, "Total steps", Formatters.steps(summary.totalSteps), "",
                scheme.primaryContainer, scheme.onPrimaryContainer, scheme.primary.copy(alpha = 0.18f),
                Modifier.weight(1f).fillMaxWidth(),
            )
            StatTile(
                Icons.Filled.Equalizer, "Daily average", Formatters.steps(summary.averageSteps), "",
                scheme.secondaryContainer, scheme.onSecondaryContainer, scheme.secondary.copy(alpha = 0.18f),
                Modifier.weight(1f).fillMaxWidth(),
            )
        }
        Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatTile(
                Icons.Filled.EmojiEvents, "Best day", best?.let { Formatters.steps(it.stats.steps) } ?: "-", "",
                scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary.copy(alpha = 0.18f),
                Modifier.weight(1f).fillMaxWidth(),
            )
            StatTile(
                Icons.Filled.CheckCircle, "Goal reached", "${summary.goalDays}/${summary.elapsedDays}", "days",
                scheme.surfaceContainerHigh, scheme.onSurface, scheme.primary.copy(alpha = 0.18f),
                Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ChartCard(state: HistoryState, onOpenDay: (LocalDate) -> Unit) {
    val days = state.days
    var selected by remember(state.range) { mutableStateOf<Int?>(null) }
    val defaultIndex = days.indexOfLast { !it.date.isAfter(state.today) }.takeIf { it >= 0 }
    val pick = selected ?: defaultIndex
    SectionCard("Steps per day") {
        val day = pick?.let { days.getOrNull(it) }
        if (day == null) {
            Text("No data for this period.", style = MaterialTheme.typography.titleMedium)
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text(
                        dayLabel(day.date),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${Formatters.steps(day.stats.steps)} steps - ${Formatters.kilometers(day.stats.distanceMeters)} km",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                TextButton(onClick = { onOpenDay(day.date) }) { Text("Details") }
            }
        }
        BarChart(
            values = days.map { it.stats.steps.toFloat() },
            xLabels = chartLabels(state),
            contentDescription = "Daily steps chart, ${Formatters.steps(days.sumOf { it.stats.steps })} steps in this period",
            modifier = Modifier.fillMaxWidth().height(180.dp),
            selectedIndex = pick,
            onSelect = { selected = it },
            goalLine = state.goal.toFloat(),
        )
    }
}

fun dayLabel(date: LocalDate, locale: Locale = Locale.getDefault()): String =
    date.format(DateTimeFormatter.ofPattern("EEE, d MMM", locale))

fun chartLabels(state: HistoryState, locale: Locale = Locale.getDefault()): List<String> =
    state.days.map { day ->
        when (state.period) {
            Period.WEEK -> day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            Period.MONTH -> {
                val d = day.date.dayOfMonth
                if (d == 1 || d % 5 == 0) d.toString() else ""
            }
        }
    }
