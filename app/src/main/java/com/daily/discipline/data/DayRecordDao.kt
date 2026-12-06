package com.daily.discipline.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface DayRecordDao {

    @Insert
    suspend fun insertAll(records: List<DayRecord>)

    @Query("SELECT COUNT(*) FROM day_records WHERE dayKey = :dayKey")
    suspend fun countForDay(dayKey: String): Int

    @Query("SELECT * FROM day_records WHERE dayKey = :dayKey ORDER BY id ASC")
    suspend fun getForDay(dayKey: String): List<DayRecord>

    /**
     * Every history row, oldest first. The Insights screen groups these by
     * day for streaks, the heatmap and period statistics. Read-only and
     * additive — it changes no schema, so no migration is needed.
     */
    @Query("SELECT * FROM day_records ORDER BY dayKey ASC, id ASC")
    suspend fun getAll(): List<DayRecord>
}
