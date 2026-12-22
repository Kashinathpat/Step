package com.step.data

import com.step.domain.TrackPoint
import kotlinx.coroutines.flow.Flow

class WalkDraft(val startMillis: Long, val endMillis: Long, val steps: Int, val points: List<TrackPoint>)

class RemovedWalk(val session: WalkSessionEntity, val points: List<TrackPoint>)

class WalkRepository(private val dao: WalkDao) {
    fun observeSessions(): Flow<List<WalkSessionEntity>> = dao.observeSessions()

    suspend fun recentSessions(since: Long, limit: Int): List<WalkSessionEntity> = dao.recentSessions(since, limit)

    suspend fun session(id: Long): WalkSessionEntity? = dao.session(id)

    suspend fun points(id: Long): List<TrackPoint> = dao.points(id).map {
        TrackPoint(it.timeMillis, it.latitude, it.longitude, it.distanceMeters)
    }

    // A session that already has an id keeps it, which is how a deleted walk comes back unchanged.
    suspend fun save(session: WalkSessionEntity, points: List<TrackPoint>): Long =
        dao.save(session, points.toEntities())

    suspend fun saveDraft(startMillis: Long, endMillis: Long, steps: Int, newPoints: List<TrackPoint>) =
        dao.saveDraft(WalkDraftEntity(startMillis = startMillis, endMillis = endMillis, steps = steps), newPoints.toEntities())

    suspend fun draft(): WalkDraft? = dao.draft()?.let { WalkDraft(it.startMillis, it.endMillis, it.steps, points(WalkDao.DRAFT_SESSION)) }

    suspend fun clearDraft() = dao.clearDraft()

    suspend fun finishDraft(session: WalkSessionEntity, points: List<TrackPoint>): Long = dao.finishDraft(session, points.toEntities())

    suspend fun remove(id: Long): RemovedWalk? {
        val session = session(id) ?: return null
        val points = points(id)
        dao.delete(id)
        return RemovedWalk(session, points)
    }

    suspend fun restore(walk: RemovedWalk): Long = save(walk.session, walk.points)

    private fun List<TrackPoint>.toEntities() = map {
        WalkPointEntity(
            sessionId = WalkDao.DRAFT_SESSION, timeMillis = it.timeMillis, distanceMeters = it.distanceMeters, latitude = it.latitude, longitude = it.longitude,
        )
    }
}
