package com.step.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class WalkDao {
    @Insert
    abstract suspend fun insertSession(session: WalkSessionEntity): Long

    @Insert
    abstract suspend fun insertPoints(points: List<WalkPointEntity>)

    @Query("SELECT * FROM walk_session ORDER BY startMillis DESC")
    abstract fun observeSessions(): Flow<List<WalkSessionEntity>>

    @Query("SELECT * FROM walk_session WHERE startMillis >= :since ORDER BY startMillis DESC LIMIT :limit")
    abstract suspend fun recentSessions(since: Long, limit: Int): List<WalkSessionEntity>

    @Query("SELECT * FROM walk_session WHERE id = :id")
    abstract suspend fun session(id: Long): WalkSessionEntity?

    @Query("SELECT * FROM walk_point WHERE sessionId = :id ORDER BY timeMillis")
    abstract suspend fun points(id: Long): List<WalkPointEntity>

    @Query("DELETE FROM walk_session WHERE id = :id")
    abstract suspend fun deleteSession(id: Long)

    @Query("DELETE FROM walk_point WHERE sessionId = :id")
    abstract suspend fun deletePoints(id: Long)

    @Transaction
    open suspend fun save(session: WalkSessionEntity, points: List<WalkPointEntity>): Long {
        val id = insertSession(session)
        insertPoints(points.map { it.copy(sessionId = id) })
        return id
    }

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun putDraft(draft: WalkDraftEntity)

    @Query("SELECT * FROM walk_draft LIMIT 1")
    abstract suspend fun draft(): WalkDraftEntity?

    @Query("DELETE FROM walk_draft")
    abstract suspend fun deleteDraft()

    @Transaction
    open suspend fun saveDraft(draft: WalkDraftEntity, newPoints: List<WalkPointEntity>) {
        putDraft(draft)
        insertPoints(newPoints)
    }

    @Transaction
    open suspend fun clearDraft() {
        deletePoints(DRAFT_SESSION)
        deleteDraft()
    }

    @Transaction
    open suspend fun finishDraft(session: WalkSessionEntity, points: List<WalkPointEntity>): Long {
        clearDraft()
        return save(session, points)
    }

    @Transaction
    open suspend fun delete(id: Long) {
        deletePoints(id)
        deleteSession(id)
    }

    companion object {
        // Saved sessions are numbered from 1, so 0 marks the points of the walk still being recorded.
        const val DRAFT_SESSION = 0L
    }
}
