package com.daily.discipline.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Insights and statistics — PURE functions over Room data (brief
 * sections 09 and 10). Nothing here touches the database, the clock, or
 * the network: callers pass in the rows they loaded (usually via
 * [TimeRepository] and [TaskRepository] / [DayRecordDao]) and get plain
 * results back. That makes every function unit-testable without Android.
 *
 * The one rule that shapes this whole file: NEVER INVENT HISTORY.
 * Every function that works on a day or a period returns null (or omits
 * the day from its map) when that day has no records. A missing day
 * renders as "no data" on screen — never as 0%.
 *
 * Overlap rule (brief section 09): overlapping time sessions are never
 * double-counted. [totalTrackedTime] and friends resolve overlaps with
 * an overlap-aware total (see the note on [overlapAwareTotal]).
 */

// ------------------------------------------------------------------
// Result types
// ------------------------------------------------------------------

/** Completion for one day. Null is never used for this type — see the nullable returns instead. */
data class DayStats(
    val dayKey: String,
    val totalTasks: Int,
    val completedTasks: Int
) {
    val completionPercent: Int get() = completionPercent(totalTasks, completedTasks)
    val hasData: Boolean get() = totalTasks > 0
}

/** Completion for a period (a week, a month, any day range). */
data class PeriodStats(
    /** Every day in the period, including days with no data. */
    val dayKeys: List<String>,
    /** How many of those days actually have records. */
    val daysWithData: Int,
    val totalTasks: Int,
    val completedTasks: Int
) {
    val completionPercent: Int get() = completionPercent(totalTasks, completedTasks)
    val hasData: Boolean get() = daysWithData > 0
}

/** Planned vs actual time for one task or activity. */
data class PlannedVsActual(
    val taskId: Long?,
    val activityName: String,
    /** Planned milliseconds, or null when the task has no target. */
    val plannedMillis: Long?,
    val actualMillis: Long
) {
    /** Tracked minus planned; negative means under target. Null without a target. */
    val differenceMillis: Long? get() = plannedMillis?.let { actualMillis - it }
    val metTarget: Boolean get() = plannedMillis != null && actualMillis >= plannedMillis
}

/** Study and work totals for a range. */
data class StudyWorkStats(
    val studyMillis: Long,
    val workMillis: Long
) {
    val combinedMillis: Long get() = studyMillis + workMillis
}

// ------------------------------------------------------------------
// Completion percentages
// ------------------------------------------------------------------

/** Integer percent, 0 when there is nothing to count. */
fun completionPercent(total: Int, completed: Int): Int =
    if (total <= 0) 0 else (completed * 100 / total)

/**
 * Completion for one past day, from its [DayRecord] snapshots.
 * Returns null when the day has no records (no data — not 0%).
 */
fun completionFromRecords(dayKey: String, records: List<DayRecord>): DayStats? {
    if (records.isEmpty()) return null
    return DayStats(
        dayKey = dayKey,
        totalTasks = records.size,
        completedTasks = records.count { it.completed }
    )
}

/**
 * Completion for today, from the live [Task] list (today has no
 * [DayRecord] rows yet — they are written at the midnight rollover).
 * Returns null when the task list is empty.
 */
fun completionFromTasks(dayKey: String, tasks: List<Task>): DayStats? {
    if (tasks.isEmpty()) return null
    return DayStats(
        dayKey = dayKey,
        totalTasks = tasks.size,
        completedTasks = tasks.count { it.isCompleted }
    )
}

/**
 * Completion for a period. [dayKeys] is every day in the period;
 * [recordsByDay] maps day keys to their [DayRecord] rows (days with no
 * records are simply absent from the map). Returns null when NO day in
 * the period has records.
 */
fun periodCompletion(
    dayKeys: List<String>,
    recordsByDay: Map<String, List<DayRecord>>
): PeriodStats? {
    var total = 0
    var completed = 0
    var daysWithData = 0
    for (key in dayKeys) {
        val records = recordsByDay[key] ?: continue
        if (records.isEmpty()) continue
        daysWithData++
        total += records.size
        completed += records.count { it.completed }
    }
    if (daysWithData == 0) return null
    return PeriodStats(
        dayKeys = dayKeys,
        daysWithData = daysWithData,
        totalTasks = total,
        completedTasks = completed
    )
}

