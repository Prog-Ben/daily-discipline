package com.daily.discipline.data

/**
 * Resolved manual-entry values, as returned by [TimeRepository.resolveManualEntry].
 */
data class ResolvedManualEntry(val endMillis: Long, val durationMillis: Long)

/**
 * Result of adding or editing a manual time entry. The UI phase shows
 * [Invalid.reason] to the user; a [Success] carries the saved row id.
 */
sealed interface ManualEntryResult {
    data class Success(val sessionId: Long) : ManualEntryResult
    data class Invalid(val reason: String) : ManualEntryResult
}

/**
 * Pure interval check, kept top-level so it can be unit-tested without a
 * database: two half-open spans [startA, endA) and [startB, endB) overlap
 * when each one starts before the other ends. Touching spans (one ends
 * exactly when the other starts) do NOT overlap.
 */
fun intervalsOverlap(startA: Long, endA: Long, startB: Long, endB: Long): Boolean =
    startA < endB && startB < endA

/**
 * Single place that owns time-tracking data.
 *
 * - Stopwatch: Start / Pause / Resume / Stop / Discard. State lives in
 *   the [ActiveTimer] row, so the timer survives the app closing or the
 *   device restarting. Elapsed time is always computed from timestamps
 *   (see [ActiveTimer.elapsedMillis]); nothing ticks in the background.
 *   Stopping the timer writes one finished [TimeSession] whose
 *   [TimeSession.durationMillis] is the tracked time (pauses excluded).
 * - Manual entries: validated before saving (end after start, no negative
 *   durations, end and duration must agree when both are given).
 * - Overlaps are never silently merged or deleted. [findOverlappingSessions]
 *   lets the UI warn the user; [Insights] totals use an interval union so
 *   overlapping sessions are never double-counted.
 *
 * Wiring (UI phase): MainActivity builds this database exactly the way it
 * builds AppDatabase today:
 * ```
 * val timeDatabase = Room.databaseBuilder(
 *     applicationContext, TimeDatabase::class.java, "daily-discipline-time.db"
 * ).build()
 * val timeRepository = TimeRepository(timeDatabase, settings)
 * ```
 * The [SettingsStore] is only read for the daily reset time, so session
 * day keys follow the same app-day boundary as the task rollover.
 * No changes to AppDatabase, TaskRepository, or the Phase 1 build are
 * needed. Everything stays on the device; no accounts, no network.
 */
