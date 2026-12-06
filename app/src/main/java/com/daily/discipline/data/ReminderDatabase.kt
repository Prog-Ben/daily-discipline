package com.daily.discipline.data

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Local Room database for reminder definitions — separate from
 * [AppDatabase] and [TimeDatabase], following the same reasoning:
 * this groundwork must ADD NEW FILES ONLY and must not touch the
 * databases already on the user's phone, so a fresh version-1
 * database ("daily-discipline-reminders.db") carries zero migration
 * risk. Reminder definitions are a self-contained domain (a handful
 * of rows), and the live schedule itself lives in WorkManager's own
 * store — this database only holds what the user asked for, so the
 * UI can show it and the scheduler can rebuild work from it.
 */
@Database(
    entities = [Reminder::class],
    version = 1,
    exportSchema = false
)
abstract class ReminderDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao
}
