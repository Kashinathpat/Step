package com.step.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.Calibration
import com.step.domain.MotionMode
import com.step.domain.Profile
import com.step.domain.Sex
import com.step.domain.ThemeMode
import com.step.domain.WidgetOptions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class ProfileRepositoryTest {
    @Test
    fun defaultsWhenEmpty() = runTest {
        val repo = memoryProfileRepository()
        assertEquals(Profile(), repo.current())
        assertFalse(repo.onboarded.first())
    }

    @Test
    fun saveRoundTrips() = runTest {
        val repo = memoryProfileRepository()
        val profile = Profile(182.5f, 81f, Sex.FEMALE, 12000, 1.07f, 79f, 0.002f)
        repo.save(profile)
        assertEquals(profile, repo.current())
    }

    @Test
    fun clearingManualStrideRemovesIt() = runTest {
        val repo = memoryProfileRepository()
        repo.save(Profile(manualStrideCm = 80f))
        repo.save(Profile(manualStrideCm = null))
        assertNull(repo.current().manualStrideCm)
    }

    @Test
    fun calibrationUpdateKeepsOtherFields() = runTest {
        val repo = memoryProfileRepository()
        repo.save(Profile(heightCm = 190f))
        repo.setCalibration(Calibration(0.95f, 0.003f))
        val p = repo.current()
        assertEquals(190f, p.heightCm)
        assertEquals(0.95f, p.strideCalibration)
        assertEquals(0.003f, p.strideSlope)
    }

    @Test
    fun onboardedFlagPersists() = runTest {
        val repo = memoryProfileRepository()
        repo.markOnboarded()
        assertTrue(repo.onboarded.first())
    }

    @Test
    fun resetClearsCalibrationAndRemembersWhen() = runTest {
        val repo = memoryProfileRepository()
        assertEquals(0L, repo.calibrationSince.first())
        repo.setCalibration(Calibration(1.1f, 0.004f))
        repo.resetCalibration(123_456L)
        val p = repo.current()
        assertEquals(1f, p.strideCalibration)
        assertEquals(0f, p.strideSlope)
        assertEquals(123_456L, repo.calibrationSince.first())
    }

    @Test
    fun appearanceDefaultsToOliveSystemExpressive() = runTest {
        val repo = memoryProfileRepository()
        assertEquals(Appearance(ThemeMode.SYSTEM, Accent.OLIVE, MotionMode.EXPRESSIVE), repo.appearance.first())
    }

    @Test
    fun appearanceRoundTripsAndStaysApartFromTheProfile() = runTest {
        val repo = memoryProfileRepository()
        repo.save(Profile(heightCm = 188f))
        repo.setAppearance(Appearance(ThemeMode.DARK, Accent.CLAY, MotionMode.STANDARD))
        assertEquals(Appearance(ThemeMode.DARK, Accent.CLAY, MotionMode.STANDARD), repo.appearance.first())
        assertEquals(188f, repo.current().heightCm)
        repo.save(Profile(heightCm = 170f))
        assertEquals(ThemeMode.DARK, repo.appearance.first().theme)
    }

    @Test
    fun widgetOptionsDefaultToEverythingOn() = runTest {
        val repo = memoryProfileRepository()
        assertEquals(WidgetOptions(hourlyChart = true), repo.widgetOptions.first())
    }

    @Test
    fun widgetOptionsRoundTripAndStayApartFromOtherSettings() = runTest {
        val repo = memoryProfileRepository()
        repo.setAppearance(Appearance(ThemeMode.DARK, Accent.OCEAN))
        repo.setWidgetOptions(WidgetOptions(hourlyChart = false))
        assertEquals(WidgetOptions(hourlyChart = false), repo.widgetOptions.first())
        repo.setWidgetOptions(WidgetOptions(hourlyChart = true))
        assertEquals(WidgetOptions(hourlyChart = true), repo.widgetOptions.first())
        assertEquals(Accent.OCEAN, repo.appearance.first().accent)
        assertEquals(Profile(), repo.current())
    }

    @Test
    fun stepNotificationDefaultsToOnAndRoundTrips() = runTest {
        val repo = memoryProfileRepository()
        assertEquals(true, repo.stepNotification.first())
        repo.setStepNotification(false)
        assertEquals(false, repo.stepNotification.first())
        repo.setStepNotification(true)
        assertEquals(true, repo.stepNotification.first())
    }

    @Test
    fun stepNotificationStaysApartFromTheOtherSettings() = runTest {
        val repo = memoryProfileRepository()
        repo.setWidgetOptions(WidgetOptions(hourlyChart = false))
        repo.setStepNotification(false)
        assertEquals(WidgetOptions(hourlyChart = false), repo.widgetOptions.first())
        assertEquals(Profile(), repo.current())
    }

    @Test
    fun dailyGoalFollowsTheProfile() = runTest {
        val repo = memoryProfileRepository()
        assertEquals(Profile().dailyGoal, repo.dailyGoal.first())
        repo.save(Profile(dailyGoal = 12_500))
        assertEquals(12_500, repo.dailyGoal.first())
    }

    @Test
    fun accentsSavedByOlderVersionsMapToTheNewColors() = runTest {
        suspend fun accentFor(saved: String): Accent {
            val store = object : DataStore<Preferences> {
                override val data = flowOf(preferencesOf(stringPreferencesKey("accent") to saved))
                override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences) = error("read only")
            }
            return ProfileRepository(store).appearance.first().accent
        }
        assertEquals(Accent.FOREST, accentFor("SAGE"))
        assertEquals(Accent.OCEAN, accentFor("TEAL"))
        assertEquals(Accent.CLAY, accentFor("TERRACOTTA"))
        assertEquals(Accent.OLIVE, accentFor("WALLPAPER"))
        assertEquals(Accent.OCEAN, accentFor("OCEAN"))
    }

    @Test
    fun autoPauseIsOnUntilTurnedOff() = runTest {
        val repo = memoryProfileRepository()
        assertTrue(repo.autoPause.first())
        repo.setAutoPause(false)
        assertFalse(repo.autoPause.first())
    }

    private var today = LocalDate.of(2026, 12, 28)

    private suspend fun usedRepo() = memoryProfileRepository { today }.apply {
        save(Profile(180f, 81f, Sex.FEMALE, 9_000, 1.05f, 79.5f, -0.0012f))
        markOnboarded()
    }

    @Test
    fun aChangeKeepsTheOldValuesForFinishedDays() = runTest {
        val repo = usedRepo()
        val old = repo.current()
        repo.setCalibration(Calibration(0.98f, 0.003f))
        val history = repo.history.first()
        assertEquals(old.copy(dailyGoal = Profile().dailyGoal), history.on(today.minusDays(1)))
        assertEquals(repo.current(), history.on(today))
    }

    @Test
    fun onlyTheFirstChangeOfADayIsKept() = runTest {
        val repo = usedRepo()
        repo.setCalibration(Calibration(1.10f, 0f))
        repo.setCalibration(Calibration(1.20f, 0f))
        assertEquals(1.05f, repo.history.first().on(today.minusDays(1)).strideCalibration, 0f)
        today = today.plusDays(3)
        repo.setCalibration(Calibration(1.30f, 0f))
        val history = repo.history.first()
        assertEquals(1.05f, history.on(today.minusDays(4)).strideCalibration, 0f)
        assertEquals("a day ends with its last value", 1.20f, history.on(today.minusDays(3)).strideCalibration, 0f)
        assertEquals(1.20f, history.on(today.minusDays(1)).strideCalibration, 0f)
        assertEquals(1.30f, history.on(today).strideCalibration, 0f)
    }

    @Test
    fun resettingAndUndoingLeavesEveryDayAsItWas() = runTest {
        val repo = usedRepo()
        val backup = repo.resetCalibration(5)
        assertEquals(1.05f, repo.history.first().on(today.minusDays(1)).strideCalibration, 0f)
        repo.restoreCalibration(backup)
        assertEquals(1.05f, repo.history.first().on(today.minusDays(1)).strideCalibration, 0f)
        assertEquals(1.05f, repo.history.first().on(today).strideCalibration, 0f)
    }

    @Test
    fun aNewGoalOrTheSameValuesKeepNothing() = runTest {
        val repo = usedRepo()
        repo.save(repo.current().copy(dailyGoal = 12_000))
        repo.save(repo.current())
        assertEquals(emptyMap<LocalDate, Profile>(), repo.history.first().past)
    }

    @Test
    fun valuesEnteredDuringSetupApplyToImportedDays() = runTest {
        val repo = memoryProfileRepository { today }
        repo.save(Profile(heightCm = 190f))
        repo.markOnboarded()
        assertEquals(190f, repo.history.first().on(today.minusDays(30)).heightCm)
    }

    @Test
    fun anEntryFromAWrongFutureDateIsDropped() = runTest {
        val repo = usedRepo()
        val real = today
        today = real.plusYears(1)
        repo.setCalibration(Calibration(1.10f, 0f))
        today = real
        repo.setCalibration(Calibration(1.20f, 0f))
        assertEquals(setOf(real), repo.history.first().past.keys)
        assertEquals(1.20f, repo.history.first().on(real).strideCalibration, 0f)
    }
}
