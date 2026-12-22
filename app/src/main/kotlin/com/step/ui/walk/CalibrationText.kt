package com.step.ui.walk

import com.step.domain.CalibrationInfo
import com.step.domain.Confidence

fun calibrationHeadline(info: CalibrationInfo): String = when (info.confidence) {
    Confidence.NONE -> "Not calibrated yet"
    Confidence.LOW -> "Rough estimate"
    Confidence.MEDIUM -> "Fairly reliable"
    Confidence.HIGH -> "Well calibrated"
}

fun calibrationDetail(info: CalibrationInfo): String {
    if (info.walks == 0) return "A GPS walk of 300 m or more tunes your stride."
    val walks = if (info.walks == 1) "1 walk" else "${info.walks} walks"
    val pace = if (info.minCadence == info.maxCadence) "at about ${info.minCadence} steps/min" else "at ${info.minCadence} to ${info.maxCadence} steps/min"
    return "From $walks, $pace."
}

fun calibrationSource(info: CalibrationInfo): String = when (info.walks) {
    0 -> "Not measured yet. Walk 300 m or more."
    1 -> "${calibrationHeadline(info)}, from 1 walk"
    else -> "${calibrationHeadline(info)}, from ${info.walks} walks"
}