/** Narrows a day->records map to a day range (inclusive). */
fun recordsForRange(
    recordsByDay: Map<String, List<DayRecord>>,
    startDayKey: String,
    endDayKey: String
): Map<String, List<DayRecord>> =
    recordsByDay.filterKeys { it in startDayKey..endDayKey }

// ------------------------------------------------------------------
// Streaks
// ------------------------------------------------------------------

/**
 * A day "qualifies" for a streak when its completion percent reaches
 * [minPercent] (default 1: at least one task done). Days with no records
 * never qualify.
 */
fun streakDayQualifies(
    dayKey: String,
    recordsByDay: Map<String, List<DayRecord>>,
    minPercent: Int = 1
): Boolean {
    val stats = completionFromRecords(dayKey, recordsByDay[dayKey].orEmpty())
        ?: return false
    return stats.completionPercent >= minPercent
}

/**
 * Current streak: consecutive qualifying days ending today — or ending
 * yesterday when today has not qualified yet (today is not over, so an
 * unfinished today does not break the streak; only a past day that
 * failed to qualify does). Returns 0 when neither today nor yesterday
 * qualifies.
 */
fun currentStreak(
    recordsByDay: Map<String, List<DayRecord>>,
    todayKey: String,
    minPercent: Int = 1
): Int {
    var day = todayKey
    if (!streakDayQualifies(day, recordsByDay, minPercent)) {
        day = addDays(day, -1)
    }
    var streak = 0
    while (streakDayQualifies(day, recordsByDay, minPercent)) {
        streak++
        day = addDays(day, -1)
    }
    return streak
}

/**
 * Best streak: the longest run of consecutive qualifying days anywhere
 * in the recorded history. A missing day (no records) or a day that did
 * not qualify breaks a run.
 */
fun bestStreak(
    recordsByDay: Map<String, List<DayRecord>>,
    minPercent: Int = 1
): Int {
    val days = recordsByDay.keys.sorted()
    var best = 0
    var run = 0
    var prev: String? = null
    for (day in days) {
        if (streakDayQualifies(day, recordsByDay, minPercent)) {
            run = if (prev != null && addDays(prev, 1) == day) run + 1 else 1
            if (run > best) best = run
        } else {
            run = 0
        }
        prev = day
    }
    return best
}

/** Total completed tasks across every recorded day. */
fun totalCompletedTasks(recordsByDay: Map<String, List<DayRecord>>): Int =
    recordsByDay.values.sumOf { records -> records.count { it.completed } }

/**
 * Habit consistency: on what percent of the days where this habit
 * appears in the records was it completed? Returns null when the habit
 * never appears (no data — not 0%). Note: [DayRecord] titles are
 * snapshots, so a renamed habit matches only under its old title for
 * past days.
 */
fun habitConsistency(
    recordsByDay: Map<String, List<DayRecord>>,
    taskTitle: String
): Double? {
    var daysSeen = 0
    var daysDone = 0
    for (records in recordsByDay.values) {
        val record = records.find { it.taskTitle == taskTitle } ?: continue
        daysSeen++
        if (record.completed) daysDone++
    }
    if (daysSeen == 0) return null
    return daysDone.toDouble() / daysSeen * 100.0
}

// ------------------------------------------------------------------
// Time totals — overlap-aware, never double-counted
// ------------------------------------------------------------------

/**
 * Pure interval union: total milliseconds covered by a list of
 * half-open spans [start, end). Overlapping or touching spans merge.
 * Invalid spans (end <= start) are ignored. This is the wall-clock
 * coverage helper; [overlapAwareTotal] below is what session totals use,
 * because a paused stopwatch's tracked time is shorter than its span.
 */
fun mergedTotalMillis(intervals: List<Pair<Long, Long>>): Long {
    val sorted = intervals.filter { it.second > it.first }.sortedBy { it.first }
    var total = 0L
    var curStart: Long? = null
    var curEnd = 0L
    for ((start, end) in sorted) {
        val open = curStart
        if (open == null) {
            curStart = start
            curEnd = end
        } else if (start <= curEnd) {
            if (end > curEnd) curEnd = end
        } else {
            total += curEnd - open
            curStart = start
            curEnd = end
        }
    }
    val open = curStart
    if (open != null) total += curEnd - open
    return total
}

