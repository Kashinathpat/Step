package com.step.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "minute_bucket")
data class MinuteBucketEntity(
    @PrimaryKey val minuteStart: Long,
    val steps: Int,
    val activeMillis: Long,
)

@Entity(tableName = "daily_offset")
data class DailyOffsetEntity(
    @PrimaryKey val epochDay: Long,
    val steps: Int,
)

@Entity(tableName = "counter_state")
data class CounterStateEntity(
    @PrimaryKey val id: Int = 0,
    val counter: Long,
    val bootCount: Int,
    val timeMillis: Long,
    val sinceBootMillis: Long,
)

@Entity(tableName = "hc_hour")
data class HcHourEntity(
    @PrimaryKey val hourStart: Long,
    val steps: Int,
)

@Entity(tableName = "walk_session")
data class WalkSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startMillis: Long,
    val endMillis: Long,
    val distanceMeters: Double,
    val steps: Int,
    val movingMillis: Long,
    val calibratedTo: Float?,
)

@Entity(tableName = "walk_point", indices = [Index("sessionId")])
data class WalkPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val timeMillis: Long,
    val distanceMeters: Double,
    val latitude: Double,
    val longitude: Double,
)

@Entity(tableName = "walk_draft")
data class WalkDraftEntity(
    @PrimaryKey val id: Int = 0,
    val startMillis: Long,
    val endMillis: Long,
    val steps: Int,
)

@Entity(tableName = "miui_hour")
data class MiuiHourEntity(
    @PrimaryKey val hourStart: Long,
    val steps: Int,
)
