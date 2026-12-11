package com.step.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class HealthDao {
    @Query("SELECT * FROM hc_hour WHERE hourStart >= :from AND hourStart < :to ORDER BY hourStart")
    abstract fun observeHours(from: Long, to: Long): Flow<List<HcHourEntity>>

    @Query("SELECT * FROM hc_hour WHERE hourStart >= :from AND hourStart < :to ORDER BY hourStart")
    abstract suspend fun hours(from: Long, to: Long): List<HcHourEntity>

    @Query("SELECT MAX(hourStart) FROM hc_hour")
    abstract suspend fun latestHour(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(rows: List<HcHourEntity>)

    @Query("DELETE FROM hc_hour WHERE hourStart >= :from AND hourStart < :to")
    abstract suspend fun deleteRange(from: Long, to: Long)

    @Transaction
    open suspend fun replaceRange(from: Long, to: Long, rows: List<HcHourEntity>) {
        deleteRange(from, to)
        insertAll(rows)
    }
}
