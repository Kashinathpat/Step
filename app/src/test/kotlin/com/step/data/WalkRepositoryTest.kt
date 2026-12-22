package com.step.data

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.step.domain.TrackPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WalkRepositoryTest {
    private lateinit var db: StepDatabase
    private lateinit var repo: WalkRepository

    private fun session(start: Long) = WalkSessionEntity(
        startMillis = start, endMillis = start + 600_000, distanceMeters = 1000.0,
        steps = 1400, movingMillis = 590_000, calibratedTo = null,
    )

    private val points = listOf(
        TrackPoint(1_000, 12.0, 77.0, 0.0),
        TrackPoint(11_000, 12.0001, 77.0, 11.1),
        TrackPoint(21_000, 12.0002, 77.0, 22.2),
    )

    @Before
    fun setUp() {
        db = inMemoryDb(ApplicationProvider.getApplicationContext())
        repo = WalkRepository(db.walkDao())
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun savedWalkRoundTripsWithPointsInOrder() = runTest {
        val id = repo.save(session(5_000), points.reversed())
        assertEquals(1000.0, repo.session(id)!!.distanceMeters, 0.0)
        assertEquals(points, repo.points(id))
    }

    @Test
    fun sessionsAreListedNewestFirst() = runTest {
        repo.save(session(1_000), points)
        val newest = repo.save(session(9_000), points)
        assertEquals(newest, repo.observeSessions().first().first().id)
        assertEquals(2, repo.observeSessions().first().size)
    }

    @Test
    fun pointsStayWithTheirOwnWalk() = runTest {
        val a = repo.save(session(1_000), points)
        val b = repo.save(session(2_000), points.take(1))
        assertEquals(3, repo.points(a).size)
        assertEquals(1, repo.points(b).size)
    }

    @Test
    fun removingAWalkLeavesTheOthersAlone() = runTest {
        val id = repo.save(session(1_000), points)
        val other = repo.save(session(2_000), points)
        repo.remove(id)
        assertNull(repo.session(id))
        assertEquals(emptyList<TrackPoint>(), repo.points(id))
        assertEquals(3, repo.points(other).size)
        assertNull(repo.remove(404))
    }

    @Test
    fun aRemovedWalkComesBackExactlyAsItWas() = runTest {
        val id = repo.save(session(1_000), points)
        val before = repo.session(id)
        val removed = repo.remove(id)!!
        assertEquals(id, repo.restore(removed))
        assertEquals(before, repo.session(id))
        assertEquals(points, repo.points(id))
    }

    @Test
    fun missingSessionIsNull() = runTest {
        assertNull(repo.session(404))
    }
}
