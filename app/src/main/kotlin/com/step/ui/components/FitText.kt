package com.step.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Keeps the height of a full-size line, so neighbours stay aligned when one of them shrinks.
@Composable
fun FitText(text: String, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified, fontWeight: FontWeight? = null) {
    Box(modifier.height(with(LocalDensity.current) { style.lineHeight.toDp() }), contentAlignment = Alignment.CenterStart) {
        Text(
            text,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased((style.fontSize.value * 0.55f).sp, style.fontSize, 0.5.sp),
        )
    }
}
