package com.daily.discipline.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Local Room database.
 *
 * Version 2 (Phase 4): adds the nullable `targetMinutes` column to
 * tasks. The migration is a single ALTER TABLE — no data is rewritten
 * and no table is dropped, so an upgrade from any v1 install keeps
 * every task, every DayRecord and every setting exactly as it was.
 * There is deliberately no fallbackToDestructiveMigration anywhere:
 * a failed migration must crash loudly in testing, never silently
 * wipe the user's data.
 */
@Database(
    entities = [Task::class, DayRecord::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun dayRecordDao(): DayRecordDao

    companion object {
        /**
         * v1 → v2: optional daily time target per task. Nullable with
         * no default needed — every existing row simply gets NULL,
         * which the app reads as "no target set".
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE tasks ADD COLUMN targetMinutes INTEGER"
                )
            }
        }
    }
}
