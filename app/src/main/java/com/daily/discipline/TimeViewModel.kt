package com.daily.discipline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daily.discipline.data.ActiveTimer
import com.daily.discipline.data.ManualEntryResult
import com.daily.discipline.data.SettingsStore
import com.daily.discipline.data.Task
import com.daily.discipline.data.TaskRepository
import com.daily.discipline.data.TimeRepository
import com.daily.discipline.data.TimeSession
import com.daily.discipline.data.appDayKey
import com.daily.discipline.data.millisUntilReset
import com.daily.discipline.data.todayKey
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Result of the manual-entry pre-check the dialog runs before saving:
 * the entry is either invalid, or resolved with the list of sessions it
 * overlaps (empty when there is no overlap). Overlaps never block a
 * save — the dialog warns and lets the user save anyway.
 */
sealed interface ManualEntryPreview {
    data class Invalid(val reason: String) : ManualEntryPreview
    data class Ready(
        val endMillis: Long,
        val durationMillis: Long,
        val overlaps: List<TimeSession>
    ) : ManualEntryPreview
}

/**
 * Owns the Time screen's state.
 *
 * - The active stopwatch and today's sessions as live StateFlows.
 * - The task list, so a stopwatch run can be linked to a task.
 * - Stopwatch actions and manual-entry save/preview. Failures surface
 *   through [timerError] as plain text for the screen to show.
 */
class TimeViewModel(
    private val timeRepository: TimeRepository,
    private val taskRepository: TaskRepository,
    private val settings: SettingsStore
) : ViewModel() {

    val activeTimer: StateFlow<ActiveTimer?> = timeRepository.activeTimer
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /**
     * Today's day key, refreshed by the reset watcher below so the
     * list follows the app day even when the app stays open across
     * the reset moment (same pattern as MainViewModel's task
     * rollover). It starts as the calendar day and is corrected to
     * the reset-aware app day as soon as Settings loads — the two
     * only differ between midnight and a non-midnight reset time.
     */
    private val _today = MutableStateFlow(todayKey())

    /** The current app-day key, for screens that need it (Home). */
    val today: StateFlow<String> = _today.asStateFlow()

    /** Effective time categories, from Settings (editable, Phase 4). */
    val categories: StateFlow<List<String>> = settings.timeCategories
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.daily.discipline.data.TimeCategories.DEFAULTS
        )

    val todaySessions: StateFlow<List<TimeSession>> = _today
        .flatMapLatest { day -> timeRepository.sessionsForDay(day) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tasks: StateFlow<List<Task>> = taskRepository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _timerError = MutableStateFlow<String?>(null)
    val timerError: StateFlow<String?> = _timerError.asStateFlow()

    init {
        // Correct the day key to the reset-aware app day as soon as
        // the stored reset time loads.
        viewModelScope.launch {
            _today.value = appDayKey(
                System.currentTimeMillis(),
                settings.resetHour(),
                settings.resetMinute()
            )
        }
        viewModelScope.launch {
            while (true) {
                delay(
                    millisUntilReset(
                        settings.resetHour(),
                        settings.resetMinute()
                    )
                )
                _today.value = appDayKey(
                    System.currentTimeMillis(),
                    settings.resetHour(),
                    settings.resetMinute()
                )
            }
        }
    }

    fun startTimer(
        activityName: String,
        category: String,
        taskId: Long?,
        description: String?
    ) {
        viewModelScope.launch {
            val ok = timeRepository.startTimer(activityName, category, taskId, description)
            _timerError.value = if (ok) {
                null
            } else if (activityName.isBlank()) {
                "Enter an activity name first."
            } else {
                "A timer is already running. Stop or discard it first."
            }
        }
    }

    fun pauseTimer() {
        viewModelScope.launch { timeRepository.pauseTimer() }
    }

    fun resumeTimer() {
        viewModelScope.launch { timeRepository.resumeTimer() }
    }

    fun stopTimer() {
        viewModelScope.launch { timeRepository.stopTimer() }
    }

    fun discardTimer() {
        viewModelScope.launch { timeRepository.discardTimer() }
    }

    fun deleteSession(session: TimeSession) {
        viewModelScope.launch { timeRepository.deleteSession(session) }
    }

    /**
     * Creates a task and reports its new id, so the Time screen can
     * link the stopwatch to the task that was just added ("Add a new
     * task…" in the link menu). Runs on the main thread, so the
     * callback may set Compose state directly.
     */
    fun addTaskAndLink(
        title: String,
        description: String?,
        category: String?,
        priority: Int,
        onCreated: (Long) -> Unit,
        isRecurring: Boolean = true,
        targetMinutes: Int? = null
    ) {
        viewModelScope.launch {
            val id = taskRepository.addTaskReturningId(
                title, description, category, priority, isRecurring, targetMinutes
            )
            onCreated(id)
        }
    }

    /**
     * Validates a manual entry and finds the sessions it overlaps, before
     * anything is saved. [excludeId] skips the session being edited
     * (pass -1 when adding a new one).
     */
    suspend fun previewManualEntry(
        activityName: String,
        category: String,
        dayKey: String,
        startMillis: Long,
        endMillis: Long?,
        durationMillis: Long?,
        excludeId: Long = -1L
    ): ManualEntryPreview {
        val (resolved, error) = timeRepository.resolveManualEntry(
            activityName, dayKey, startMillis, endMillis, durationMillis
        )
        if (resolved == null) {
            return ManualEntryPreview.Invalid(error ?: "Invalid entry.")
        }
        val overlaps = timeRepository.findOverlappingSessions(
            dayKey, startMillis, resolved.endMillis, excludeId
        )
        return ManualEntryPreview.Ready(resolved.endMillis, resolved.durationMillis, overlaps)
    }

    /** Saves a new manual entry (validation runs again inside the repository). */
    suspend fun saveManualEntry(
        activityName: String,
        category: String,
        dayKey: String,
        startMillis: Long,
        endMillis: Long?,
        durationMillis: Long?,
        taskId: Long?,
        description: String?
    ): ManualEntryResult = timeRepository.addManualSession(
        activityName = activityName,
        category = category,
        dayKey = dayKey,
        startMillis = startMillis,
        endMillis = endMillis,
        durationMillis = durationMillis,
        taskId = taskId,
        description = description
    )

    /** Saves edits to a finished session in place. */
    suspend fun saveEditedSession(
        session: TimeSession,
        activityName: String,
        category: String,
        dayKey: String,
        startMillis: Long,
        endMillis: Long,
        taskId: Long?,
        description: String?
    ): ManualEntryResult = timeRepository.editSession(
        session = session,
        activityName = activityName,
        category = category,
        dayKey = dayKey,
        startMillis = startMillis,
        endMillis = endMillis,
        taskId = taskId,
        description = description
    )
}

class TimeViewModelFactory(
    private val timeRepository: TimeRepository,
    private val taskRepository: TaskRepository,
    private val settings: SettingsStore
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(TimeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return TimeViewModel(timeRepository, taskRepository, settings) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
