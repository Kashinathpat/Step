package com.step.domain

enum class Sex { MALE, FEMALE }

data class Profile(
    val heightCm: Float = 170f,
    val weightKg: Float = 70f,
    val sex: Sex = Sex.MALE,
    val dailyGoal: Int = 8000,
    val strideCalibration: Float = 1f,
    val manualStrideCm: Float? = null,
    val strideSlope: Float = 0f,
)
