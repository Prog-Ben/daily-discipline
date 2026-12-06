package com.daily.discipline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daily.discipline.data.SettingsStore
import com.daily.discipline.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Owns the Settings screen's state (brief section 13).
 *
 * Every row here does something real: the theme choice is the same
 * [SettingsStore] setting the Today top bar cycles through, the
 * notification switch stores the master reminders preference, and the
 * completed-tasks switch hides the Completed section on the Today
 * screen. Things that do not exist yet (reminder schedules, editable
 * categories, a changeable reset time, demo mode, the welcome tour)
 * are shown as honest information rows in the UI, never as toggles
 * or buttons that do nothing.
 */
class SettingsViewModel(
    private val settings: SettingsStore
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val notificationsEnabled: StateFlow<Boolean> = settings.notificationsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val showCompletedTasks: StateFlow<Boolean> = settings.showCompletedTasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setNotificationsEnabled(enabled) }
    }

    fun setShowCompletedTasks(show: Boolean) {
        viewModelScope.launch { settings.setShowCompletedTasks(show) }
    }
}

class SettingsViewModelFactory(
    private val settings: SettingsStore
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return SettingsViewModel(settings) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
