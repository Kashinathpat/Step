package com.step.domain

import java.text.NumberFormat
import java.util.Locale

object Formatters {
    fun steps(value: Int, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getIntegerInstance(locale).format(value)

    fun distance(meters: Double, locale: Locale = Locale.getDefault()): String =
        if (meters < 1000) "${meters.toInt()} m" else String.format(locale, "%.2f km", meters / 1000)

    fun kilometers(meters: Double, locale: Locale = Locale.getDefault()): String =
        String.format(locale, "%.2f", meters / 1000)

    fun duration(millis: Long): String {
        val totalMinutes = millis / 60_000
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (hours > 0) "${hours}h ${minutes.toString().padStart(2, '0')}m" else "${minutes}m"
    }

    fun clock(millis: Long): String {
        val totalSeconds = millis / 1000
        val h = totalSeconds / 3600
        val m = (totalSeconds % 3600) / 60
        val s = totalSeconds % 60
        val mmss = "${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
        return if (h > 0) "$h:$mmss" else mmss
    }

    fun pace(millisPerKm: Long): String {
        if (millisPerKm <= 0) return "--:--"
        val totalSeconds = (millisPerKm + 500) / 1000
        return "${totalSeconds / 60}:${(totalSeconds % 60).toString().padStart(2, '0')}"
    }
}
