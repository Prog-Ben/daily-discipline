package com.daily.discipline.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** One row of a per-category time total, as returned by the GROUP BY queries. */
data class CategoryTotal(
    val category: String,
    val totalMillis: Long
)

@Dao
interface TimeSessionDao {

    @Insert
    suspend fun insert(session: TimeSession): Long

    @Update
    suspend fun update(session: TimeSession)

    @Delete
    suspend fun delete(session: TimeSession)

    /** Live list of one day's sessions, earliest first. */
    @Query("SELECT * FROM time_sessions WHERE dayKey = :dayKey ORDER BY startMillis ASC")
    fun getSessionsForDay(dayKey: String): Flow<List<TimeSession>>

    /** One-shot read of one day's sessions, earliest first. */
    @Query("SELECT * FROM time_sessions WHERE dayKey = :dayKey ORDER BY startMillis ASC")
    suspend fun getSessionsForDayOnce(dayKey: String): List<TimeSession>

    /**
     * Live list of sessions in a day range (inclusive). dayKey values are
     * "yyyy-MM-dd", so plain string comparison orders them correctly.
     */
    @Query(
        "SELECT * FROM time_sessions " +
            "WHERE dayKey BETWEEN :startDayKey AND :endDayKey " +
            "ORDER BY dayKey ASC, startMillis ASC"
    )
    fun getSessionsInRange(startDayKey: String, endDayKey: String): Flow<List<TimeSession>>

    /** One-shot read of a day range (inclusive). */
    @Query(
        "SELECT * FROM time_sessions " +
            "WHERE dayKey BETWEEN :startDayKey AND :endDayKey " +
            "ORDER BY dayKey ASC, startMillis ASC"
    )
    suspend fun getSessionsInRangeOnce(startDayKey: String, endDayKey: String): List<TimeSession>

    /** Live list of every session ever linked to one task. */
    @Query("SELECT * FROM time_sessions WHERE taskId = :taskId ORDER BY startMillis ASC")
    fun getSessionsForTask(taskId: Long): Flow<List<TimeSession>>

    /** Live list of sessions in one category, newest first. */
    @Query("SELECT * FROM time_sessions WHERE category = :category ORDER BY startMillis DESC")
    fun getSessionsByCategory(category: String): Flow<List<TimeSession>>

    /**
     * Defensive lookup: sessions that were never finished (endMillis is
     * null). The stopwatch keeps running state in [ActiveTimer], so a
     * finished TimeSession is the norm — this exists so the UI phase can
     * surface an orphaned unfinished row instead of silently dropping it.
     */
    @Query("SELECT * FROM time_sessions WHERE endMillis IS NULL ORDER BY startMillis ASC")
    fun getUnfinishedSessions(): Flow<List<TimeSession>>

    /**
     * Sessions on one day whose wall-clock span intersects
     * [startMillis, endMillis). Used to warn about overlaps before the
     * user saves a manual entry. [excludeId] skips the session being
     * edited (pass -1 when adding a new one).
     */
    @Query(
        "SELECT * FROM time_sessions " +
            "WHERE dayKey = :dayKey AND endMillis IS NOT NULL " +
            "AND startMillis < :endMillis AND endMillis > :startMillis " +
            "AND id != :excludeId ORDER BY startMillis ASC"
    )
    suspend fun findOverlapping(
        dayKey: String,
        startMillis: Long,
        endMillis: Long,
        excludeId: Long
    ): List<TimeSession>

    /**
     * Total tracked time for one day. Sums [TimeSession.durationMillis]
     * (pauses excluded), never end - start, so overlapping or paused
     * sessions are not double-counted at the SQL level. Overlaps between
     * different sessions are resolved in [Insights] with an interval
     * union; this query is the fast path for a single day's raw total.
     * Returns null when the day has no finished sessions.
     */
    @Query(
        "SELECT SUM(durationMillis) FROM time_sessions " +
            "WHERE dayKey = :dayKey AND endMillis IS NOT NULL"
    )
    suspend fun getTotalTimeForDay(dayKey: String): Long?

    /**
     * Per-category totals for a day range (inclusive). Each category's
     * total is the sum of its own finished sessions' durations.
     */
    @Query(
        "SELECT category, SUM(durationMillis) AS totalMillis " +
            "FROM time_sessions " +
            "WHERE dayKey BETWEEN :startDayKey AND :endDayKey " +
            "AND endMillis IS NOT NULL GROUP BY category ORDER BY totalMillis DESC"
    )
    suspend fun getTotalsByCategory(
        startDayKey: String,
        endDayKey: String
    ): List<CategoryTotal>

    /** How many finished sessions exist in a day range (inclusive). */
    @Query(
        "SELECT COUNT(*) FROM time_sessions " +
            "WHERE dayKey BETWEEN :startDayKey AND :endDayKey AND endMillis IS NOT NULL"
    )
    suspend fun countFinishedInRange(startDayKey: String, endDayKey: String): Int
}
