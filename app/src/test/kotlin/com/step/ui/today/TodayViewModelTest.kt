package com.step.ui.today

import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.StepDatabase
import com.step.data.StepRepository
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.domain.CounterReading
import com.step.domain.DeltaResult
import com.step.domain.MinuteAllocation
import com.step.domain.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class TodayViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val zone = ZoneId.of("UTC")
    private val noon = LocalDate.of(2026, 3, 10).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private lateinit var db: StepDatabase
    private lateinit var steps: StepRepository
    private lateinit var viewModel: TodayViewModel
    private val profiles by lazy { tempProfileRepository(folder.root) }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        steps = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), profiles, { zone }, { noon })
        viewModel = TodayViewModel(steps, profiles)
    }

    @After
    fun tearDown() {
        runBlocking { viewModel.viewModelScope.coroutineContext[Job]?.cancelAndJoin() }
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(predicate: (TodayState) -> Boolean): TodayState =
        withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first(predicate) } }

    @Test
    fun startsEmptyWithDefaultGoal() = runTest {
        val state = awaitState { true }
        assertEquals(0, state.stats.steps)
        assertEquals(8000, state.goal)
        assertEquals(24, state.hourly.size)
    }

    @Test
    fun reflectsRecordedSteps() = runTest {
        steps.record(DeltaResult(CounterReading(1, 1, noon, 0), listOf(MinuteAllocation(noon - 60_000, 250, 120_000))))
        val state = awaitState { it.stats.steps == 250 }
        assertEquals(250, state.hourly[11])
        assertEquals(120_000, state.stats.activeMillis)
    }

    @Test
    fun goalComesFromProfile() = runTest {
        profiles.save(Profile(dailyGoal = 12_000))
        assertEquals(12_000, awaitState { it.goal == 12_000 }.goal)
    }

    @Test
    fun theWeekEndsTodayAndIsMarkedLoaded() = runTest {
        assertEquals(false, TodayState().loaded)
        val yesterday = noon - 86_400_000
        steps.record(DeltaResult(CounterReading(1, 1, noon, 0), listOf(MinuteAllocation(yesterday, 900, 60_000), MinuteAllocation(noon - 60_000, 250, 60_000))))
        val state = awaitState { it.loaded && it.stats.steps == 250 }
        assertEquals(7, state.week.size)
        assertEquals(LocalDate.of(2026, 3, 10), state.week.last().date)
        assertEquals(LocalDate.of(2026, 3, 4), state.week.first().date)
        assertEquals(900, state.week[5].stats.steps)
        assertEquals(state.stats, state.week.last().stats)
    }
}
