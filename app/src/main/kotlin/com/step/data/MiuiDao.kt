package com.step.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class MiuiDao {
    @Query("SELECT * FROM miui_hour WHERE hourStart >= :from AND hourStart < :to ORDER BY hourStart")
    abstract fun observeHours(from: Long, to: Long): Flow<List<MiuiHourEntity>>

    @Query("SELECT MAX(hourStart) FROM miui_hour")
    abstract suspend fun latestHour(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(rows: List<MiuiHourEntity>)

    @Query("DELETE FROM miui_hour WHERE hourStart >= :from")
    abstract suspend fun deleteFrom(from: Long)

    @Transaction
    open suspend fun replaceFrom(from: Long, rows: List<MiuiHourEntity>) {
        deleteFrom(from)
        insertAll(rows)
    }
}
