package com.step.ui.settings

import com.step.ui.theme.groupedShape
import com.step.ui.components.CardSurface
import com.step.domain.StrideModel
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.remember
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.Profile
import com.step.domain.Sex
import com.step.ui.components.SegmentedButtons
import com.step.ui.components.StepperTile
import java.util.Locale

object ProfileLimits {
    val height = 100f..230f
    val weight = 25f..250f
    val stride = 30f..150f
    val goal = 2000f..30000f
    const val GOAL_STEP = 500
}

fun parseInRange(text: String, range: ClosedFloatingPointRange<Float>): Float? =
    text.trim().replace(',', '.').toFloatOrNull()?.takeIf { it in range }

fun formatNumber(value: Float): String =
    if (value % 1f == 0f) value.toInt().toString() else "%.1f".format(Locale.US, value)

@Composable
fun BodyStats(profile: Profile, onChange: (Profile) -> Unit, modifier: Modifier = Modifier) {
    var height by rememberSaveable { mutableFloatStateOf(profile.heightCm) }
    var weight by rememberSaveable { mutableFloatStateOf(profile.weightKg) }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        StepperTile(
            label = "Height, cm",
            value = formatNumber(height),
            onMinus = { height = (height - 1f).coerceIn(ProfileLimits.height); onChange(profile.copy(heightCm = height, weightKg = weight)) },
            onPlus = { height = (height + 1f).coerceIn(ProfileLimits.height); onChange(profile.copy(heightCm = height, weightKg = weight)) },
            modifier = Modifier.weight(1f),
            canMinus = height > ProfileLimits.height.start,
            canPlus = height < ProfileLimits.height.endInclusive,
            shape = groupedShape(topStart = true, bottomStart = true),
        )
        StepperTile(
            label = "Weight, kg",
            value = formatNumber(weight),
            onMinus = { weight = (weight - 1f).coerceIn(ProfileLimits.weight); onChange(profile.copy(heightCm = height, weightKg = weight)) },
            onPlus = { weight = (weight + 1f).coerceIn(ProfileLimits.weight); onChange(profile.copy(heightCm = height, weightKg = weight)) },
            modifier = Modifier.weight(1f),
            canMinus = weight > ProfileLimits.weight.start,
            canPlus = weight < ProfileLimits.weight.endInclusive,
            shape = groupedShape(topEnd = true, bottomEnd = true),
        )
    }
}

private fun Float.coerceIn(range: ClosedFloatingPointRange<Float>) = coerceIn(range.start, range.endInclusive)

@Composable
fun SexSelector(sex: Sex, onChange: (Sex) -> Unit, modifier: Modifier = Modifier) {
    SegmentedButtons(
        options = listOf("Male", "Female"),
        selected = Sex.entries.indexOf(sex),
        onSelect = { onChange(Sex.entries[it]) },
        modifier = modifier,
    )
}

fun goalInWords(goal: Int, profile: Profile, locale: Locale = Locale.getDefault()): String {
    val meters = StrideModel.distanceMeters(profile, goal, StrideModel.DEFAULT_CADENCE)
    val millis = (goal / StrideModel.DEFAULT_CADENCE * 60_000).toLong()
    return "About ${Formatters.kilometers(meters, locale)} km, or ${Formatters.duration(millis)} of walking a day"
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GoalControl(profile: Profile, onChange: (Int) -> Unit) {
    var value by rememberSaveable { mutableIntStateOf(profile.dailyGoal) }
    val scheme = MaterialTheme.colorScheme
    val slider = remember {
        val stops = ((ProfileLimits.goal.endInclusive - ProfileLimits.goal.start) / ProfileLimits.GOAL_STEP).toInt() - 1
        SliderState(value.toFloat(), stops, ProfileLimits.goal)
    }
    val interaction = remember { MutableInteractionSource() }
    val colors = SliderDefaults.colors(inactiveTrackColor = scheme.secondaryContainer)
    CardSurface(Modifier) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Daily goal", style = MaterialTheme.typography.titleMedium)
            Text(Formatters.steps(value), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        }
        Slider(
            state = slider,
            onValueChange = {
                slider.value = it
                val picked = Math.round(it / ProfileLimits.GOAL_STEP) * ProfileLimits.GOAL_STEP
                if (picked != value) {
                    value = picked
                    onChange(picked)
                }
            },
            modifier = Modifier.semantics { contentDescription = "Daily goal" },
            interactionSource = interaction,
            colors = colors,
            thumb = { SliderDefaults.Thumb(interaction, colors = colors, thumbSize = DpSize(4.dp, 56.dp)) },
            track = {
                SliderDefaults.Track(
                    it, trackCornerSize = 14.dp, modifier = Modifier.height(40.dp), colors = colors, drawStopIndicator = null, drawTick = { _, _ -> },
                )
            },
        )
        Text(goalInWords(value, profile), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

@Composable
fun NumberField(
    value: String,
    label: String,
    valid: Boolean,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = !valid,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}
