package com.daily.discipline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daily.discipline.data.ReminderScheduler
import com.daily.discipline.data.SettingsStore
import com.daily.discipline.data.Task
import com.daily.discipline.data.TaskRepository
import com.daily.discipline.data.ThemeMode
import com.daily.discipline.data.formatTime
import com.daily.discipline.data.millisUntilMidnight
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Owns the Today screen's state.
 *
 * - Exposes the task list and theme choice as StateFlows.
 * - Seeds/migrates data once, then rolls over at midnight — both while
 *   the app is open (a watcher coroutine) and when it is reopened
 *   ([ensureToday], also called from the Activity's onResume).
 */
class MainViewModel(
    private val repository: TaskRepository,
    private val settings: SettingsStore,
    private val scheduler: ReminderScheduler
) : ViewModel() {

    val tasks: StateFlow<List<Task>> = repository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val showCompletedTasks: StateFlow<Boolean> = settings.showCompletedTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    /**
     * One-shot notice after setting a task reminder, shown by the
     * Today screen as a dismissible banner. Null when there is nothing
     * to show. The two cases are honest: a reminder was set, or it was
     * not set because reminders are switched off in Settings.
     */
    private val _reminderNotice = MutableStateFlow<String?>(null)
    val reminderNotice: StateFlow<String?> = _reminderNotice.asStateFlow()

    fun clearReminderNotice() {
        _reminderNotice.value = null
    }

    init {
        viewModelScope.launch {
            repository.initialize()
            repository.ensureToday()
        }
        viewModelScope.launch {
            while (true) {
                delay(millisUntilMidnight())
                repository.ensureToday()
            }
        }
    }

    /** Safe to call often (e.g. from onResume): a no-op unless the day changed. */
    fun ensureToday() {
        viewModelScope.launch { repository.ensureToday() }
    }

    fun toggleTask(task: Task) {
        viewModelScope.launch { repository.toggleTask(task) }
    }

    fun addTask(title: String, description: String?, category: String?, priority: Int) {
        viewModelScope.launch { repository.addTask(title, description, category, priority) }
    }

    fun updateTask(
        task: Task,
        title: String,
        description: String?,
        category: String?,
        priority: Int
    ) {
        viewModelScope.launch { repository.updateTask(task, title, description, category, priority) }
    }

    fun deleteTask(task: Task) {
        viewModelScope.launch { repository.deleteTask(task) }
    }

    /**
     * Schedules a one-time reminder for a task at the next occurrence
     * of the given time of day (today if it is still ahead, otherwise
     * tomorrow). Setting a reminder for a task that already has one
     * replaces it. The notice tells the user what happened — including
     * when nothing was scheduled because reminders are off.
     */
    fun scheduleTaskReminder(task: Task, hour: Int, minute: Int) {
        viewModelScope.launch {
            val trigger = System.currentTimeMillis() +
                ReminderScheduler.delayUntilNext(hour, minute)
            val scheduled = scheduler.scheduleTaskReminder(task.id, task.title, trigger)
            _reminderNotice.value = if (scheduled) {
                "Reminder set for ${formatTime(trigger)}."
            } else {
                "Reminders are off — turn them on in Settings to set a reminder."
            }
        }
    }

    /** Inserts the demo sample tasks (first launch, or from Settings). */
    fun insertDemoTasks() {
        viewModelScope.launch { repository.insertDemoTasks() }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }
}

class MainViewModelFactory(
    private val repository: TaskRepository,
    private val settings: SettingsStore,
    private val scheduler: ReminderScheduler
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(repository, settings, scheduler) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
