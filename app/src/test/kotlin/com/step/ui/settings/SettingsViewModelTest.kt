package com.step.ui.settings

import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.StepDatabase
import com.step.data.WalkRepository
import com.step.data.WalkSessionEntity
import com.step.data.inMemoryDb
import com.step.data.memoryProfileRepository
import com.step.domain.Accent
import com.step.domain.Appearance
import com.step.domain.Calibration
import com.step.domain.CalibrationInfo
import com.step.domain.MotionMode
import com.step.domain.Profile
import com.step.domain.ThemeMode
import com.step.domain.WidgetOptions
import com.step.walk.StrideCalibrationUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class SettingsViewModelTest {
    private lateinit var db: StepDatabase
    private lateinit var walks: WalkRepository
    private lateinit var viewModel: SettingsViewModel
    private val profiles by lazy { memoryProfileRepository() }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        walks = WalkRepository(db.walkDao())
        viewModel = SettingsViewModel(profiles, StrideCalibrationUpdater(walks, profiles))
    }

    @After
    fun tearDown() {
        runBlocking { viewModel.viewModelScope.coroutineContext[Job]?.cancelAndJoin() }
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun <T> await(block: suspend () -> T): T = withContext(Dispatchers.Default) { withTimeout(5_000) { block() } }

    @Test
    fun profileLoadsAndUpdates() = runTest {
        assertNotNull(await { viewModel.profile.first { it != null } })
        viewModel.update(Profile(heightCm = 190f, dailyGoal = 12_000))
        val updated = await { viewModel.profile.first { it?.heightCm == 190f } }
        assertEquals(12_000, updated?.dailyGoal)
    }

    @Test
    fun resetClearsCalibrationAndIgnoresEarlierWalks() = runTest {
        profiles.save(Profile(heightCm = 180f))
        walks.save(WalkSessionEntity(startMillis = 1, endMillis = 800_000, distanceMeters = 1_000.0, steps = 1_217, movingMillis = 730_200, calibratedTo = 1.04f), emptyList())
        profiles.setCalibration(Calibration(1.08f, 0.002f))
        assertEquals(1, await { viewModel.calibrationInfo.first { it.walks == 1 } }.walks)

        viewModel.resetCalibration()
        await { viewModel.calibrationInfo.first { it == CalibrationInfo.NONE } }
        await { while (profiles.current().strideCalibration != 1f) delay(10) }
        assertEquals(0f, profiles.current().strideSlope, 0f)
    }

    @Test
    fun appearanceIsSavedAndObserved() = runTest {
        assertEquals(Appearance(), await { viewModel.appearance.first() })
        viewModel.setAppearance(Appearance(ThemeMode.DARK, Accent.OCEAN, MotionMode.STANDARD))
        val saved = await { viewModel.appearance.first { it.accent == Accent.OCEAN } }
        assertEquals(ThemeMode.DARK, saved.theme)
        assertEquals(MotionMode.STANDARD, saved.motion)
    }

    @Test
    fun widgetOptionsAreSavedAndObserved() = runTest {
        assertEquals(WidgetOptions(), await { viewModel.widgetOptions.first() })
        viewModel.setWidgetOptions(WidgetOptions(hourlyChart = false))
        val saved = await { viewModel.widgetOptions.first { !it.hourlyChart } }
        assertEquals(false, saved.hourlyChart)
    }

    @Test
    fun stepNotificationIsSavedAndObserved() = runTest {
        assertEquals(true, await { viewModel.stepNotification.first() })
        viewModel.setStepNotification(false)
        assertEquals(false, await { viewModel.stepNotification.first { !it } })
    }

    @Test
    fun aResetCanBeUndone() = runTest {
        profiles.setCalibration(Calibration(1.08f, 0.002f))
        val before = viewModel.resetCalibration()
        assertEquals(1f, profiles.current().strideCalibration, 0f)
        viewModel.restoreCalibration(before)
        await { while (profiles.current().strideCalibration == 1f) delay(10) }
        assertEquals(1.08f, profiles.current().strideCalibration, 0f)
        assertEquals(0.002f, profiles.current().strideSlope, 0f)
        assertEquals(0L, profiles.calibrationSince.first())
    }

    @Test
    fun setupStepsAreRememberedAndCanBeCleared() = runTest {
        viewModel.setSetupFinished(GuidanceAction.AUTOSTART, true)
        assertEquals(setOf(GuidanceAction.AUTOSTART), await { viewModel.finishedSetup.first { it.isNotEmpty() } })
        viewModel.setSetupFinished(GuidanceAction.AUTOSTART, false)
        assertEquals(emptySet<GuidanceAction>(), await { viewModel.finishedSetup.first { it.isEmpty() } })
    }
}
