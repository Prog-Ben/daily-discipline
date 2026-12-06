package com.daily.discipline.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders ORDER BY createdAt ASC")
    fun getAll(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders ORDER BY createdAt ASC")
    suspend fun getAllOnce(): List<Reminder>

    @Query("SELECT * FROM reminders WHERE kind = :kind ORDER BY createdAt ASC")
    suspend fun getByKind(kind: ReminderKind): List<Reminder>

    @Query(
        "SELECT * FROM reminders WHERE kind = :kind AND taskId = :taskId LIMIT 1"
    )
    suspend fun getTaskReminder(kind: ReminderKind, taskId: Long): Reminder?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: Reminder): Long

    @Delete
    suspend fun delete(reminder: Reminder)

    @Query("DELETE FROM reminders WHERE kind = :kind AND taskId = :taskId")
    suspend fun deleteTaskReminder(kind: ReminderKind, taskId: Long)

    @Query("DELETE FROM reminders WHERE kind = :kind")
    suspend fun deleteByKind(kind: ReminderKind)

    @Query("DELETE FROM reminders")
    suspend fun deleteAll()
}
