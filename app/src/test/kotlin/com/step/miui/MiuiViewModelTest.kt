package com.step.miui

import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.memoryProfileRepository
import com.step.domain.StepInterval
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class MiuiViewModelTest {
    private lateinit var db: StepDatabase
    private lateinit var source: FakeMiuiStepSource
    private lateinit var viewModel: MiuiViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        val profiles = memoryProfileRepository()
        source = FakeMiuiStepSource()
        viewModel = MiuiViewModel(MiuiStepSync(source, db.miuiDao(), profiles, nowMillis = { 1_800_000_000_000 }), profiles)
    }

    @After
    fun tearDown() {
        runBlocking { viewModel.viewModelScope.coroutineContext[Job]?.cancelAndJoin() }
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(predicate: (MiuiUiState) -> Boolean): MiuiUiState =
        withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first(predicate) } }

    @Test
    fun hiddenOnPhonesWithoutTheProvider() = runTest {
        source.availability = MiuiAvailability.UNAVAILABLE
        viewModel.refresh()
        assertEquals(MiuiUiState.Hidden, awaitState { true })
    }

    @Test
    fun asksForPermissionWhenMissing() = runTest {
        source.availability = MiuiAvailability.NEEDS_PERMISSION
        viewModel.refresh()
        assertEquals(MiuiUiState.NeedsPermission, awaitState { it != MiuiUiState.Hidden })
        assertTrue(source.reads.isEmpty())
    }

    @Test
    fun refreshImportsAndReportsLastSync() = runTest {
        source.intervals += StepInterval(1_799_990_000_000, 1_799_990_600_000, 300)
        viewModel.refresh()
        val state = awaitState { it is MiuiUiState.Ready && it.lastSyncMillis != null && !it.syncing } as MiuiUiState.Ready
        assertEquals(1_800_000_000_000, state.lastSyncMillis)
    }

    @Test
    fun failureIsFlaggedAndRetryClearsIt() = runTest {
        source.failReads = true
        viewModel.refresh()
        assertTrue((awaitState { it is MiuiUiState.Ready && it.failed } as MiuiUiState.Ready).failed)
        source.failReads = false
        viewModel.syncNow(full = false)
        assertTrue(!(awaitState { it is MiuiUiState.Ready && !it.failed && it.lastSyncMillis != null } as MiuiUiState.Ready).failed)
    }

    @Test
    fun fullReimportRereadsFromTheStart() = runTest {
        viewModel.refresh()
        awaitState { it is MiuiUiState.Ready && it.lastSyncMillis != null }
        source.reads.clear()
        viewModel.syncNow(full = true)
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (source.reads.isEmpty()) delay(10) } }
        assertEquals(LocalDate.of(2010, 1, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), source.reads.first())
    }
}
