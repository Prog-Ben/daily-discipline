package com.daily.discipline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daily.discipline.data.SettingsStore
import com.daily.discipline.data.Task
import com.daily.discipline.data.TaskRepository
import com.daily.discipline.data.ThemeMode
import com.daily.discipline.data.millisUntilMidnight
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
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
    private val settings: SettingsStore
) : ViewModel() {

    val tasks: StateFlow<List<Task>> = repository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val showCompletedTasks: StateFlow<Boolean> = settings.showCompletedTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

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

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }
}

class MainViewModelFactory(
    private val repository: TaskRepository,
    private val settings: SettingsStore
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(repository, settings) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