class TimeRepository(
    private val db: TimeDatabase,
    private val settings: SettingsStore
) {

    private val sessionDao = db.timeSessionDao()
    private val timerDao = db.activeTimerDao()

    // ------------------------------------------------------------------
    // Reads — live lists the Time/Insights screens will observe.
    // ------------------------------------------------------------------

    /** Live sessions for one local day ("yyyy-MM-dd"), earliest first. */
    fun sessionsForDay(dayKey: String) = sessionDao.getSessionsForDay(dayKey)

    /** Live sessions in a day range (inclusive). */
    fun sessionsInRange(startDayKey: String, endDayKey: String) =
        sessionDao.getSessionsInRange(startDayKey, endDayKey)

    /** Live sessions ever linked to one task. */
    fun sessionsForTask(taskId: Long) = sessionDao.getSessionsForTask(taskId)

    /** Live sessions in one category, newest first. */
    fun sessionsByCategory(category: String) = sessionDao.getSessionsByCategory(category)

    /** Live view of the active stopwatch, or null when no timer runs. */
    val activeTimer = timerDao.getTimer()

    /** One-shot read of the active stopwatch, or null when none exists. */
    suspend fun activeTimerOnce(): ActiveTimer? = timerDao.getTimerOnce()

    /** One-shot read of one day's sessions, earliest first. */
    suspend fun sessionsForDayOnce(dayKey: String): List<TimeSession> =
        sessionDao.getSessionsForDayOnce(dayKey)

    /** Fast raw total for one day (sums durations; see the DAO note). */
    suspend fun totalTimeForDay(dayKey: String): Long =
        sessionDao.getTotalTimeForDay(dayKey) ?: 0L

    /** Per-category totals for a day range (inclusive). */
    suspend fun totalsByCategory(startDayKey: String, endDayKey: String): List<CategoryTotal> =
        sessionDao.getTotalsByCategory(startDayKey, endDayKey)

    // ------------------------------------------------------------------
    // Stopwatch
    // ------------------------------------------------------------------

    /**
     * Starts a stopwatch. Returns false (and does nothing) when a timer
     * is already active — the UI must stop or discard the current timer
     * first. A timer may be linked to a task or stand alone.
     */
    suspend fun startTimer(
        activityName: String,
        category: String,
        taskId: Long? = null,
        description: String? = null
    ): Boolean {
        if (timerDao.getTimerOnce() != null) return false
        val name = activityName.trim()
        if (name.isEmpty()) return false
        val now = System.currentTimeMillis()
        timerDao.save(
            ActiveTimer(
                taskId = taskId,
                activityName = name,
                category = TimeCategories.normalize(category),
                sessionStartedAtMillis = now,
                stretchStartedAtMillis = now,
                accumulatedMillis = 0L,
                isPaused = false,
                pausedAtMillis = null,
                description = description?.trim().takeUnless { it.isNullOrEmpty() }
            )
        )
        return true
    }

    /**
     * Pauses the running timer: the current stretch is added to the
     * accumulated total and the elapsed time freezes. Returns false when
     * there is no timer or it is already paused.
     */
    suspend fun pauseTimer(): Boolean {
        val timer = timerDao.getTimerOnce() ?: return false
        if (timer.isPaused) return false
        val now = System.currentTimeMillis()
        timerDao.save(
            timer.copy(
                accumulatedMillis = timer.accumulatedMillis +
                    maxOf(0L, now - timer.stretchStartedAtMillis),
                isPaused = true,
                pausedAtMillis = now
            )
        )
        return true
    }

    /**
     * Resumes a paused timer: a fresh stretch starts now, the accumulated
     * total is kept. Returns false when there is no timer or it is not
     * paused.
     */
    suspend fun resumeTimer(): Boolean {
        val timer = timerDao.getTimerOnce() ?: return false
        if (!timer.isPaused) return false
        timerDao.save(
            timer.copy(
                stretchStartedAtMillis = System.currentTimeMillis(),
                isPaused = false,
                pausedAtMillis = null
            )
        )
        return true
    }

    /**
     * Stops the timer and saves it as a finished [TimeSession]. The saved
     * duration is the tracked time (pauses excluded); the wall-clock span
     * is [ActiveTimer.sessionStartedAtMillis] to now. Returns null when
     * there is no active timer. The timer row is always cleared, even if
     * the tracked time is zero.
     */
    suspend fun stopTimer(): TimeSession? {
        val timer = timerDao.getTimerOnce() ?: return null
        val now = System.currentTimeMillis()
        val duration = timer.elapsedMillis(now)
        val session = TimeSession(
            taskId = timer.taskId,
            activityName = timer.activityName,
            category = timer.category,
            dayKey = dayKeyOf(timer.sessionStartedAtMillis),
            startMillis = timer.sessionStartedAtMillis,
            endMillis = now,
            durationMillis = duration,
            description = timer.description
        )
        sessionDao.insert(session)
        timerDao.clear()
        return session
    }

    /**
     * Discards the active timer without saving a session. Returns false
     * when there is no timer to discard.
     */
    suspend fun discardTimer(): Boolean {
        if (timerDao.getTimerOnce() == null) return false
        timerDao.clear()
        return true
    }

    // ------------------------------------------------------------------
    // Manual entries
    // ------------------------------------------------------------------

    /**
     * Public form of the manual-entry validation, for the UI's overlap
     * pre-check: the dialog resolves the user's start/end-or-duration
     * inputs first, asks for overlapping sessions with the resolved end
     * time, and only then saves. Returns the resolved values plus a null
     * error when valid, or null plus a human-readable reason when
     * invalid. Same rules as [validateManualEntry]; single source of
     * truth, so the dialog can never drift from the save path.
     */
    suspend fun resolveManualEntry(
        activityName: String,
        dayKey: String,
        startMillis: Long,
        endMillis: Long?,
        durationMillis: Long?
    ): Pair<ResolvedManualEntry?, String?> {
        val (entry, error) = validateManualEntry(
            activityName, dayKey, startMillis, endMillis, durationMillis
        )
        return (entry?.let { ResolvedManualEntry(it.endMillis, it.durationMillis) }) to error
    }

    /** Validated manual-entry values: resolved end time and duration. */
    private data class ValidatedEntry(val endMillis: Long, val durationMillis: Long)

    /**
     * Shared validation for manual entries. Returns the resolved values
     * plus a null error when valid, or null plus a human-readable reason
     * when invalid. Callers trim the activity name before saving.
     */
    private suspend fun validateManualEntry(
        activityName: String,
        dayKey: String,
        startMillis: Long,
        endMillis: Long?,
        durationMillis: Long?
    ): Pair<ValidatedEntry?, String?> {
        if (activityName.trim().isEmpty()) {
            return null to "Activity name is empty."
        }
        if (dayKeyOf(startMillis) != dayKey) {
            return null to "The start time does not fall on $dayKey."
        }
        return when {
            endMillis != null && durationMillis != null -> {
                if (endMillis <= startMillis) {
                    null to "End time must be after the start time."
                } else if (durationMillis <= 0L) {
                    null to "Duration must be longer than zero."
                } else if (
                    kotlin.math.abs(durationMillis - (endMillis - startMillis)) > 60_000L
                ) {
                    // Both given: they must agree within one minute.
                    null to "End time and duration do not match."
                } else {
                    ValidatedEntry(endMillis, durationMillis) to null
                }
            }
            endMillis != null -> {
                if (endMillis <= startMillis) {
                    null to "End time must be after the start time."
                } else {
                    ValidatedEntry(endMillis, endMillis - startMillis) to null
                }
            }
            durationMillis != null -> {
                if (durationMillis <= 0L) {
                    null to "Duration must be longer than zero."
                } else {
                    ValidatedEntry(startMillis + durationMillis, durationMillis) to null
                }
            }
            else -> null to "Give an end time or a duration."
        }
    }

    /**
     * Saves a manual time entry. The caller supplies the date ([dayKey]),
     * a start time, and either an end time or a duration (or both).
     *
     * Validation — an entry is rejected ([ManualEntryResult.Invalid]) when:
     * - the activity name is blank;
     * - the start time is not on [dayKey] (the entry belongs to the day
     *   its start falls on; a session may still cross midnight);
     * - the end time is missing and no duration was given;
     * - the end time is not after the start time;
     * - the duration is zero or negative;
     * - both end time and duration are given and they disagree by more
     *   than one minute.
     *
     * Overlapping an existing session is NOT a rejection: the brief only
     * forbids double-counting overlaps, and the UI warns about them via
     * [findOverlappingSessions] instead of blocking the save.
     */
    suspend fun addManualSession(
        activityName: String,
        category: String,
        dayKey: String,
        startMillis: Long,
        endMillis: Long? = null,
        durationMillis: Long? = null,
        taskId: Long? = null,
        description: String? = null
    ): ManualEntryResult {
        val (entry, error) = validateManualEntry(
            activityName, dayKey, startMillis, endMillis, durationMillis
        )
        if (entry == null) {
            return ManualEntryResult.Invalid(error ?: "Invalid entry.")
        }
        val id = sessionDao.insert(
            TimeSession(
                taskId = taskId,
                activityName = activityName.trim(),
                category = TimeCategories.normalize(category),
                dayKey = dayKey,
                startMillis = startMillis,
                endMillis = entry.endMillis,
                durationMillis = entry.durationMillis,
                description = description?.trim().takeUnless { it.isNullOrEmpty() }
            )
        )
        return ManualEntryResult.Success(id)
    }

    /**
     * Edits a finished session with the same validation as
     * [addManualSession]. The row is updated in place, so its id and
     * creation time stay stable in history. Running sessions (no end
     * time) cannot be edited here — stop the timer first.
     */
    suspend fun editSession(
        session: TimeSession,
        activityName: String,
        category: String,
        dayKey: String,
        startMillis: Long,
        endMillis: Long,
        taskId: Long? = null,
        description: String? = null
    ): ManualEntryResult {
        if (session.endMillis == null) {
            return ManualEntryResult.Invalid(
                "A running session cannot be edited. Stop the timer first."
            )
        }
        val (entry, error) = validateManualEntry(
            activityName, dayKey, startMillis, endMillis, null
        )
        if (entry == null) {
            return ManualEntryResult.Invalid(error ?: "Invalid entry.")
        }
        sessionDao.update(
            session.copy(
                taskId = taskId,
                activityName = activityName.trim(),
                category = TimeCategories.normalize(category),
                dayKey = dayKey,
                startMillis = startMillis,
                endMillis = entry.endMillis,
                durationMillis = entry.durationMillis,
                description = description?.trim().takeUnless { it.isNullOrEmpty() }
            )
        )
        return ManualEntryResult.Success(session.id)
    }

    /** Deletes a session. Its task and history are untouched. */
    suspend fun deleteSession(session: TimeSession) {
        sessionDao.delete(session)
    }

    // ------------------------------------------------------------------
    // Overlaps
    // ------------------------------------------------------------------

    /**
     * Sessions on [dayKey] whose span intersects [startMillis, endMillis).
     * Pass the id of the session being edited as [excludeId] (or -1 when
     * adding a new one). The UI calls this before saving a manual entry
     * to warn "this overlaps X" — it never blocks the save, because the
     * brief's rule is about not double-counting, and [Insights] totals
     * resolve overlaps with an interval union.
     */
    suspend fun findOverlappingSessions(
        dayKey: String,
        startMillis: Long,
        endMillis: Long,
        excludeId: Long = -1L
    ): List<TimeSession> =
        sessionDao.findOverlapping(dayKey, startMillis, endMillis, excludeId)

    /** Pure check for the UI: do these two spans overlap? */
    fun spansOverlap(startA: Long, endA: Long, startB: Long, endB: Long): Boolean =
        intervalsOverlap(startA, endA, startB, endB)

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    /**
     * App-day key ("yyyy-MM-dd") for an epoch-millis timestamp, using
     * the configured reset time — the same boundary the task rollover
     * uses, so a session started at 01:00 with a 04:00 reset belongs
     * to the previous app day, exactly like its tasks do.
     */
    private suspend fun dayKeyOf(millis: Long): String =
        appDayKey(millis, settings.resetHour(), settings.resetMinute())
}
