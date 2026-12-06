package com.daily.discipline.data

import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.PrimaryKey

/**
 * The one active stopwatch, if any. Single-row table (id is always 1).
 *
 * This is what makes the stopwatch survive the app closing or the device
 * restarting: everything needed to rebuild the elapsed time is stored
 * here, and the elapsed time is always computed from timestamps — never
 * from a continuously running timer.
 *
 * Elapsed-time math (see [elapsedMillis]):
 * - [sessionStartedAtMillis] is when the user first pressed Start. It
 *   becomes the finished [TimeSession.startMillis] when the timer stops.
 * - [stretchStartedAtMillis] is when the current running stretch began
 *   (first Start, or the latest Resume).
 * - [accumulatedMillis] is the time from stretches that already ended
 *   (each Pause adds its stretch to this total).
 * - While paused, [pausedAtMillis] records when the pause began; the
 *   elapsed time is frozen at [accumulatedMillis] until Resume.
 */
@Entity(tableName = "active_timer")
data class ActiveTimer(
    @PrimaryKey val id: Int = 1,
    /** Linked task id, or null for a free-standing activity. */
    val taskId: Long? = null,
    val activityName: String,
    /** Category as free text; defaults from [TimeCategories]. */
    val category: String,
    /** Epoch milliseconds when the user first pressed Start. */
    val sessionStartedAtMillis: Long,
    /** Epoch milliseconds when the current running stretch began. */
    val stretchStartedAtMillis: Long,
    /** Milliseconds from stretches that already ended (pauses). */
    val accumulatedMillis: Long = 0L,
    val isPaused: Boolean = false,
    /** Epoch milliseconds when the current pause began, null unless paused. */
    val pausedAtMillis: Long? = null,
    val description: String? = null
) {
    /**
     * Milliseconds actually tracked so far. While running it is the
     * finished stretches plus the current one; while paused it is frozen
     * at the finished stretches. [nowMillis] defaults to the current
     * time so callers rarely need to pass it.
     */
    @Ignore
    fun elapsedMillis(nowMillis: Long = System.currentTimeMillis()): Long =
        if (isPaused) {
            accumulatedMillis
        } else {
            accumulatedMillis + maxOf(0L, nowMillis - stretchStartedAtMillis)
        }
}
