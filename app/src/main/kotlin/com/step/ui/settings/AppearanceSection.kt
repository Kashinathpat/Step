package com.step.ui.settings

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.MotionMode
import com.step.domain.ThemeMode
import com.step.ui.components.SegmentedButtons
import com.step.ui.components.rememberTick
import com.step.ui.theme.LobedShape

private val swatches = mapOf(
    Accent.OLIVE to ("Olive" to Color(0xFF6A9000)),
    Accent.FOREST to ("Forest" to Color(0xFF17974F)),
    Accent.OCEAN to ("Ocean" to Color(0xFF008EB9)),
    Accent.CLAY to ("Clay" to Color(0xFFD46226)),
)

@Composable
fun AppearanceSection(
    appearance: Appearance,
    onChange: (Appearance) -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LabelRow(
                "Theme",
                if (appearance.theme == ThemeMode.SYSTEM) "Following system (${if (systemDark) "dark" else "light"})" else "",
            )
            SegmentedButtons(
                options = listOf("System", "Light", "Dark"),
                selected = ThemeMode.entries.indexOf(appearance.theme),
                onSelect = { onChange(appearance.copy(theme = ThemeMode.entries[it])) },
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LabelRow("Color", swatches.getValue(appearance.accent).first)
            Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                swatches.forEach { (accent, swatch) ->
                    val (name, color) = swatch
                    Swatch(name, color, appearance.accent == accent) {
                        onChange(appearance.copy(accent = accent))
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            LabelRow("Motion", if (appearance.motion == MotionMode.EXPRESSIVE) "Springy" else "Calm")
            SegmentedButtons(
                options = listOf("Expressive", "Standard"),
                selected = MotionMode.entries.indexOf(appearance.motion),
                onSelect = { onChange(appearance.copy(motion = MotionMode.entries[it])) },
            )
        }
    }
}

@Composable
private fun LabelRow(label: String, caption: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(caption, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RowScope.Swatch(name: String, color: Color, selected: Boolean, onClick: () -> Unit) {
    val tick = rememberTick()
    Box(
        Modifier
            .weight(1f, fill = false)
            .widthIn(max = 56.dp)
            .aspectRatio(1f)
            .clip(if (selected) LobedShape.COOKIE else CircleShape)
            .background(color)
            .selectable(selected = selected, role = Role.RadioButton, onClick = { tick(); onClick() })
            .semantics { contentDescription = "$name color" },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White)
    }
}
