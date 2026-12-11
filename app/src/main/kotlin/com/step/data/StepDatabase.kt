package com.step.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `hc_hour` (`hourStart` INTEGER NOT NULL, `steps` INTEGER NOT NULL, PRIMARY KEY(`hourStart`))")
    }
}

@Database(
    entities = [MinuteBucketEntity::class, DailyOffsetEntity::class, CounterStateEntity::class, HcHourEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class StepDatabase : RoomDatabase() {
    abstract fun stepDao(): StepDao
    abstract fun healthDao(): HealthDao

    companion object {
        fun create(context: Context): StepDatabase =
            Room.databaseBuilder(context, StepDatabase::class.java, "step.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
