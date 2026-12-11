package com.step.ui.shell

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import com.step.ui.components.rememberTick
import com.step.ui.theme.card

@Composable
fun FloatingDock(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier = Modifier) {
    val tick = rememberTick()
    val scheme = MaterialTheme.colorScheme
    val position by animateFloatAsState(
        Tab.entries.indexOf(selected).toFloat(),
        MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "dock",
    )
    Surface(
        modifier = modifier.fillMaxWidth().widthIn(max = 308.dp),
        shape = CircleShape,
        color = scheme.card,
        shadowElevation = 10.dp,
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Box(Modifier.padding(5.dp)) {
            BoxWithConstraints(Modifier.matchParentSize()) {
                val itemWidth = maxWidth / Tab.entries.size
                val itemWidthPx = with(LocalDensity.current) { itemWidth.toPx() }
                Box(
                    Modifier
                        .offset { IntOffset((itemWidthPx * position).roundToInt(), 0) }
                        .width(itemWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(scheme.primary)
                )
            }
            Row(Modifier.fillMaxWidth()) {
                Tab.entries.forEach { tab ->
                    DockItem(tab, tab == selected, Modifier.weight(1f)) {
                        if (tab != selected) tick()
                        onSelect(tab)
                    }
                }
            }
        }
    }
}

@Composable
private fun DockItem(tab: Tab, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val color by animateColorAsState(
        if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
        MaterialTheme.motionScheme.defaultEffectsSpec(),
        label = "dockItem",
    )
    Row(
        modifier
            .height(44.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(tab.icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(tab.label, color = color, style = MaterialTheme.typography.labelMedium)
    }
}
