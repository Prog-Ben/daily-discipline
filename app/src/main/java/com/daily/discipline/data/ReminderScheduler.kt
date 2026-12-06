package com.daily.discipline.data

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Owns all reminder scheduling, on top of WorkManager.
 *
 * Every schedule call first checks the user's master switch
 * ([SettingsStore.notificationsEnabled]): if notifications are off,
 * scheduling is a silent no-op and nothing is enqueued — the
 * preference is the single source of truth, and no reminder is ever
 * scheduled against the user's stated choice.
 *
 * Unique work names mean rescheduling never duplicates: scheduling
 * the same reminder again replaces the old request instead of
 * stacking a second one.
 *
 * Two stores are involved, deliberately:
 * - [ReminderDatabase] holds the *definitions* (what the user asked
 *   for). The Settings UI reads them to show the current setup, and
 *   [rescheduleAll] rebuilds live work from them.
 * - WorkManager's own store holds the *live schedule*. It survives
 *   app restarts and device reboots on its own, so a scheduled
 *   reminder does not depend on the app being open.
 *
 * Timing is WorkManager timing, not an exact alarm. A reminder may
 * arrive a few minutes late on a battery-optimized device; that is
 * the documented trade-off of respecting Android's battery rules
 * (brief section 11). Nothing here uses an exact alarm or a
 * foreground service.
 */
