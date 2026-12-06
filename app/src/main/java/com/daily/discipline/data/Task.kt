package com.daily.discipline.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * One task on the Today list.
 *
 * Phase 1: every task is a daily habit — it resets at midnight and its
 * previous day is preserved as [DayRecord] rows. One-time vs recurring
 * tasks are a later phase; [isRecurring] is stored now so the distinction
 * can be added without a schema change.
 *
 * Priority: 0 = none, 1 = low, 2 = medium, 3 = high.
 */
@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String? = null,
    val category: String? = null,
    val priority: Int = 0,
    val isRecurring: Boolean = true,
    val isCompleted: Boolean = false,
    /** Epoch milliseconds when the task was completed, null when not completed. */
    val completedAt: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0,
    /**
     * Optional daily time target in minutes (Phase 4). Null means "no
     * target set" — the Insights "Planned vs actual" rows say so
     * honestly instead of inventing one.
     */
    val targetMinutes: Int? = null
)
