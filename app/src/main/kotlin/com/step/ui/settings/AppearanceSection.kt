package com.step.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.MotionMode
import com.step.domain.ThemeMode
import com.step.ui.components.rememberTick

private val swatches = mapOf(
    Accent.OLIVE to ("Olive" to Color(0xFF4A6800)),
    Accent.SAGE to ("Sage" to Color(0xFF286B43)),
    Accent.TEAL to ("Teal" to Color(0xFF006878)),
    Accent.TERRACOTTA to ("Terracotta" to Color(0xFFA6411C)),
)

fun accentName(accent: Accent): String = if (accent == Accent.WALLPAPER) "Wallpaper" else swatches.getValue(accent).first

@Composable
fun AppearanceSection(
    appearance: Appearance,
    onChange: (Appearance) -> Unit,
    wallpaperAvailable: Boolean,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Theme", style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = appearance.theme == mode,
                    onClick = { onChange(appearance.copy(theme = mode)) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                ) { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
            }
        }

        Text("Accent: ${accentName(appearance.accent)}", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Accent.entries.filter { it != Accent.WALLPAPER }.forEach { accent ->
                val (name, color) = swatches.getValue(accent)
                Swatch(name, SolidColor(color), appearance.accent == accent) {
                    onChange(appearance.copy(accent = accent))
                }
            }
            if (wallpaperAvailable) {
                val sweep = Brush.sweepGradient(listOf(Color(0xFFE8604C), Color(0xFFF2C14E), Color(0xFF4AB876), Color(0xFF3E7BE0), Color(0xFFE8604C)))
                Swatch("Wallpaper", sweep, appearance.accent == Accent.WALLPAPER) {
                    onChange(appearance.copy(accent = Accent.WALLPAPER))
                }
            }
        }

        Text("Motion", style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            MotionMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = appearance.motion == mode,
                    onClick = { onChange(appearance.copy(motion = mode)) },
                    shape = SegmentedButtonDefaults.itemShape(index, MotionMode.entries.size),
                ) { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
            }
        }
    }
}

@Composable
private fun Swatch(name: String, fill: Brush, selected: Boolean, onClick: () -> Unit) {
    val tick = rememberTick()
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = { tick(); onClick() })
            .semantics { contentDescription = "$name accent" },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size(36.dp).border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape))
        Box(Modifier.size(if (selected) 26.dp else 30.dp).background(fill, CircleShape))
    }
}
