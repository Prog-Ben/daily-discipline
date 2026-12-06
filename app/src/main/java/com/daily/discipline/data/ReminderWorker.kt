package com.daily.discipline.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.room.Room
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.daily.discipline.MainActivity

/**
 * The background worker that actually shows a reminder notification.
 *
 * Four kinds, decided by [KEY_KIND] in the input data:
 * - [ReminderKind.TASK]: a one-time reminder for one task. The stored
 *   row is deleted after it fires, so it never repeats.
 * - [ReminderKind.DAILY]: a gentle nudge to check in on today's tasks.
 * - [ReminderKind.MORNING_SUMMARY]: "Good morning" with today's real
 *   task count, read from the tasks database at fire time — never a
 *   number baked in at schedule time, which would be stale by morning.
 * - [ReminderKind.EVENING_REVIEW]: how many of today's tasks were
 *   actually completed, again read live at fire time.
 *
 * The notification text is always honest: if the tasks database cannot
 * be read (it should not happen, but the worker must never crash), the
 * summary falls back to plain text with no numbers at all, rather than
 * guessing. A notification with no numbers is better than a wrong one.
 *
 * Timing is WorkManager timing, not an exact alarm: on a battery-
 * optimized device a reminder may arrive a few minutes late. That is
 * the price of respecting Android's battery rules (brief section 11),
 * and the text never promises an exact minute.
 *
 * The small icon is a system drawable for now — the project has no
 * launcher icon assets yet. The branding step should replace it with
 * the app's own icon.
 */
class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val kindName = inputData.getString(KEY_KIND) ?: return Result.success()
        val kind = try {
            ReminderKind.valueOf(kindName)
        } catch (e: IllegalArgumentException) {
            return Result.success()
        }

        ensureReminderChannel(applicationContext)

        when (kind) {
            ReminderKind.TASK -> {
                val taskId = inputData.getLong(KEY_TASK_ID, -1L)
                val taskTitle = inputData.getString(KEY_TASK_TITLE)
                    ?: return Result.success()
                postNotification(
                    notificationId = taskNotificationId(taskId),
                    title = "Daily Discipline",
                    text = "Reminder: $taskTitle"
                )
                // One-time: the stored definition is done, remove it so
                // it can never fire twice.
                if (taskId >= 0) {
                    runCatching {
                        val db = Room.databaseBuilder(
                            applicationContext,
                            ReminderDatabase::class.java,
                            "daily-discipline-reminders.db"
                        ).build()
                        try {
                            db.reminderDao().deleteTaskReminder(
                                ReminderKind.TASK,
                                taskId
                            )
                        } finally {
                            db.close()
                        }
                    }
                }
            }
            ReminderKind.DAILY -> {
                postNotification(
                    notificationId = NOTIFICATION_ID_DAILY,
                    title = "Daily Discipline",
                    text = "A gentle nudge — check in on today's tasks."
                )
            }
            ReminderKind.MORNING_SUMMARY -> {
                val counts = readTodayCounts()
                val text = if (counts == null) {
                    "Good morning — a fresh day to build your discipline."
                } else if (counts.first == 0) {
                    "Good morning — no tasks yet today. Add one when you're ready."
                } else {
                    "Good morning — you have ${counts.first} tasks today."
                }
                postNotification(
                    notificationId = NOTIFICATION_ID_MORNING,
                    title = "Good morning",
                    text = text
                )
            }
            ReminderKind.EVENING_REVIEW -> {
                val counts = readTodayCounts()
                val text = if (counts == null) {
                    "Evening review — take a moment to look at today's progress."
                } else if (counts.first == 0) {
                    "Evening review — no tasks today."
                } else {
                    "Evening review — you completed ${counts.second} of " +
                        "${counts.first} tasks today."
                }
                postNotification(
                    notificationId = NOTIFICATION_ID_EVENING,
                    title = "Evening review",
                    text = text
                )
            }
        }
        return Result.success()
    }

    /**
     * Today's (total tasks, completed tasks), read live from the tasks
     * database. Null when the database cannot be read — the caller
     * falls back to number-free text instead of guessing.
     */
    private suspend fun readTodayCounts(): Pair<Int, Int>? {
        return runCatching {
            val db = Room.databaseBuilder(
                applicationContext,
                AppDatabase::class.java,
                "daily-discipline.db"
            ).build()
            try {
                val tasks = db.taskDao().getTasksOnce()
                tasks.size to tasks.count { it.isCompleted }
            } finally {
                db.close()
            }
        }.getOrNull()
    }

    private fun postNotification(notificationId: Int, title: String, text: String) {
        val openApp = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            0,
            openApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(applicationContext)
                .notify(notificationId, notification)
        }
        // If notifications are blocked (e.g. permission not granted on
        // Android 13+), notify() simply shows nothing — no crash, and
        // the work still succeeds. The permission flow belongs to the
        // UI step; the worker never asks for anything itself.
    }

    companion object {
        const val CHANNEL_ID = "daily_discipline_reminders"
        const val KEY_KIND = "kind"
        const val KEY_TASK_ID = "task_id"
        const val KEY_TASK_TITLE = "task_title"
        const val KEY_REMINDER_ID = "reminder_id"

        const val NOTIFICATION_ID_DAILY = 2001
        const val NOTIFICATION_ID_MORNING = 2002
        const val NOTIFICATION_ID_EVENING = 2003
        private const val NOTIFICATION_ID_TASK_BASE = 10000

        /** Stable notification id for one task, so repeats replace rather than stack. */
        fun taskNotificationId(taskId: Long): Int =
            NOTIFICATION_ID_TASK_BASE + (taskId % 1000L).toInt()

        /**
         * Creates the notification channel (Android 8+). Safe to call
         * often — creating an existing channel is a no-op.
         */
        fun ensureReminderChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Reminders",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Task reminders and daily summaries"
            }
            manager.createNotificationChannel(channel)
        }
    }
}
