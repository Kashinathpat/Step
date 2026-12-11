package com.step.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.step.domain.Formatters
import com.step.domain.Profile
import com.step.domain.Sex

object ProfileLimits {
    val height = 100f..230f
    val weight = 25f..250f
    val stride = 30f..150f
    val goal = 1000..40000
}

fun parseInRange(text: String, range: ClosedFloatingPointRange<Float>): Float? =
    text.trim().replace(',', '.').toFloatOrNull()?.takeIf { it in range }

fun formatNumber(value: Float): String =
    if (value % 1f == 0f) value.toInt().toString() else "%.1f".format(java.util.Locale.US, value)

@Composable
fun ProfileForm(profile: Profile, onChange: (Profile) -> Unit, modifier: Modifier = Modifier) {
    var height by rememberSaveable { mutableStateOf(formatNumber(profile.heightCm)) }
    var weight by rememberSaveable { mutableStateOf(formatNumber(profile.weightKg)) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberField(
                value = height,
                label = "Height (cm)",
                valid = parseInRange(height, ProfileLimits.height) != null,
                modifier = Modifier.weight(1f),
            ) {
                height = it
                parseInRange(it, ProfileLimits.height)?.let { v -> onChange(profile.copy(heightCm = v)) }
            }
            NumberField(
                value = weight,
                label = "Weight (kg)",
                valid = parseInRange(weight, ProfileLimits.weight) != null,
                modifier = Modifier.weight(1f),
            ) {
                weight = it
                parseInRange(it, ProfileLimits.weight)?.let { v -> onChange(profile.copy(weightKg = v)) }
            }
        }
        Text("Sex", style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Sex.entries.forEachIndexed { index, sex ->
                SegmentedButton(
                    selected = profile.sex == sex,
                    onClick = { onChange(profile.copy(sex = sex)) },
                    shape = SegmentedButtonDefaults.itemShape(index, Sex.entries.size),
                ) { Text(if (sex == Sex.MALE) "Male" else "Female") }
            }
        }
        Text("Daily goal: ${Formatters.steps(profile.dailyGoal)} steps", style = MaterialTheme.typography.labelLarge)
        Slider(
            value = profile.dailyGoal.toFloat(),
            onValueChange = { onChange(profile.copy(dailyGoal = (Math.round(it / 500f) * 500).coerceIn(ProfileLimits.goal))) },
            valueRange = 2000f..30000f,
            steps = 55,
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
