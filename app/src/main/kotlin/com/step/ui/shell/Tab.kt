package com.step.ui.shell

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.ui.graphics.vector.ImageVector

enum class Tab(val label: String, val icon: ImageVector) {
    Today("Today", Icons.Filled.Schedule),
    History("History", Icons.Filled.BarChart),
    Walk("Walk", Icons.AutoMirrored.Filled.DirectionsRun),
}
