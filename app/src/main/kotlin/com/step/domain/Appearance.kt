package com.step.domain

enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }
}

enum class Accent { OLIVE, SAGE, TEAL, TERRACOTTA, WALLPAPER }

enum class MotionMode { EXPRESSIVE, STANDARD }

data class Appearance(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.OLIVE,
    val motion: MotionMode = MotionMode.EXPRESSIVE,
)
