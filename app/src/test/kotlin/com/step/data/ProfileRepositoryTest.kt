package com.step.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.Profile
import com.step.domain.Sex
import kotlinx.coroutines.flow.first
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
        val profile = Profile(182.5f, 81f, Sex.FEMALE, 12000, 1.07f, 79f)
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
        repo.setCalibration(0.95f)
        val p = repo.current()
        assertEquals(190f, p.heightCm)
        assertEquals(0.95f, p.strideCalibration)
    }

    @Test
    fun onboardedFlagPersists() = runTest {
        val repo = tempProfileRepository(folder.root)
        repo.markOnboarded()
        assertTrue(repo.onboarded.first())
    }
}
