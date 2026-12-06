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
    @Query("UPDATE tasks SET isCompleted = 0, completedAt = NULL WHERE isRecurring = 1")
    suspend fun resetRecurring()

    /** How many tasks carry the given category (used for the demo marker). */
    @Query("SELECT COUNT(*) FROM tasks WHERE category = :category")
    suspend fun countByCategory(category: String): Int

    /**
     * Deletes every task with the given category. Used only for
     * "Remove all demo data" ([com.daily.discipline.data.DEMO_CATEGORY]);
     * nothing else ever deletes by category.
     */
    @Query("DELETE FROM tasks WHERE category = :category")
    suspend fun deleteByCategory(category: String): Int
}
