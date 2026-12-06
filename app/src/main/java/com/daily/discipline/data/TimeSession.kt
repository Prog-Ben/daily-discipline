package com.daily.discipline.data

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * One finished (or still running) block of tracked time.
 *
 * A session is either linked to a task ([taskId]) or a free-standing
 * activity (manual entry, or a stopwatch run with no task chosen).
 *
 * Time model — read this before using the fields:
 * - [startMillis] / [endMillis] are the wall-clock span of the session.
 *   [endMillis] is null while a stopwatch session is still running.
 * - [durationMillis] is the time actually tracked. For a stopwatch
 *   session it EXCLUDES paused stretches; for a manual entry it equals
 *   end - start (manual entries have no pauses). It is stored, not
 *   derived, precisely so a paused stopwatch is not double-counted:
 *   end - start can be larger than [durationMillis] when the user
 *   paused. Totals must always sum [durationMillis], never end - start.
 * - [dayKey] is the local day ("yyyy-MM-dd") the session started on.
 *   A session that crosses midnight still belongs to its start day.
 *
 * Phase 2 groundwork (data layer only): no UI reads these rows yet.
 * The Time/Insights screens will arrive in a later phase.
 */
@Entity(
    tableName = "time_sessions",
    indices = [
        Index(value = ["dayKey"]),
        Index(value = ["category"]),
        Index(value = ["taskId"])
    ]
)
data class TimeSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Linked task id, or null for a free-standing activity. */
    val taskId: Long? = null,
    /** Free-form activity name, e.g. "Study" or "Read for 30 minutes". */
    val activityName: String,
    /**
     * Category as free text. Defaults come from [TimeCategories]; the
     * stored value is the short name (e.g. "Prayer"), never the long
     * display label. Categories are editable in a later phase, so a
     * session keeps whatever string it was saved with.
     */
    val category: String,
    /** Local-day key ("yyyy-MM-dd") of the session's start. */
    val dayKey: String,
    /** Epoch milliseconds when the session started. */
    val startMillis: Long,
    /** Epoch milliseconds when it ended, null while still running. */
    val endMillis: Long? = null,
    /**
     * Tracked milliseconds (pauses excluded). Null exactly when
     * [endMillis] is null — a running session has no final duration yet.
     */
    val durationMillis: Long? = null,
    val description: String? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    @get:Ignore
    val isRunning: Boolean get() = endMillis == null

    @get:Ignore
    val isFinished: Boolean get() = endMillis != null && durationMillis != null
}
