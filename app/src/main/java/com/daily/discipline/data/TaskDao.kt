package com.daily.discipline.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks ORDER BY sortOrder ASC, id ASC")
    fun getTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks ORDER BY sortOrder ASC, id ASC")
    suspend fun getTasksOnce(): List<Task>

    @Query("SELECT MAX(sortOrder) FROM tasks")
    suspend fun getMaxSortOrder(): Int?

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Delete
    suspend fun delete(task: Task)

    /** Clears every completion for the new day. Titles and order are kept. */
    @Query("UPDATE tasks SET isCompleted = 0, completedAt = NULL")
    suspend fun resetAll()
}
