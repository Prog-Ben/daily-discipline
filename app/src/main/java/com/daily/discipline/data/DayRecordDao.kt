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
}
