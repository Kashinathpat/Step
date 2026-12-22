package com.step.ui.walk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.step.domain.Confidence
import com.step.domain.Formatters
import com.step.domain.SpeedPoint
import com.step.ui.components.CardSurface
import com.step.ui.components.FitText
import com.step.ui.components.SectionCard
import com.step.ui.components.charts.SpeedChart
import com.step.ui.shell.PulseDot
import com.step.ui.theme.LobedShape
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class PillTone { ACTIVE, QUIET, WARNING }

@Composable
fun StatusPill(text: String, tone: PillTone, pulsing: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (tone) {
        PillTone.ACTIVE -> scheme.primary to scheme.onPrimary
        PillTone.QUIET -> scheme.inverseSurface to scheme.inverseOnSurface
        PillTone.WARNING -> scheme.errorContainer to scheme.onErrorContainer
    }
    Surface(shape = CircleShape, color = container, contentColor = content) {
        Row(
            Modifier.height(36.dp).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (pulsing) PulseDot(content)
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
fun BigDistance(meters: Double, size: Int, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val style = MaterialTheme.typography.displayLarge
    val text = Formatters.kilometers(meters, locale)
    Row(
        modifier.clearAndSetSemantics { contentDescription = "$text km" },
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FitText(
            text,
            style.copy(fontSize = size.sp, lineHeight = (size * 1.06f).sp, letterSpacing = (-2).sp),
            Modifier.weight(1f, fill = false),
            fontWeight = FontWeight(850),
        )
        Text(
            "km",
            Modifier.padding(bottom = (size * 0.1f).dp),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun StrideCard(strideCm: Double, note: String, confidence: Confidence? = null) {
    val scheme = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0]
    CardSurface {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(48.dp).background(scheme.tertiary, LobedShape.CLOVER), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Straighten, contentDescription = null, tint = scheme.onTertiary, modifier = Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(String.format(locale, "Stride %.1f cm", strideCm), style = MaterialTheme.typography.titleMedium)
                Text(note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            }
            if (confidence != null) {
                val level = confidence.ordinal
                Row(
                    Modifier.clearAndSetSemantics { contentDescription = "Reliability $level of 3" },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    listOf(12.dp, 19.dp, 26.dp).forEachIndexed { i, height ->
                        Box(Modifier.width(7.dp).height(height).background(if (i < level) scheme.primary else scheme.surfaceContainerHighest, CircleShape))
                    }
                }
            }
        }
    }
}

@Composable
fun SpeedCard(profile: List<SpeedPoint>) {
    val locale = LocalConfiguration.current.locales[0]
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val pick = if (selected in profile.indices) selected else profile.lastIndex
    val point = profile[pick]
    SectionCard(
        "Speed",
        caption = String.format(locale, "%s km \u00B7 %.1f km/h", Formatters.kilometers(point.distanceMeters, locale), point.speedKmh),
        captionColor = MaterialTheme.colorScheme.primary,
    ) {
        SpeedChart(profile.map { it.speedKmh.toFloat() }, pick, { selected = it })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("0 km", "${Formatters.kilometers(profile.last().distanceMeters, locale)} km").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

fun walkTime(millis: Long, pattern: String, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
    Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern(pattern, locale))
