package com.daily.discipline.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ActiveTimerDao {

    /** Live view of the active stopwatch, or null when no timer is running. */
    @Query("SELECT * FROM active_timer WHERE id = 1")
    fun getTimer(): Flow<ActiveTimer?>

    /** One-shot read of the active stopwatch, or null when none exists. */
    @Query("SELECT * FROM active_timer WHERE id = 1")
    suspend fun getTimerOnce(): ActiveTimer?

    /** Saves (or replaces) the single active-timer row. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(timer: ActiveTimer)

    /** Removes the active timer (called when it is stopped or discarded). */
    @Query("DELETE FROM active_timer")
    suspend fun clear()
}
