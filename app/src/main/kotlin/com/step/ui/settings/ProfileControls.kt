package com.step.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.step.ui.components.SlidingSegmented
import com.step.ui.components.StepperTile
import java.util.Locale

object ProfileLimits {
    val height = 100f..230f
    val weight = 25f..250f
    val stride = 30f..150f
    val goal = 1000..40000
    val goalSlider = 2000f..30000f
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
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        StepperTile(
            label = "Height (cm)",
            value = formatNumber(height),
            onMinus = { height = (height - 1f).coerceIn(ProfileLimits.height); onChange(profile.copy(heightCm = height, weightKg = weight)) },
            onPlus = { height = (height + 1f).coerceIn(ProfileLimits.height); onChange(profile.copy(heightCm = height, weightKg = weight)) },
            modifier = Modifier.weight(1f),
            canMinus = height > ProfileLimits.height.start,
            canPlus = height < ProfileLimits.height.endInclusive,
        )
        StepperTile(
            label = "Weight (kg)",
            value = formatNumber(weight),
            onMinus = { weight = (weight - 1f).coerceIn(ProfileLimits.weight); onChange(profile.copy(heightCm = height, weightKg = weight)) },
            onPlus = { weight = (weight + 1f).coerceIn(ProfileLimits.weight); onChange(profile.copy(heightCm = height, weightKg = weight)) },
            modifier = Modifier.weight(1f),
            canMinus = weight > ProfileLimits.weight.start,
            canPlus = weight < ProfileLimits.weight.endInclusive,
        )
    }
}

private fun Float.coerceIn(range: ClosedFloatingPointRange<Float>) = coerceIn(range.start, range.endInclusive)

@Composable
fun SexSelector(sex: Sex, onChange: (Sex) -> Unit, modifier: Modifier = Modifier) {
    SlidingSegmented(
        options = listOf("Male", "Female"),
        selected = Sex.entries.indexOf(sex),
        onSelect = { onChange(Sex.entries[it]) },
        modifier = modifier,
    )
}

@Composable
fun GoalControl(goal: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    var value by rememberSaveable { mutableIntStateOf(goal) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Daily goal", style = MaterialTheme.typography.titleSmall)
            Text("${Formatters.steps(value)} steps", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = {
                value = (Math.round(it / ProfileLimits.GOAL_STEP) * ProfileLimits.GOAL_STEP).coerceIn(ProfileLimits.goal)
                onChange(value)
            },
            modifier = Modifier.semantics { contentDescription = "Daily goal" },
            valueRange = ProfileLimits.goalSlider,
        )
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
