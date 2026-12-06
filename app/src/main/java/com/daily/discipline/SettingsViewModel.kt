package com.daily.discipline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daily.discipline.data.ReminderKind
import com.daily.discipline.data.ReminderScheduler
import com.daily.discipline.data.SettingsStore
import com.daily.discipline.data.TaskRepository
import com.daily.discipline.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Owns the Settings screen's state (brief section 13).
 *
 * Every row here does something real: the theme choice is the same
 * [SettingsStore] setting the Today top bar cycles through, the
 * notification switch stores the master reminders preference *and*
 * cancels or restores the live reminder schedules, the completed-tasks
 * switch hides the Completed section on the Today screen, the demo
 * rows add or remove exactly the sample tasks, and "Replay
 * introduction" shows the welcome tour again.
 *
 * Things that do not exist yet (editable categories, a changeable
 * reset time) are shown as honest information rows in the UI, never
 * as toggles or buttons that do nothing.
 */
class SettingsViewModel(
    private val repository: TaskRepository,
    private val settings: SettingsStore,
    private val scheduler: ReminderScheduler
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val notificationsEnabled: StateFlow<Boolean> = settings.notificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val showCompletedTasks: StateFlow<Boolean> = settings.showCompletedTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    /** True while at least one demo sample task is on the list. */
    val hasDemoTasks: StateFlow<Boolean> = repository.hasDemoTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    /** Daily reset hour (0-23), 0 by default (midnight). */
    val resetHour: StateFlow<Int> = settings.resetHour
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Daily reset minute (0-59), 0 by default. */
    val resetMinute: StateFlow<Int> = settings.resetMinute
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    /** Effective time categories, in chip order. */
    val timeCategories: StateFlow<List<String>> = settings.timeCategories
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            com.daily.discipline.data.TimeCategories.DEFAULTS
        )

    /**
     * Currently set times for the three recurring reminders, by kind.
     * Absent means that reminder was never set.
     */
    val reminderTimes: StateFlow<Map<ReminderKind, Pair<Int, Int>>> =
        scheduler.recurringReminderTimes
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    /** Changes the daily reset time. Takes effect from the next reset. */
    fun setResetTime(hour: Int, minute: Int) {
        viewModelScope.launch { settings.setResetTime(hour, minute) }
    }

    // ------------------------------------------------------------------
    // Recurring reminder times (Phase 4). Each schedules through the
    // scheduler, which no-ops when the master switch is off; the UI
    // disables these rows while notifications are off.
    // ------------------------------------------------------------------

    fun setDailyReminder(hour: Int, minute: Int) {
        viewModelScope.launch { scheduler.scheduleDailyReminder(hour, minute) }
    }

    fun clearDailyReminder() {
        viewModelScope.launch { scheduler.cancelDailyReminder() }
    }

    fun setMorningSummary(hour: Int, minute: Int) {
        viewModelScope.launch { scheduler.scheduleMorningSummary(hour, minute) }
    }

    fun clearMorningSummary() {
        viewModelScope.launch { scheduler.cancelMorningSummary() }
    }

    fun setEveningReview(hour: Int, minute: Int) {
        viewModelScope.launch { scheduler.scheduleEveningReview(hour, minute) }
    }

    fun clearEveningReview() {
        viewModelScope.launch { scheduler.cancelEveningReview() }
    }

    // ------------------------------------------------------------------
    // Time categories (Phase 4, brief section 09). Renaming never
    // rewrites existing sessions — they keep the string they were
    // saved with. Deleting is refused for the last remaining category
    // so the chips are never empty. Blank or duplicate names are
    // ignored by the store; the UI validates before calling.
    // ------------------------------------------------------------------

    fun addCategory(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val current = settings.timeCategoriesOnce()
            if (current.any { it.equals(clean, ignoreCase = true) }) return@launch
            settings.setTimeCategories(current + clean)
        }
    }

    fun renameCategory(oldName: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty() || clean == oldName) return
        viewModelScope.launch {
            val current = settings.timeCategoriesOnce()
            if (current.none { it == oldName }) return@launch
            if (current.any { it.equals(clean, ignoreCase = true) }) return@launch
            settings.setTimeCategories(current.map { if (it == oldName) clean else it })
        }
    }

    fun deleteCategory(name: String) {
        viewModelScope.launch {
            val current = settings.timeCategoriesOnce()
            if (current.size <= 1) return@launch
            settings.setTimeCategories(current.filter { it != name })
        }
    }

    /**
     * The master reminders switch. Turning it off cancels every
     * scheduled reminder and clears the stored definitions; turning it
     * back on rebuilds the live schedules from the definitions that
     * survived. The definitions themselves live in the reminders
     * database — see [ReminderScheduler.cancelAllReminders] and
     * [ReminderScheduler.rescheduleAll].
     */
    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setNotificationsEnabled(enabled)
            if (enabled) {
                scheduler.rescheduleAll()
            } else {
                scheduler.cancelAllReminders()
            }
        }
    }

    fun setShowCompletedTasks(show: Boolean) {
        viewModelScope.launch { settings.setShowCompletedTasks(show) }
    }

    /** Adds the three demo sample tasks (a no-op if they already exist). */
    fun insertDemoTasks() {
        viewModelScope.launch { repository.insertDemoTasks() }
    }

    /** Deletes exactly the demo sample tasks — nothing else. */
    fun removeAllDemoTasks() {
        viewModelScope.launch { repository.removeAllDemoTasks() }
    }
}

class SettingsViewModelFactory(
    private val repository: TaskRepository,
    private val settings: SettingsStore,
    private val scheduler: ReminderScheduler
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(repository, settings, scheduler) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
