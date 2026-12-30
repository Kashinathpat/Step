package com.step.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.Calibration
import com.step.domain.MotionMode
import com.step.domain.Profile
import com.step.domain.ProfileHistory
import com.step.domain.Sex
import com.step.domain.ThemeMode
import com.step.domain.WidgetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.profileStore: DataStore<Preferences> by preferencesDataStore("profile")

class CalibrationBackup(val calibration: Calibration, val sinceMillis: Long)

class ProfileRepository(
    private val store: DataStore<Preferences>,
    private val today: () -> LocalDate = LocalDate::now,
) {
    constructor(context: Context) : this(context.applicationContext.profileStore)

    val profile: Flow<Profile> = store.data.map(::profileOf).distinctUntilChanged()

    val history: Flow<ProfileHistory> = store.data
        .map { prefs -> ProfileHistory(profileOf(prefs), prefs[PAST_PROFILES].orEmpty().associate(::decodePast)) }
        .distinctUntilChanged()

    val lastHealthSync: Flow<Long?> = store.data.map { it[LAST_HEALTH_SYNC] }

    val lastMiuiSync: Flow<Long?> = store.data.map { it[LAST_MIUI_SYNC] }

    val dailyGoal: Flow<Int> = profile.map { it.dailyGoal }.distinctUntilChanged()

    val appearance: Flow<Appearance> = store.data.map { prefs ->
        Appearance(
            theme = prefs[THEME_MODE].toEnum(ThemeMode.SYSTEM),
            accent = prefs[ACCENT].let { LEGACY_ACCENTS[it] ?: it.toEnum(Accent.OLIVE) },
            motion = prefs[MOTION_MODE].toEnum(MotionMode.EXPRESSIVE),
        )
    }

    val widgetOptions: Flow<WidgetOptions> = store.data.map { prefs ->
        WidgetOptions(hourlyChart = prefs[WIDGET_HOURLY_CHART] ?: true)
    }

    val stepNotification: Flow<Boolean> = store.data.map { it[STEP_NOTIFICATION] ?: true }

    val autoPause: Flow<Boolean> = store.data.map { it[AUTO_PAUSE] ?: true }

    val onboarded: Flow<Boolean> = store.data.map { it[ONBOARDED] == 1 }

    suspend fun current(): Profile = profile.first()

    suspend fun save(profile: Profile) {
        changeProfile { prefs ->
            prefs[HEIGHT] = profile.heightCm
            prefs[WEIGHT] = profile.weightKg
            prefs[SEX] = profile.sex.name
            prefs[GOAL] = profile.dailyGoal
            prefs[CALIBRATION] = profile.strideCalibration
            prefs[STRIDE_SLOPE] = profile.strideSlope
            val manual = profile.manualStrideCm
            if (manual == null) prefs.remove(MANUAL_STRIDE) else prefs[MANUAL_STRIDE] = manual
        }
    }

    val calibrationSince: Flow<Long> = store.data.map { it[CALIBRATION_SINCE] ?: 0L }

    suspend fun setCalibration(calibration: Calibration) {
        changeProfile {
            it[CALIBRATION] = calibration.factor
            it[STRIDE_SLOPE] = calibration.slopePerSpm
        }
    }

    // Returns what was there before, so a reset can be undone.
    suspend fun resetCalibration(sinceMillis: Long): CalibrationBackup {
        val profile = current()
        val backup = CalibrationBackup(Calibration(profile.strideCalibration, profile.strideSlope), calibrationSince.first())
        restoreCalibration(CalibrationBackup(Calibration.NEUTRAL, sinceMillis))
        return backup
    }

    suspend fun restoreCalibration(backup: CalibrationBackup) {
        changeProfile {
            it[CALIBRATION] = backup.calibration.factor
            it[STRIDE_SLOPE] = backup.calibration.slopePerSpm
            it[CALIBRATION_SINCE] = backup.sinceMillis
        }
    }

    suspend fun setLastHealthSync(millis: Long) {
        store.edit { it[LAST_HEALTH_SYNC] = millis }
    }

    suspend fun setLastMiuiSync(millis: Long) {
        store.edit { it[LAST_MIUI_SYNC] = millis }
    }

    suspend fun setAppearance(appearance: Appearance) {
        store.edit {
            it[THEME_MODE] = appearance.theme.name
            it[ACCENT] = appearance.accent.name
            it[MOTION_MODE] = appearance.motion.name
        }
    }

    suspend fun setWidgetOptions(options: WidgetOptions) {
        store.edit { it[WIDGET_HOURLY_CHART] = options.hourlyChart }
    }

    suspend fun setStepNotification(enabled: Boolean) {
        store.edit { it[STEP_NOTIFICATION] = enabled }
    }

    val finishedSetup: Flow<Set<String>> = store.data.map { it[FINISHED_SETUP].orEmpty() }

    suspend fun setSetupFinished(item: String, finished: Boolean) {
        store.edit { it[FINISHED_SETUP] = it[FINISHED_SETUP].orEmpty().let { done -> if (finished) done + item else done - item } }
    }

    suspend fun setAutoPause(enabled: Boolean) {
        store.edit { it[AUTO_PAUSE] = enabled }
    }

    suspend fun markOnboarded() {
        store.edit { it[ONBOARDED] = 1 }
    }

    // Finished days keep the values they were measured with, so the old ones are saved before the first change of a day.
    private suspend fun changeProfile(change: (MutablePreferences) -> Unit) {
        store.edit { prefs ->
            val before = profileOf(prefs)
            change(prefs)
            if (prefs[ONBOARDED] != 1 || profileOf(prefs).copy(dailyGoal = before.dailyGoal) == before) return@edit
            val day = today()
            val past = prefs[PAST_PROFILES].orEmpty().filter { decodePast(it).first <= day }
            if (past.none { decodePast(it).first == day }) prefs[PAST_PROFILES] = past.toSet() + encodePast(day, before)
        }
    }

    private companion object {
        val HEIGHT = floatPreferencesKey("height_cm")
        val WEIGHT = floatPreferencesKey("weight_kg")
        val SEX = stringPreferencesKey("sex")
        val GOAL = intPreferencesKey("daily_goal")
        val CALIBRATION = floatPreferencesKey("stride_calibration")
        val MANUAL_STRIDE = floatPreferencesKey("manual_stride_cm")
        val STRIDE_SLOPE = floatPreferencesKey("stride_slope")
        val CALIBRATION_SINCE = longPreferencesKey("calibration_since")
        val ONBOARDED = intPreferencesKey("onboarded")
        val LAST_HEALTH_SYNC = longPreferencesKey("last_health_sync")
        val LAST_MIUI_SYNC = longPreferencesKey("last_miui_sync")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent")
        val MOTION_MODE = stringPreferencesKey("motion_mode")
        val WIDGET_HOURLY_CHART = booleanPreferencesKey("widget_pulse_strip")
        val FINISHED_SETUP = stringSetPreferencesKey("finished_setup")
        val AUTO_PAUSE = booleanPreferencesKey("auto_pause")
        val STEP_NOTIFICATION = booleanPreferencesKey("step_notification")
        val PAST_PROFILES = stringSetPreferencesKey("past_profiles")

        fun profileOf(prefs: Preferences): Profile {
            val defaults = Profile()
            return Profile(
                heightCm = prefs[HEIGHT] ?: defaults.heightCm,
                weightKg = prefs[WEIGHT] ?: defaults.weightKg,
                sex = prefs[SEX].toEnum(defaults.sex),
                dailyGoal = prefs[GOAL] ?: defaults.dailyGoal,
                strideCalibration = prefs[CALIBRATION] ?: defaults.strideCalibration,
                manualStrideCm = prefs[MANUAL_STRIDE],
                strideSlope = prefs[STRIDE_SLOPE] ?: defaults.strideSlope,
            )
        }

        fun encodePast(until: LocalDate, profile: Profile): String = with(profile) {
            listOf(until, heightCm, weightKg, sex, strideCalibration, strideSlope, manualStrideCm ?: "").joinToString(";")
        }

        fun decodePast(entry: String): Pair<LocalDate, Profile> {
            val part = entry.split(";")
            return LocalDate.parse(part[0]) to Profile(
                heightCm = part[1].toFloat(),
                weightKg = part[2].toFloat(),
                sex = Sex.valueOf(part[3]),
                strideCalibration = part[4].toFloat(),
                strideSlope = part[5].toFloat(),
                manualStrideCm = part[6].toFloatOrNull(),
            )
        }

        // Accent names saved by versions before 1.3.0.
        val LEGACY_ACCENTS = mapOf("SAGE" to Accent.FOREST, "TEAL" to Accent.OCEAN, "TERRACOTTA" to Accent.CLAY)

        inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
            this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
    }
}
