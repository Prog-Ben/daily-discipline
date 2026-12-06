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
    private val onboardingCompletedKey = booleanPreferencesKey("onboarding_completed")
    private val demoChoiceMadeKey = booleanPreferencesKey("demo_choice_made")
    private val notificationPermissionAskedKey =
        booleanPreferencesKey("notification_permission_asked")

    val themeMode: Flow<ThemeMode> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> ThemeMode.fromName(prefs[themeModeKey]) }

    /**
     * Master switch for reminders. ReminderScheduler checks this before
     * scheduling anything, and the Settings toggle cancels or restores
     * the live schedules when it changes.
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

    /**
     * Whether the first-launch welcome tour has been finished (or
     * skipped). False on a fresh install, so the tour shows once.
     * The UI step calls [setOnboardingCompleted] when the tour ends
     * and reads this to decide whether to show it on launch; Settings
     * replays the tour by setting it back to false.
     */
    suspend fun isOnboardingCompleted(): Boolean =
        dataStore.data.first()[onboardingCompletedKey] ?: false

    suspend fun setOnboardingCompleted(completed: Boolean = true) {
        dataStore.edit { prefs -> prefs[onboardingCompletedKey] = completed }
    }

    /**
     * Whether the user has already chosen between "Explore the demo"
     * and "Start with a clean workspace". False on a fresh install, so
     * the choice is offered once, right after the welcome tour.
     */
    val demoChoiceMade: Flow<Boolean> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs[demoChoiceMadeKey] ?: false }

    suspend fun setDemoChoiceMade(made: Boolean = true) {
        dataStore.edit { prefs -> prefs[demoChoiceMadeKey] = made }
    }

    suspend fun isDemoChoiceMade(): Boolean =
        dataStore.data.first()[demoChoiceMadeKey] ?: false

    /**
     * Whether the app has already asked for the notification permission
     * (Android 13+). The request is made at most once per install: a
     * denial is final and the app simply never shows notifications,
     * rather than nagging on every launch.
     */
    val notificationPermissionAsked: Flow<Boolean> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs[notificationPermissionAskedKey] ?: false }

    suspend fun setNotificationPermissionAsked() {
        dataStore.edit { prefs -> prefs[notificationPermissionAskedKey] = true }
    }
}
