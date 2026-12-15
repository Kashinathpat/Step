package com.step

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.data.StepDatabase
import com.step.data.inMemoryDb
import com.step.data.tempProfileRepository
import com.step.domain.Profile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppContainerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var db: StepDatabase
    private val profiles by lazy { tempProfileRepository(folder.root) }

    @Before
    fun setUp() {
        db = inMemoryDb(ApplicationProvider.getApplicationContext<Application>())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun todaySummaryStartsEmptyWithTheDefaultGoal() = runBlocking {
        val summary = testContainer(db, profiles).todaySummary().first()
        assertEquals(0, summary.steps)
        assertEquals(Profile().dailyGoal, summary.goal)
        assertEquals(24, summary.hourly.size)
    }

    @Test
    fun todaySummaryFollowsTheGoal() = runBlocking {
        profiles.save(Profile(dailyGoal = 12_000))
        assertEquals(12_000, testContainer(db, profiles).todaySummary().first().goal)
    }
}
