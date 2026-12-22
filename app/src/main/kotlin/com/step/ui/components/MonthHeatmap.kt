package com.step.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.step.domain.DayTotal
import com.step.domain.Formatters
import com.step.domain.MonthGrid
import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MonthHeatmap(
    days: List<DayTotal>,
    goal: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    firstDayOfWeek: DayOfWeek,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tick = rememberTick()
    val blanks = days.firstOrNull()?.let { MonthGrid.leadingBlanks(it.date, firstDayOfWeek) } ?: 0
    val cells: List<Int?> = List(blanks) { null } + days.indices.toList()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MonthGrid.weekdayInitials(firstDayOfWeek, locale).forEach {
                Text(
                    it,
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (slot in 0 until 7) {
                    val index = week.getOrNull(slot)
                    if (index == null) {
                        Box(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val day = days[index]
                        val alpha = MonthGrid.heatAlpha(day.stats.steps, goal)
                        val met = alpha == 1f
                        val fill = when {
                            alpha == null -> scheme.surfaceContainerHigh
                            met -> scheme.primary
                            else -> scheme.primary.copy(alpha = alpha).compositeOver(scheme.surfaceContainerHigh)
                        }
                        val scale by animateFloatAsState(if (index == selected) 1.08f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "cell")
                        Surface(
                            onClick = { tick(); onSelect(index) },
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .graphicsLayer { scaleX = scale; scaleY = scale }
                                .semantics {
                                    contentDescription = "${day.date.format(DateTimeFormatter.ofPattern("MMM d", locale))}, ${Formatters.steps(day.stats.steps)} steps"
                                },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
                            color = fill,
                            contentColor = if (met) scheme.onPrimary else scheme.onSurface,
                            border = BorderStroke(1.5.dp, if (index == selected) scheme.onSurface else Color.Transparent),
                        ) {
                            Box(Modifier.padding(1.dp), contentAlignment = Alignment.Center) {
                                Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