class ReminderScheduler(
    context: Context,
    private val settings: SettingsStore,
    private val database: ReminderDatabase
) {

    private val appContext = context.applicationContext
    private val workManager: WorkManager get() = WorkManager.getInstance(appContext)
    private val dao: ReminderDao get() = database.reminderDao()

    /**
     * Ids of tasks that currently have a one-time reminder set. The
     * Today screen reads this to show "Cancel reminder" in a task's
     * menu only when there is actually something to cancel.
     */
    val taskReminderIds: Flow<Set<Long>> = dao.getAll().map { rows ->
        rows.filter { it.kind == ReminderKind.TASK && it.taskId != null }
            .map { it.taskId!! }
            .toSet()
    }

    /**
     * Currently set times for the three recurring reminders, by kind.
     * The Settings screen reads this to show each time or "Not set".
     * Absent means the user never set that reminder.
     */
    val recurringReminderTimes: Flow<Map<ReminderKind, Pair<Int, Int>>> =
        dao.getAll().map { rows ->
            rows.filter { it.kind != ReminderKind.TASK }
                .mapNotNull { row ->
                    val hour = row.hour
                    val minute = row.minute
                    if (hour != null && minute != null) {
                        row.kind to (hour to minute)
                    } else {
                        null
                    }
                }
                .toMap()
        }

    /** Schedules a one-time reminder for one task. False when it was not scheduled. */
    suspend fun scheduleTaskReminder(
        taskId: Long,
        taskTitle: String,
        triggerMillis: Long,
        existingId: Long = 0
    ): Boolean {
        if (!settings.notificationsEnabled.first()) return false
        val delay = triggerMillis - System.currentTimeMillis()
        if (delay <= 0) return false
        val reminder = Reminder(
            id = existingId,
            kind = ReminderKind.TASK,
            taskId = taskId,
            taskTitle = taskTitle,
            triggerMillis = triggerMillis,
            enabled = true
        )
        val rowId = dao.upsert(reminder)
        val input = Data.Builder()
            .putString(ReminderWorker.KEY_KIND, ReminderKind.TASK.name)
            .putLong(ReminderWorker.KEY_TASK_ID, taskId)
            .putString(ReminderWorker.KEY_TASK_TITLE, taskTitle)
            .putLong(ReminderWorker.KEY_REMINDER_ID, rowId)
            .build()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()
        workManager.enqueueUniqueWork(
            taskWorkName(taskId),
            ExistingWorkPolicy.REPLACE,
            request
        )
        ReminderWorker.ensureReminderChannel(appContext)
        return true
    }

    /** Cancels one task's reminder, if any. */
    suspend fun cancelTaskReminder(taskId: Long) {
        workManager.cancelUniqueWork(taskWorkName(taskId))
        dao.deleteTaskReminder(ReminderKind.TASK, taskId)
    }

    /** Daily reminder at a fixed time of day. False when it was not scheduled. */
    suspend fun scheduleDailyReminder(hour: Int, minute: Int): Boolean =
        scheduleRecurring(
            kind = ReminderKind.DAILY,
            workName = DAILY_WORK_NAME,
            hour = hour,
            minute = minute
        )

    /** Morning summary at a fixed time of day. False when it was not scheduled. */
    suspend fun scheduleMorningSummary(hour: Int, minute: Int): Boolean =
        scheduleRecurring(
            kind = ReminderKind.MORNING_SUMMARY,
            workName = MORNING_WORK_NAME,
            hour = hour,
            minute = minute
        )

    /** Evening review at a fixed time of day. False when it was not scheduled. */
    suspend fun scheduleEveningReview(hour: Int, minute: Int): Boolean =
        scheduleRecurring(
            kind = ReminderKind.EVENING_REVIEW,
            workName = EVENING_WORK_NAME,
            hour = hour,
            minute = minute
        )

    suspend fun cancelDailyReminder() {
        workManager.cancelUniqueWork(DAILY_WORK_NAME)
        dao.deleteByKind(ReminderKind.DAILY)
    }

    suspend fun cancelMorningSummary() {
        workManager.cancelUniqueWork(MORNING_WORK_NAME)
        dao.deleteByKind(ReminderKind.MORNING_SUMMARY)
    }

    suspend fun cancelEveningReview() {
        workManager.cancelUniqueWork(EVENING_WORK_NAME)
        dao.deleteByKind(ReminderKind.EVENING_REVIEW)
    }

    /**
     * Cancels every reminder — all recurring schedules and every
     * one-time task reminder — and clears the stored definitions.
     * Used when the user turns notifications off.
     */
    suspend fun cancelAllReminders() {
        val rows = dao.getAllOnce()
        for (row in rows) {
            if (row.kind == ReminderKind.TASK && row.taskId != null) {
                workManager.cancelUniqueWork(taskWorkName(row.taskId))
            }
        }
        workManager.cancelUniqueWork(DAILY_WORK_NAME)
        workManager.cancelUniqueWork(MORNING_WORK_NAME)
        workManager.cancelUniqueWork(EVENING_WORK_NAME)
        dao.deleteAll()
    }

    /**
     * Rebuilds live work from every stored, enabled definition.
     * Used when the user turns notifications back on: the definitions
     * survived in [ReminderDatabase] while the work itself was
     * cancelled. Stale one-time reminders (their moment already
     * passed) are dropped instead of firing late.
     */
    suspend fun rescheduleAll() {
        if (!settings.notificationsEnabled.first()) return
        val rows = dao.getAllOnce()
        for (row in rows) {
            if (!row.enabled) continue
            when (row.kind) {
                ReminderKind.TASK -> {
                    val trigger = row.triggerMillis
                    val title = row.taskTitle
                    if (row.taskId != null && trigger != null && title != null) {
                        if (trigger <= System.currentTimeMillis()) {
                            // Its moment already passed: drop it rather
                            // than firing late.
                            dao.delete(row)
                        } else {
                            scheduleTaskReminder(
                                row.taskId,
                                title,
                                trigger,
                                existingId = row.id
                            )
                        }
                    } else {
                        // Unusable definition (no task, time or title):
                        // drop it rather than scheduling a broken reminder.
                        dao.delete(row)
                    }
                }
                ReminderKind.DAILY -> {
                    if (row.hour != null && row.minute != null) {
                        scheduleDailyReminder(row.hour, row.minute)
                    }
                }
                ReminderKind.MORNING_SUMMARY -> {
                    if (row.hour != null && row.minute != null) {
                        scheduleMorningSummary(row.hour, row.minute)
                    }
                }
                ReminderKind.EVENING_REVIEW -> {
                    if (row.hour != null && row.minute != null) {
                        scheduleEveningReview(row.hour, row.minute)
                    }
                }
            }
        }
    }

    private suspend fun scheduleRecurring(
        kind: ReminderKind,
        workName: String,
        hour: Int,
        minute: Int
    ): Boolean {
        if (!settings.notificationsEnabled.first()) return false
        if (hour !in 0..23 || minute !in 0..59) return false
        dao.deleteByKind(kind)
        dao.upsert(
            Reminder(kind = kind, hour = hour, minute = minute, enabled = true)
        )
        val input = Data.Builder()
            .putString(ReminderWorker.KEY_KIND, kind.name)
            .build()
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delayUntilNext(hour, minute), TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()
        workManager.enqueueUniquePeriodicWork(
            workName,
            ExistingPeriodicWorkPolicy.REPLACE,
            request
        )
        ReminderWorker.ensureReminderChannel(appContext)
        return true
    }

    companion object {
        const val DAILY_WORK_NAME = "daily_discipline_daily_reminder"
        const val MORNING_WORK_NAME = "daily_discipline_morning_summary"
        const val EVENING_WORK_NAME = "daily_discipline_evening_review"

        fun taskWorkName(taskId: Long): String =
            "daily_discipline_task_reminder_$taskId"

        /**
         * Millis from now until the next occurrence of a local time of
         * day — today if it is still ahead, otherwise tomorrow. Uses
         * Calendar, like the rest of the project (no java.time, so no
         * desugaring is needed at minSdk 23).
         */
        fun delayUntilNext(hour: Int, minute: Int): Long {
            val now = System.currentTimeMillis()
            val next = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
            }
            return maxOf(60_000L, next.timeInMillis - now)
        }
    }
}
