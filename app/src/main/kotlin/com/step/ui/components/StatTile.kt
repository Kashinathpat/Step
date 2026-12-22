package com.step.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.step.ui.theme.LobedShape

class TileColors(val container: Color, val content: Color, val badge: Color, val onBadge: Color)

@Composable
fun StatTile(
    value: String,
    label: String,
    icon: ImageVector,
    badge: LobedShape,
    colors: TileColors,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier.semantics(mergeDescendants = true) { contentDescription = "$label $value" },
        shape = shape,
        color = colors.container,
        contentColor = colors.content,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp).background(colors.badge, badge), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = colors.onBadge, modifier = Modifier.size(20.dp))
            }
            Column {
                val style = MaterialTheme.typography.headlineSmall
                Box(Modifier.height(with(LocalDensity.current) { style.lineHeight.toDp() }), contentAlignment = Alignment.CenterStart) {
                    Text(value, style = style, maxLines = 1, autoSize = TextAutoSize.StepBased(12.sp, style.fontSize, 1.sp))
                }
                Text(label, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
