package com.step.ui.today

import com.step.domain.Formatters
import java.util.Locale
import kotlin.math.roundToInt

enum class Lens { DISTANCE, CALORIES, ACTIVE, PACE }

data class LensCopy(val title: String, val body: String)

object Insights {
    fun lens(lens: Lens, state: TodayState, locale: Locale = Locale.getDefault()): LensCopy = when (lens) {
        Lens.DISTANCE -> distance(state, locale)
        Lens.CALORIES -> calories(state)
        Lens.ACTIVE -> active(state)
        Lens.PACE -> pace(state)
    }

    private fun distance(state: TodayState, locale: Locale): LensCopy {
        state.manualStrideCm?.let {
            return LensCopy("Custom stride", "Using your custom stride of ${it.roundToInt()} cm for distance.")
        }
        val walks = state.calibrationInfo.walks
        val tuned = if (walks == 0) "estimated stride, a GPS walk tunes it." else "tuned by $walks GPS walk${if (walks == 1) "" else "s"}."
        return LensCopy(
            String.format(locale, "Stride calibration x%.2f", state.calibration),
            "Height ${state.heightCm.roundToInt()} cm · $tuned",
        )
    }

    private fun calories(state: TodayState): LensCopy {
        val km = state.stats.distanceMeters / 1000.0
        val weight = state.weightKg.roundToInt()
        val body = if (km >= MIN_KM_FOR_RATE) {
            "~${(state.stats.activeKcal / km).roundToInt()} kcal per km for your $weight kg profile."
        } else {
            "Counts only effort above resting, from your stepping rate and $weight kg."
        }
        return LensCopy("Active energy burn", body)
    }

    private fun active(state: TodayState): LensCopy {
        val peak = state.hourly.indices.maxByOrNull { state.hourly[it] }?.takeIf { state.hourly[it] > 0 }
        val minutes = state.stats.activeMillis / 60_000.0
        if (peak == null || minutes <= 0.0) return LensCopy("Movement cadence", "Move around to see your cadence.")
        val cadence = (state.stats.steps / minutes).roundToInt()
        return LensCopy(
            "Movement cadence",
            "Peak hour %02d:00 (%s steps) · about %d steps/min while moving.".format(peak, Formatters.steps(state.hourly[peak]), cadence),
        )
    }

    private fun pace(state: TodayState): LensCopy {
        val complete = state.stats.splits.filter { it.complete }
        val fastest = complete.minByOrNull { it.durationMillis }
        if (fastest == null) return LensCopy("Time per km", "Walk a full kilometer to see split insights.")
        val average = complete.map { it.durationMillis }.average()
        val faster = ((average - fastest.durationMillis) / 1000.0).roundToInt()
        val body = if (complete.size < 2 || faster < 1) {
            "Your splits are very even."
        } else {
            "$faster seconds faster than your ${Formatters.clock(average.toLong())} average split."
        }
        return LensCopy("Fastest split: Km ${fastest.index} · ${Formatters.clock(fastest.durationMillis)}", body)
    }

    private const val MIN_KM_FOR_RATE = 0.2
}
