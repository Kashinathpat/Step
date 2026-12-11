package com.step.healthconnect

import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.ProfileRepository
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class HealthConnectViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var db: StepDatabase
    private lateinit var profiles: ProfileRepository
    private lateinit var source: FakeHealthDataSource
    private lateinit var viewModel: HealthConnectViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        profiles = tempProfileRepository(folder.root)
        source = FakeHealthDataSource()
        val sync = HealthConnectSync(source, db.healthDao(), profiles, nowMillis = { 1_800_000_000_000 })
        viewModel = HealthConnectViewModel(sync, profiles)
    }

    @After
    fun tearDown() {
        runBlocking { viewModel.viewModelScope.coroutineContext[Job]?.cancelAndJoin() }
        db.close()
        Dispatchers.resetMain()
    }

    private suspend fun awaitState(predicate: (HealthUiState) -> Boolean): HealthUiState =
        withContext(Dispatchers.Default) { withTimeout(5_000) { viewModel.state.first(predicate) } }

    @Test
    fun startsLoading() = runTest {
        assertEquals(HealthUiState.Loading, viewModel.state.first())
    }

    @Test
    fun connectedRefreshSyncsAndReportsLastSync() = runTest {
        viewModel.refresh()
        val state = awaitState { it is HealthUiState.Connected && it.lastSyncMillis != null && !it.syncing } as HealthUiState.Connected
        assertEquals(1_800_000_000_000, state.lastSyncMillis)
        assertTrue(!state.failed)
    }

    @Test
    fun missingPermissionShowsNotConnected() = runTest {
        source.granted = emptySet()
        viewModel.refresh()
        assertEquals(HealthUiState.NotConnected, awaitState { it != HealthUiState.Loading })
        assertTrue(source.reads.isEmpty())
    }

    @Test
    fun unavailableAndUpdateStatesAreReported() = runTest {
        source.availability = HealthAvailability.UNAVAILABLE
        viewModel.refresh()
        assertEquals(HealthUiState.Unavailable, awaitState { it != HealthUiState.Loading })
        source.availability = HealthAvailability.UPDATE_REQUIRED
        viewModel.refresh()
        assertEquals(HealthUiState.UpdateRequired, awaitState { it == HealthUiState.UpdateRequired })
    }

    @Test
    fun failedSyncIsFlaggedAndCanBeRetried() = runTest {
        source.failReads = true
        viewModel.refresh()
        assertTrue((awaitState { it is HealthUiState.Connected && it.failed } as HealthUiState.Connected).failed)
        source.failReads = false
        viewModel.syncNow()
        assertTrue(!(awaitState { it is HealthUiState.Connected && !it.failed && it.lastSyncMillis != null } as HealthUiState.Connected).failed)
    }

    @Test
    fun fullSyncRereadsFromTheStart() = runTest {
        viewModel.refresh()
        awaitState { it is HealthUiState.Connected && it.lastSyncMillis != null }
        source.reads.clear()
        viewModel.syncNow(full = true)
        withContext(Dispatchers.Default) { withTimeout(5_000) { while (source.reads.size < 120) kotlinx.coroutines.delay(10) } }
        assertTrue(java.time.Duration.between(source.reads.first().first, source.reads.last().second).toDays() > 3000)
    }
}
