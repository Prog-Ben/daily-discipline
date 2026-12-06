package com.daily.discipline.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** What kind of reminder a stored row describes. */
enum class ReminderKind {
    /** One-time reminder for a single task, at a fixed moment. */
    TASK,
    /** Daily reminder at a chosen time of day. */
    DAILY,
    /** Morning summary at a chosen time of day. */
    MORNING_SUMMARY,
    /** Evening review at a chosen time of day. */
    EVENING_REVIEW
}

/**
 * One stored reminder definition.
 *
 * This row is the *definition* — what the user asked for and what the
 * Settings UI shows. The live schedule itself is the WorkManager
 * request ([ReminderScheduler] enqueues); this row is what the
 * scheduler rebuilds work from after the user turns notifications
 * back on, and what the worker deletes after a one-time reminder fires.
 *
 * Fields:
 * - [kind] + [taskId]/[taskTitle] identify a one-time task reminder.
 * - [triggerMillis] is the fixed moment for a [ReminderKind.TASK]
 *   reminder (epoch millis, device timezone).
 * - [hour]/[minute] are the time of day for the recurring kinds
 *   ([ReminderKind.DAILY], [ReminderKind.MORNING_SUMMARY],
 *   [ReminderKind.EVENING_REVIEW]).
 * - [enabled] false means the row is kept but nothing is scheduled
 *   for it (e.g. the user turned notifications off).
 *
 * Everything stays on the device. No reminder ever leaves the phone.
 */
@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: ReminderKind,
    val taskId: Long? = null,
    val taskTitle: String? = null,
    val triggerMillis: Long? = null,
    val hour: Int? = null,
    val minute: Int? = null,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
