package com.daily.discipline.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A snapshot of one task for one past day (local date, "yyyy-MM-dd").
 *
 * Written once during the midnight rollover, before the task is reset.
 * Records keep the task title as a snapshot, so they survive even if the
 * task itself is later renamed or deleted. The History screen (later
 * phase) reads these rows; Phase 1 only writes them.
 */
@Entity(
    tableName = "day_records",
    indices = [Index(value = ["dayKey"])]
)
data class DayRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dayKey: String,
    val taskTitle: String,
    val completed: Boolean,
    /** Epoch milliseconds when the task was completed, null when not completed. */
    val completedAt: Long? = null
)
