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

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `walk_session` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`startMillis` INTEGER NOT NULL, `endMillis` INTEGER NOT NULL, `distanceMeters` REAL NOT NULL, " +
                "`steps` INTEGER NOT NULL, `movingMillis` INTEGER NOT NULL, `calibratedTo` REAL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `walk_point` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`sessionId` INTEGER NOT NULL, `timeMillis` INTEGER NOT NULL, `distanceMeters` REAL NOT NULL, " +
                "`latitude` REAL NOT NULL, `longitude` REAL NOT NULL)"
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_walk_point_sessionId` ON `walk_point` (`sessionId`)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `miui_hour` (`hourStart` INTEGER NOT NULL, `steps` INTEGER NOT NULL, PRIMARY KEY(`hourStart`))")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `walk_draft` (`id` INTEGER NOT NULL, `startMillis` INTEGER NOT NULL, " +
                "`endMillis` INTEGER NOT NULL, `steps` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}

@Database(
    entities = [MinuteBucketEntity::class, DailyOffsetEntity::class, CounterStateEntity::class, HcHourEntity::class, WalkSessionEntity::class, WalkPointEntity::class, WalkDraftEntity::class, MiuiHourEntity::class],
    version = 5,
    exportSchema = true,
)
abstract class StepDatabase : RoomDatabase() {
    abstract fun stepDao(): StepDao
    abstract fun healthDao(): HealthDao
    abstract fun walkDao(): WalkDao
    abstract fun miuiDao(): MiuiDao

    companion object {
        fun create(context: Context): StepDatabase =
            Room.databaseBuilder(context, StepDatabase::class.java, "step.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                .build()
    }
}
