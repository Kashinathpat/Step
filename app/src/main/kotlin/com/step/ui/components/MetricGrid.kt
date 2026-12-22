package com.step.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.ui.theme.card
import com.step.ui.theme.groupedShape

data class Metric(val value: String, val below: String, val above: String? = null)

@Composable
fun MetricGrid(metrics: List<Metric>, modifier: Modifier = Modifier) {
    val rows = metrics.chunked(2)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        rows.forEachIndexed { index, row ->
            val first = index == 0
            val last = index == rows.lastIndex
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                MetricTile(row[0], groupedShape(topStart = first, bottomStart = last), Modifier.weight(1f))
                if (row.size > 1) MetricTile(row[1], groupedShape(topEnd = first, bottomEnd = last), Modifier.weight(1f))
                else Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MetricTile(metric: Metric, shape: Shape, modifier: Modifier) {
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(modifier.semantics(mergeDescendants = true) { }, shape = shape, color = MaterialTheme.colorScheme.card) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            if (metric.above != null) Text(metric.above, style = MaterialTheme.typography.bodySmall, color = quiet)
            FitText(metric.value, MaterialTheme.typography.headlineMedium)
            FitText(metric.below, MaterialTheme.typography.bodySmall, color = quiet)
        }
    }
}
