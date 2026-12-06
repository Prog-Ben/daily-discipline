package com.daily.discipline.data

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Local Room database. Version 1 — fresh in Phase 1. If the schema grows
 * in a later phase, add a Migration here instead of a destructive fallback.
 */
@Database(
    entities = [Task::class, DayRecord::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun dayRecordDao(): DayRecordDao
}
