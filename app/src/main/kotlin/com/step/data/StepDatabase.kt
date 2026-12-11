package com.step.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [MinuteBucketEntity::class, DailyOffsetEntity::class, CounterStateEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class StepDatabase : RoomDatabase() {
    abstract fun stepDao(): StepDao

    companion object {
        fun create(context: Context): StepDatabase =
            Room.databaseBuilder(context, StepDatabase::class.java, "step.db").build()
    }
}
