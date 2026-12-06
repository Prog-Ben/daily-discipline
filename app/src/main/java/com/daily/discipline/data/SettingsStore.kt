package com.daily.discipline.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

/** Light / dark / follow-the-system theme choice. */
enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromName(name: String?): ThemeMode = when (name) {
            "light" -> LIGHT
            "dark" -> DARK
            else -> SYSTEM
        }
    }

    fun storageName(): String = name.lowercase()
}

private val Context.settingsDataStore: DataStore<Preferences> by
    preferencesDataStore(name = "daily_discipline_settings")

/**
 * Small app settings kept in DataStore (not in Room): theme choice, whether
 * the first-run seed/migration has happened, and the last day the app
 * rolled over. All of it stays on the device.
 */
class SettingsStore(context: Context) {

    private val dataStore = context.applicationContext.settingsDataStore

    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val seededKey = booleanPreferencesKey("seeded")
    private val lastActiveDayKey = stringPreferencesKey("last_active_day")
    private val notificationsEnabledKey = booleanPreferencesKey("notifications_enabled")
    private val showCompletedTasksKey = booleanPreferencesKey("show_completed_tasks")

    val themeMode: Flow<ThemeMode> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> ThemeMode.fromName(prefs[themeModeKey]) }

    /**
     * Master switch for reminders. There are no reminder schedules yet
     * (they arrive in a later step), so this only stores the preference
     * for now — it never pretends to control reminders that do not exist.
     */
    val notificationsEnabled: Flow<Boolean> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs[notificationsEnabledKey] ?: true }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[notificationsEnabledKey] = enabled }
    }

    /** Whether the Completed section stays visible on the Today screen. */
    val showCompletedTasks: Flow<Boolean> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs[showCompletedTasksKey] ?: true }

    suspend fun setShowCompletedTasks(show: Boolean) {
        dataStore.edit { prefs -> prefs[showCompletedTasksKey] = show }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs -> prefs[themeModeKey] = mode.storageName() }
    }

    suspend fun isSeeded(): Boolean =
        dataStore.data.first()[seededKey] ?: false

    suspend fun setSeeded() {
        dataStore.edit { prefs -> prefs[seededKey] = true }
    }

    /** Local-day key ("yyyy-MM-dd") the app last rolled over on, or null. */
    suspend fun lastActiveDay(): String? =
        dataStore.data.first()[lastActiveDayKey]

    suspend fun setLastActiveDay(dayKey: String) {
        dataStore.edit { prefs -> prefs[lastActiveDayKey] = dayKey }
    }
}
