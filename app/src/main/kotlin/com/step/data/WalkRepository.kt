package com.step.data

import com.step.domain.TrackPoint
import kotlinx.coroutines.flow.Flow

class WalkRepository(private val dao: WalkDao) {
    fun observeSessions(): Flow<List<WalkSessionEntity>> = dao.observeSessions()

    suspend fun recentSessions(since: Long, limit: Int): List<WalkSessionEntity> = dao.recentSessions(since, limit)

    suspend fun session(id: Long): WalkSessionEntity? = dao.session(id)

    suspend fun points(id: Long): List<TrackPoint> = dao.points(id).map {
        TrackPoint(it.timeMillis, it.latitude, it.longitude, it.distanceMeters)
    }

    suspend fun save(session: WalkSessionEntity, points: List<TrackPoint>): Long =
        dao.save(session, points.map { WalkPointEntity(sessionId = 0, timeMillis = it.timeMillis, distanceMeters = it.distanceMeters, latitude = it.latitude, longitude = it.longitude) })

    suspend fun delete(id: Long) = dao.delete(id)
}
