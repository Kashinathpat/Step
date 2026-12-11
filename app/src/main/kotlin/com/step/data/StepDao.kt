package com.step.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.step.domain.CounterReading
import com.step.domain.DeltaResult
import kotlinx.coroutines.flow.Flow

@Dao
abstract class StepDao {
    @Query(
        "INSERT INTO minute_bucket(minuteStart, steps, activeMillis) VALUES(:minuteStart, :steps, :activeMillis) " +
            "ON CONFLICT(minuteStart) DO UPDATE SET steps = steps + excluded.steps, " +
            "activeMillis = activeMillis + excluded.activeMillis"
    )
    abstract suspend fun addToMinute(minuteStart: Long, steps: Int, activeMillis: Long)

    @Query("SELECT * FROM minute_bucket WHERE minuteStart >= :from AND minuteStart < :to ORDER BY minuteStart")
    abstract fun observeMinutes(from: Long, to: Long): Flow<List<MinuteBucketEntity>>

    @Query("SELECT * FROM minute_bucket WHERE minuteStart >= :from AND minuteStart < :to ORDER BY minuteStart")
    abstract suspend fun minutes(from: Long, to: Long): List<MinuteBucketEntity>

    @Query("SELECT * FROM daily_offset WHERE epochDay >= :fromDay AND epochDay <= :toDay")
    abstract fun observeOffsets(fromDay: Long, toDay: Long): Flow<List<DailyOffsetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun putOffset(offset: DailyOffsetEntity)

    @Query("SELECT * FROM counter_state WHERE id = 0")
    abstract suspend fun counterState(): CounterStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun putCounterState(state: CounterStateEntity)

    @Transaction
    open suspend fun apply(result: DeltaResult) {
        result.allocations.forEach { addToMinute(it.minuteStart, it.steps, it.activeMillis) }
        putCounterState(result.baseline.toEntity())
    }

    private fun CounterReading.toEntity() = CounterStateEntity(
        counter = counter,
        bootCount = bootCount,
        timeMillis = timeMillis,
        sinceBootMillis = sinceBootMillis,
    )
}
