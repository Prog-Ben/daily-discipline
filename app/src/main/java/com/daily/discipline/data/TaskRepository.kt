package com.daily.discipline.data

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The 15 default habits shipped with the app, in display order. */
val DEFAULT_HABIT_TITLES = listOf(
    "Be truthful (no lying)",
    "Overcome laziness",
    "Stay calm",
    "Talk less; listen more",
    "Save money",
    "Pray 5 times",
    "Read the Quran",
    "Recite daily duas",
    "Control emotions",
    "Control feelings",
    "React less; think first",
    "Stay physically fit",
    "Do morning exercise",
    "Avoid vulgar words (online and offline)",
    "Study for 5 hours"
)

/**
 * Single place that owns task data.
 *
 * - Seeds the 15 default habits on first run.
 * - Migrates the old Java version's SharedPreferences data (the 15 habits'
 *   checkmarks plus any custom tasks Ben added) into Room once, so nothing
 *   is lost when updating from the previous build.
 * - Rolls over at midnight: yesterday's tasks are snapshotted into
 *   [DayRecord] rows first, then reset. History is never erased.
 * - All rollover work is guarded by one mutex so a resume-check and the
 *   midnight watcher can never snapshot the same day twice.
 */
class TaskRepository(
    private val db: AppDatabase,
    private val settings: SettingsStore,
    appContext: Context
) {
    private val appContext = appContext.applicationContext
    private val rolloverMutex = Mutex()

    private val taskDao = db.taskDao()
    private val dayRecordDao = db.dayRecordDao()

    val tasks: Flow<List<Task>> = taskDao.getTasks()

    /** True when at least one demo task (category "Demo") is on the list. */
    val hasDemoTasks: Flow<Boolean> = tasks.map { list ->
        list.any { task -> task.category == DEMO_CATEGORY }
    }

    /** Runs once: legacy migration if the old app's data exists, else seed. */
    suspend fun initialize() {
        if (settings.isSeeded()) return
        rolloverMutex.withLock {
            if (settings.isSeeded()) return
            val prefs = appContext.getSharedPreferences(
                LEGACY_PREFS_NAME, Context.MODE_PRIVATE
            )
            if (prefs.all.isNotEmpty()) {
                migrateFromLegacy(prefs)
            } else {
                seedDefaults()
            }
            settings.setSeeded()
        }
    }

    /**
     * Called on start, on resume, and by the midnight watcher. If the
     * stored day is not today, yesterday is snapshotted into history and
     * every task is reset for the new day. Safe to call often.
     */
    suspend fun ensureToday() {
        rolloverMutex.withLock {
            val today = todayKey()
            val last = settings.lastActiveDay()
            if (last == null) {
                settings.setLastActiveDay(today)
                return
            }
            if (last == today) return
            // Snapshot yesterday before resetting it. Demo tasks are
            // not snapshotted: they are samples, not the user's genuine
            // records, and must never appear in History or Insights.
            if (dayRecordDao.countForDay(last) == 0) {
                val tasks = taskDao.getTasksOnce()
                    .filter { task -> task.category != DEMO_CATEGORY }
                dayRecordDao.insertAll(
                    tasks.map { task ->
                        DayRecord(
                            dayKey = last,
                            taskTitle = task.title,
                            completed = task.isCompleted,
                            completedAt = task.completedAt
                        )
                    }
                )
            }
            taskDao.resetAll()
            settings.setLastActiveDay(today)
        }
    }

    suspend fun toggleTask(task: Task) {
        if (task.isCompleted) {
            taskDao.update(task.copy(isCompleted = false, completedAt = null))
        } else {
            taskDao.update(
                task.copy(isCompleted = true, completedAt = System.currentTimeMillis())
            )
        }
    }

    suspend fun addTask(
        title: String,
        description: String?,
        category: String?,
        priority: Int
    ) {
        addTaskReturningId(title, description, category, priority)
    }

    /**
     * Adds a task and returns its new row id, so the caller can link
     * to it right away (the Time screen's "Add a new task…" item).
     */
    suspend fun addTaskReturningId(
        title: String,
        description: String?,
        category: String?,
        priority: Int
    ): Long {
        val nextOrder = (taskDao.getMaxSortOrder() ?: -1) + 1
        return taskDao.insert(
            Task(
                title = title,
                description = description,
                category = category,
                priority = priority,
                isRecurring = true,
                sortOrder = nextOrder
            )
        )
    }

    suspend fun updateTask(
        task: Task,
        title: String,
        description: String?,
        category: String?,
        priority: Int
    ) {
        taskDao.update(
            task.copy(
                title = title,
                description = description,
                category = category,
                priority = priority
            )
        )
    }

    suspend fun deleteTask(task: Task) {
        taskDao.delete(task)
        // The task's DayRecord snapshots keep its title, so past history
        // is not affected by deleting a task.
    }

    /**
     * Inserts the three demo sample tasks (brief section 04), stamped
     * with the demo marker. Only called after the user chose "Explore
     * the demo" (first launch) or "Add the sample tasks" (Settings).
     * A no-op when demo tasks already exist, so a double tap can never
     * insert the samples twice.
     */
    suspend fun insertDemoTasks() {
        if (taskDao.countByCategory(DEMO_CATEGORY) > 0) return
        var nextOrder = taskDao.getMaxSortOrder() ?: -1
        for (demo in DEMO_TASKS) {
            taskDao.insert(demo.toTask(sortOrder = ++nextOrder))
        }
    }

    /** Deletes exactly the demo tasks — nothing else. */
    suspend fun removeAllDemoTasks() {
        taskDao.deleteByCategory(DEMO_CATEGORY)
    }

    private suspend fun seedDefaults() {
        DEFAULT_HABIT_TITLES.forEachIndexed { index, title ->
            taskDao.insert(
                Task(title = title, isRecurring = true, sortOrder = index)
            )
        }
        settings.setLastActiveDay(todayKey())
    }

    /**
     * One-time import from the old Java app's SharedPreferences
     * ("daily_discipline"): habit_0..14 checkmarks, custom_0..N titles and
     * custom_check_0..N checkmarks, and the saved_day it last ran on.
     * The saved day is kept as the last active day, so if it was
     * yesterday, the next ensureToday() snapshots it as history — exactly
     * as if the old app had rolled over itself.
     */
    private suspend fun migrateFromLegacy(
        prefs: android.content.SharedPreferences
    ) {
        var order = 0
        DEFAULT_HABIT_TITLES.forEachIndexed { index, title ->
            val checked = prefs.getBoolean("habit_$index", false)
            taskDao.insert(
                Task(
                    title = title,
                    isRecurring = true,
                    isCompleted = checked,
                    // The old app stored no completion time.
                    completedAt = null,
                    sortOrder = order++
                )
            )
        }
        val customCount = prefs.getInt("custom_count", 0)
        for (k in 0 until customCount) {
            val title = prefs.getString("custom_$k", "")?.trim().orEmpty()
            if (title.isEmpty()) continue
            val checked = prefs.getBoolean("custom_check_$k", false)
            taskDao.insert(
                Task(
                    title = title,
                    isRecurring = true,
                    isCompleted = checked,
                    completedAt = null,
                    sortOrder = order++
                )
            )
        }
        val savedDay = prefs.getString("saved_day", null)
        settings.setLastActiveDay(savedDay ?: todayKey())
    }

    companion object {
        private const val LEGACY_PREFS_NAME = "daily_discipline"
    }
}
