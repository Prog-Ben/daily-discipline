package com.daily.discipline.data

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Local Room database for time tracking — separate from [AppDatabase].
 *
 * Why a second database: this Phase 2 groundwork must ADD NEW FILES ONLY
 * and must not touch Phase 1's AppDatabase, its entities, or its schema.
 * Time tracking is a self-contained domain (sessions + the active
 * stopwatch), so it gets its own database file
 * ("daily-discipline-time.db"). The two databases never reference each
 * other; a [TimeSession.taskId] is just a number, not a foreign key, so
 * deleting a task never breaks a time record.
 *
 * A later phase may merge this into AppDatabase with a proper Migration
 * if a single database becomes worth the churn — that is optional, not
 * required. Until then, MainActivity builds this exactly the way it
 * builds AppDatabase (see the wiring note in [TimeRepository]).
 */
@Database(
    entities = [TimeSession::class, ActiveTimer::class],
    version = 1,
    exportSchema = false
)
abstract class TimeDatabase : RoomDatabase() {
    abstract fun timeSessionDao(): TimeSessionDao
    abstract fun activeTimerDao(): ActiveTimerDao
}
