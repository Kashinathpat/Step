package com.step.data

import androidx.room.Entity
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
