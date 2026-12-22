package com.step.ui.history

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
import com.step.domain.Period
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class HistoryViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 3, 11)
    private val now = today.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private lateinit var db: StepDatabase
    private lateinit var steps: StepRepository
    private lateinit var viewModel: HistoryViewModel
    private var clock = now
    private val profiles by lazy { tempProfileRepository(folder.root) }

    private fun at(date: LocalDate) = date.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

    private suspend fun seed(date: LocalDate, count: Int) =
        steps.record(DeltaResult(CounterReading(1, 1, now, 0), listOf(MinuteAllocation(at(date), count, 60_000))))

    private suspend fun awaitState(predicate: (HistoryState) -> Boolean): HistoryState =
        withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first(predicate) } }

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        steps = StepRepository(db.stepDao(), db.healthDao(), db.miuiDao(), profiles, { zone }, { clock })
        viewModel = HistoryViewModel(steps, profiles, DayOfWeek.MONDAY)
    }

    @After
    fun tearDown() {
        runBlocking { viewModel.viewModelScope.coroutineContext[Job]?.cancelAndJoin() }
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun startsOnCurrentWeek() = runTest {
        val state = awaitState { it.days.size == 7 }
        assertEquals(DayOfWeek.MONDAY, state.firstDayOfWeek)
        assertEquals(LocalDate.of(2026, 3, 9), state.range.start)
        assertEquals(Period.WEEK, state.period)
        assertFalse(state.canGoNext)
    }

    @Test
    fun summaryCountsSeededDays() = runTest {
        seed(today, 6_000)
        seed(today.minusDays(1), 10_000)
        profiles.save(Profile(dailyGoal = 8_000))
        val state = awaitState { it.summary?.totalSteps == 16_000 && it.goal == 8_000 }
        assertEquals(1, state.summary?.goalDays)
        assertEquals(2, state.summary?.countedDays)
        assertEquals(today.minusDays(1), state.summary?.bestDay?.date)
    }

    @Test
    fun previousAndNextMoveByPeriodAndClamp() = runTest {
        seed(today.minusWeeks(1), 3_000)
        awaitState { it.days.size == 7 }
        viewModel.previous()
        val previous = awaitState { it.range.start == LocalDate.of(2026, 3, 2) }
        assertTrue(previous.canGoNext)
        assertEquals(3_000, awaitState { it.summary?.totalSteps == 3_000 }.summary?.totalSteps)
        viewModel.next()
        viewModel.next()
        val current = awaitState { it.range.start == LocalDate.of(2026, 3, 9) }
        assertFalse(current.canGoNext)
    }

    @Test
    fun switchingPeriodResetsOffset() = runTest {
        viewModel.previous()
        awaitState { it.canGoNext }
        viewModel.setPeriod(Period.MONTH)
        val state = awaitState { it.period == Period.MONTH && !it.canGoNext }
        assertEquals(LocalDate.of(2026, 3, 1), state.range.start)
        assertEquals(31, state.days.size)
    }

    @Test
    fun theTrendComparesWithThePeriodBefore() = runTest {
        seed(today, 6_000)
        seed(today.minusWeeks(1), 4_000)
        val state = awaitState { it.previousAverage > 0 && it.summary?.totalSteps == 6_000 }
        assertEquals("4,000 steps over Wednesday to Sunday", 800, state.previousAverage)
        assertEquals("days of the earlier week are not listed", 7, state.days.size)
        assertEquals(0, state.offset)
    }

    @Test
    fun anOpenScreenMovesOnAtMidnight() = runTest {
        clock = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 300
        viewModel = HistoryViewModel(steps, profiles, DayOfWeek.MONDAY)
        assertEquals(today, awaitState { it.days.size == 7 }.today)
        clock += 400
        assertEquals(today.plusDays(1), awaitState { it.today == today.plusDays(1) }.today)
    }
}