/**
 * Overlap-aware total for finished sessions.
 *
 * The subtlety: a stopwatch session's tracked time ([TimeSession.durationMillis],
 * pauses excluded) can be shorter than its wall-clock span, and pause
 * stretches are not recorded — so an exact per-minute union is impossible
 * when a paused session overlaps another one. The rule used here is the
 * honest approximation:
 * - Sessions that do not overlap contribute exactly their duration.
 * - A group of overlapping sessions contributes min(wall-clock span of
 *   the group, sum of the group's durations). That is never more than the
 *   time actually tracked and never more than the time the group covers,
 *   and it is exact for the common cases (no pauses, or no overlaps).
 */
fun overlapAwareTotal(sessions: List<TimeSession>): Long {
    val finished = sessions.filter { it.isFinished }
    if (finished.isEmpty()) return 0L
    val sorted = finished.sortedBy { it.startMillis }
    var total = 0L
    var groupStart = sorted[0].startMillis
    var groupEnd = sorted[0].endMillis!!
    var groupDurations = sorted[0].durationMillis!!
    for (session in sorted.drop(1)) {
        val end = session.endMillis!!
        val duration = session.durationMillis!!
        if (session.startMillis <= groupEnd) {
            if (end > groupEnd) groupEnd = end
            groupDurations += duration
        } else {
            total += minOf(groupEnd - groupStart, groupDurations)
            groupStart = session.startMillis
            groupEnd = end
            groupDurations = duration
        }
    }
    total += minOf(groupEnd - groupStart, groupDurations)
    return total
}

/**
 * Total tracked time across all given sessions (any range the caller
 * loaded). Running sessions are ignored — they have no final duration.
 */
fun totalTrackedTime(sessions: List<TimeSession>): Long =
    overlapAwareTotal(sessions)

/**
 * Total tracked time for one day. Sessions are grouped by their start
 * day ([TimeSession.dayKey]), matching the DAO's per-day queries — a
 * session that crosses midnight belongs to the day it started on.
 */
fun totalTrackedTimeForDay(dayKey: String, sessions: List<TimeSession>): Long =
    overlapAwareTotal(sessions.filter { it.dayKey == dayKey })

/**
 * Per-day totals, keyed by day. Days with no finished sessions are
 * absent from the map (no data — not 0).
 */
fun totalsByDay(sessions: List<TimeSession>): Map<String, Long> =
    sessions.filter { it.isFinished }
        .groupBy { it.dayKey }
        .mapValues { (_, daySessions) -> overlapAwareTotal(daySessions) }
        .filterValues { it > 0L }

/**
 * Time per category. Each category's total is resolved on its own
 * sessions, so a category total is exact for that category. Note the sum
 * of all categories can exceed [totalTrackedTime] when sessions from
 * different categories overlap — that is expected, not a bug.
 */
fun timeByCategory(sessions: List<TimeSession>): Map<String, Long> =
    sessions.filter { it.isFinished }
        .groupBy { it.category }
        .mapValues { (_, catSessions) -> overlapAwareTotal(catSessions) }
        .filterValues { it > 0L }

/** Study + Work totals for a range (from the sessions the caller loaded). */
fun studyAndWorkStats(sessions: List<TimeSession>): StudyWorkStats {
    val byCategory = timeByCategory(sessions)
    return StudyWorkStats(
        studyMillis = byCategory[TimeCategories.STUDY] ?: 0L,
        workMillis = byCategory[TimeCategories.WORK] ?: 0L
    )
}

// ------------------------------------------------------------------
// Planned vs actual
// ------------------------------------------------------------------

/**
 * Planned vs actual time per task.
 *
 * [targets] maps a task id to its planned duration in milliseconds.
 * The Phase 1 [Task] has no target-duration field yet — the UI phase
 * passes whatever targets exist (an empty map until the Task model grows
 * a target duration in a later phase, which needs an AppDatabase
 * migration). Tasks with sessions but no target appear with
 * [PlannedVsActual.plannedMillis] = null ("no target set").
 */
