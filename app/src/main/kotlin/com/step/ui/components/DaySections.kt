package com.step.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.domain.peakIndex
import com.step.ui.theme.card

@Composable
fun HourlyCard(hourly: List<Int>) {
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val peak = hourly.peakIndex()
    val pick = if (peak == null) null else selected.takeIf { it in hourly.indices } ?: peak
    SectionCard(
        "Steps by hour",
        caption = if (pick == null) "No steps yet" else HourlyMath.callout(pick, hourly[pick]),
        captionColor = MaterialTheme.colorScheme.primary,
    ) {
        HourlyBars(hourly, pick, onSelect = { selected = it })
    }
}

@Composable
fun CardSurface(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = color,
        contentColor = contentColorFor(color),
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun SectionCard(
    title: String,
    caption: String? = null,
    captionColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    CardSurface {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (caption != null) Text(caption, style = MaterialTheme.typography.labelMedium, color = captionColor)
            trailing?.invoke()
        }
        content()
    }
}

@Composable
fun DayTile(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    MorphCard(modifier = modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value $unit".trim() }) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium)
            if (unit.isNotEmpty()) {
                Text(unit, Modifier.padding(bottom = 3.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
