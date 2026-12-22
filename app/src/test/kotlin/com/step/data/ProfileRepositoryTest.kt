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
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProfileRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun defaultsWhenEmpty() = runTest {
        val repo = tempProfileRepository(folder.root)
        assertEquals(Profile(), repo.current())
        assertFalse(repo.onboarded.first())
    }

    @Test
    fun saveRoundTrips() = runTest {
        val repo = tempProfileRepository(folder.root)
        val profile = Profile(182.5f, 81f, Sex.FEMALE, 12000, 1.07f, 79f, 0.002f)
        repo.save(profile)
        assertEquals(profile, repo.current())
    }

    @Test
    fun clearingManualStrideRemovesIt() = runTest {
        val repo = tempProfileRepository(folder.root)
        repo.save(Profile(manualStrideCm = 80f))
        repo.save(Profile(manualStrideCm = null))
        assertNull(repo.current().manualStrideCm)
    }

    @Test
    fun calibrationUpdateKeepsOtherFields() = runTest {
        val repo = tempProfileRepository(folder.root)
        repo.save(Profile(heightCm = 190f))
        repo.setCalibration(Calibration(0.95f, 0.003f))
        val p = repo.current()
        assertEquals(190f, p.heightCm)
        assertEquals(0.95f, p.strideCalibration)
        assertEquals(0.003f, p.strideSlope)
    }

    @Test
    fun onboardedFlagPersists() = runTest {
        val repo = tempProfileRepository(folder.root)
        repo.markOnboarded()
        assertTrue(repo.onboarded.first())
    }

    @Test
    fun resetClearsCalibrationAndRemembersWhen() = runTest {
        val repo = tempProfileRepository(folder.root)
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
        val repo = tempProfileRepository(folder.root)
        assertEquals(Appearance(ThemeMode.SYSTEM, Accent.OLIVE, MotionMode.EXPRESSIVE), repo.appearance.first())
    }

    @Test
    fun appearanceRoundTripsAndStaysApartFromTheProfile() = runTest {
        val repo = tempProfileRepository(folder.root)
        repo.save(Profile(heightCm = 188f))
        repo.setAppearance(Appearance(ThemeMode.DARK, Accent.CLAY, MotionMode.STANDARD))
        assertEquals(Appearance(ThemeMode.DARK, Accent.CLAY, MotionMode.STANDARD), repo.appearance.first())
        assertEquals(188f, repo.current().heightCm)
        repo.save(Profile(heightCm = 170f))
        assertEquals(ThemeMode.DARK, repo.appearance.first().theme)
    }

    @Test
    fun widgetOptionsDefaultToEverythingOn() = runTest {
        val repo = tempProfileRepository(folder.root)
        assertEquals(WidgetOptions(pulseStrip = true), repo.widgetOptions.first())
    }

    @Test
    fun widgetOptionsRoundTripAndStayApartFromOtherSettings() = runTest {
        val repo = tempProfileRepository(folder.root)
        repo.setAppearance(Appearance(ThemeMode.DARK, Accent.OCEAN))
        repo.setWidgetOptions(WidgetOptions(pulseStrip = false))
        assertEquals(WidgetOptions(pulseStrip = false), repo.widgetOptions.first())
        repo.setWidgetOptions(WidgetOptions(pulseStrip = true))
        assertEquals(WidgetOptions(pulseStrip = true), repo.widgetOptions.first())
        assertEquals(Accent.OCEAN, repo.appearance.first().accent)
        assertEquals(Profile(), repo.current())
    }

    @Test
    fun stepNotificationDefaultsToOnAndRoundTrips() = runTest {
        val repo = tempProfileRepository(folder.root)
        assertEquals(true, repo.stepNotification.first())
        repo.setStepNotification(false)
        assertEquals(false, repo.stepNotification.first())
        repo.setStepNotification(true)
        assertEquals(true, repo.stepNotification.first())
    }

    @Test
    fun stepNotificationStaysApartFromTheOtherSettings() = runTest {
        val repo = tempProfileRepository(folder.root)
        repo.setWidgetOptions(WidgetOptions(pulseStrip = false))
        repo.setStepNotification(false)
        assertEquals(WidgetOptions(pulseStrip = false), repo.widgetOptions.first())
        assertEquals(Profile(), repo.current())
    }

    @Test
    fun dailyGoalFollowsTheProfile() = runTest {
        val repo = tempProfileRepository(folder.root)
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
        val repo = tempProfileRepository(folder.root)
        assertTrue(repo.autoPause.first())
        repo.setAutoPause(false)
        assertFalse(repo.autoPause.first())
    }
}