fun plannedVsActual(
    targets: Map<Long, Long>,
    sessions: List<TimeSession>,
    taskNames: Map<Long, String> = emptyMap()
): List<PlannedVsActual> {
    val byTask = sessions.filter { it.taskId != null && it.isFinished }
        .groupBy { it.taskId!! }
    val ids = (targets.keys + byTask.keys).toSet()
    return ids.map { id ->
        val taskSessions = byTask[id].orEmpty()
        val name = taskNames[id]
            ?: taskSessions.firstOrNull()?.activityName
            ?: "Task $id"
        PlannedVsActual(
            taskId = id,
            activityName = name,
            plannedMillis = targets[id],
            actualMillis = overlapAwareTotal(taskSessions)
        )
    }.sortedBy { it.activityName }
}

// ------------------------------------------------------------------
// Calendar heatmap
// ------------------------------------------------------------------

/**
 * Completion percent for one day, or null when the day has no records.
 * The heatmap shows a day only when this returns non-null.
 */
fun heatmapPercent(
    dayKey: String,
    recordsByDay: Map<String, List<DayRecord>>
): Int? = completionFromRecords(dayKey, recordsByDay[dayKey].orEmpty())
    ?.completionPercent

/**
 * Heatmap data: day key -> completion percent, containing ONLY days with
 * records. Days missing from this map have no data and must render as
 * empty cells, never as 0%.
 */
fun heatmapData(
    recordsByDay: Map<String, List<DayRecord>>
): Map<String, Int> =
    recordsByDay.mapNotNull { (dayKey, records) ->
        completionFromRecords(dayKey, records)?.let { dayKey to it.completionPercent }
    }.toMap()

// ------------------------------------------------------------------
// Day-key date helpers (Calendar-based, like DateUtils — no java.time,
// so no desugaring is needed at minSdk 23)
// ------------------------------------------------------------------

/** Parses a "yyyy-MM-dd" key strictly; null when malformed. */
private fun parseDayKey(dayKey: String): Calendar? {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
    val date = try {
        format.parse(dayKey)
    } catch (e: Exception) {
        null
    } ?: return null
    return Calendar.getInstance().apply { time = date }
}

/** Formats a Calendar as a "yyyy-MM-dd" key. */
private fun formatDayKey(cal: Calendar): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

/** The day key [days] days after [dayKey]; returns [dayKey] unchanged when malformed. */
fun addDays(dayKey: String, days: Int): String {
    val cal = parseDayKey(dayKey) ?: return dayKey
    cal.add(Calendar.DAY_OF_YEAR, days)
    return formatDayKey(cal)
}

/** Every day key from [startDayKey] to [endDayKey] inclusive. Capped at 366 days as a safety net. */
fun dayKeysBetween(startDayKey: String, endDayKey: String): List<String> {
    val keys = mutableListOf<String>()
    var day = startDayKey
    var guard = 0
    while (day <= endDayKey && guard++ < 366) {
        keys.add(day)
        val next = addDays(day, 1)
        if (next == day) break // Malformed input guard.
        day = next
    }
    return keys
}

/**
 * The seven day keys of the week containing [anyDayKey]. Weeks start on
 * [firstDayOfWeek] (default Sunday — the week starts on Sunday in
 * Bangladesh). The UI phase can pass Calendar.MONDAY if Ben prefers it.
 */
fun weekDayKeys(
    anyDayKey: String,
    firstDayOfWeek: Int = Calendar.SUNDAY
): List<String> {
    val cal = parseDayKey(anyDayKey) ?: return listOf(anyDayKey)
    val offset = (cal.get(Calendar.DAY_OF_WEEK) - firstDayOfWeek + 7) % 7
    cal.add(Calendar.DAY_OF_YEAR, -offset)
    val start = formatDayKey(cal)
    return dayKeysBetween(start, addDays(start, 6))
}

// ------------------------------------------------------------------
// Display helper
// ------------------------------------------------------------------

/** "45m", "1h 5m", "2h" — for showing tracked time on the Insights screen. */
fun formatDurationMillis(millis: Long): String {
    if (millis <= 0L) return "0m"
    val totalMinutes = millis / 60_000L
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours <= 0L -> "${minutes}m"
        minutes == 0L -> "${hours}h"
        else -> "${hours}h ${minutes}m"
    }
}
