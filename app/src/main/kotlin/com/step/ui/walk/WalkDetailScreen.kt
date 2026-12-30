package com.step.ui.walk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.step.data.WalkSessionEntity
import com.step.domain.Formatters
import com.step.ui.components.Metric
import com.step.ui.components.MetricGrid
import com.step.ui.components.RoundIconButton
import com.step.ui.components.RouteView
import com.step.ui.components.SplitsCard

@Composable
fun WalkDetailContent(state: WalkDetailState, onBack: () -> Unit, onDelete: () -> Unit, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val session = state.session
    LazyColumn(modifier, contentPadding = contentPadding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Header(state, onBack, onDelete) }
        if (session == null) return@LazyColumn
        val summary = session.toSummary()
        item {
            Box(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(RoundedCornerShape(32.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) { RouteView(state.route) }
        }
        item { BigDistance(session.distanceMeters, 72, Modifier.padding(horizontal = 20.dp)) }
        item {
            MetricGrid(
                listOf(
                    Metric(Formatters.clock(summary.durationMillis), "duration"),
                    Metric(Formatters.pace(summary.paceMillisPerKm), "moving pace /km"),
                    Metric(Formatters.steps(session.steps), "steps"),
                    Metric(Formatters.steps(state.kcal.toInt()), "calories"),
                ),
                Modifier.padding(horizontal = 16.dp),
            )
        }
        if (state.splits.isNotEmpty()) item { SplitsCard(state.splits) }
        if (state.speed.size >= 2) item { SpeedCard(state.speed) }
        if (session.steps > 0) item { StrideCard(session.distanceMeters / session.steps * 100, strideNote(session)) }
    }
}

private fun strideNote(session: WalkSessionEntity): String =
    if (session.calibratedTo != null) "This walk fine-tuned your all-day distance." else "Not used for your all-day distance. It was too short, or its step length was unlike your other walks."

@Composable
private fun Header(state: WalkDetailState, onBack: () -> Unit, onDelete: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val start = state.session?.startMillis
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Back", onBack, size = 48.dp)
        Column(Modifier.weight(1f)) {
            Text(if (start == null) "Walk" else walkTime(start, "EEE, d MMM", locale = locale), style = MaterialTheme.typography.headlineSmall)
            Text(
                when {
                    start != null -> "Started ${walkTime(start, "HH:mm", locale = locale)}"
                    state.loading -> "Loading\u2026"
                    else -> "This walk no longer exists."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (start != null) RoundIconButton(Icons.Filled.Delete, "Delete walk", onDelete, size = 48.dp)
    }
}
