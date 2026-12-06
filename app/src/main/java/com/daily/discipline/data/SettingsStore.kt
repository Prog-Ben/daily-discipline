package com.daily.discipline.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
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
    private val resetHourKey = intPreferencesKey("reset_hour")
    private val resetMinuteKey = intPreferencesKey("reset_minute")
    private val timeCategoriesKey = stringPreferencesKey("time_categories")
    private val defaultTasksTrimmedKey = booleanPreferencesKey("default_tasks_trimmed")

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

    /**
     * Whether the one-time trim of the removed default tasks has run
     * (Ben, 2026-12-06: keep only the five habits he actually does).
     * False on a fresh install and on older installs, so the trim runs
     * once the first time the app starts after the update.
     */
    suspend fun isDefaultTasksTrimmed(): Boolean =
        dataStore.data.first()[defaultTasksTrimmedKey] ?: false

    suspend fun setDefaultTasksTrimmed() {
        dataStore.edit { prefs -> prefs[defaultTasksTrimmedKey] = true }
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

    // ------------------------------------------------------------------
    // Daily reset time (Phase 4, brief section 13)
    //
    // The checklist resets at this local time of day instead of
    // midnight. Default 00:00. Stored as two ints so the rollover code
    // can read them without parsing a string.
    // ------------------------------------------------------------------

    /** Hour (0-23) of the daily reset, 0 by default (midnight). */
    val resetHour: Flow<Int> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs[resetHourKey] ?: 0 }

    /** Minute (0-59) of the daily reset, 0 by default. */
    val resetMinute: Flow<Int> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs[resetMinuteKey] ?: 0 }

    suspend fun resetHour(): Int = dataStore.data.first()[resetHourKey] ?: 0

    suspend fun resetMinute(): Int = dataStore.data.first()[resetMinuteKey] ?: 0

    suspend fun setResetTime(hour: Int, minute: Int) {
        val h = hour.coerceIn(0, 23)
        val m = minute.coerceIn(0, 59)
        dataStore.edit { prefs ->
            prefs[resetHourKey] = h
            prefs[resetMinuteKey] = m
        }
    }

    // ------------------------------------------------------------------
    // Time categories (Phase 4, brief section 09)
    //
    // The effective category list for the Time screen's chips, stored
    // as one newline-separated string (a category name can never
    // contain a newline). Unset means the eight defaults. Renaming a
    // category does NOT rewrite existing sessions: they keep the
    // string they were saved with, and the chip list simply shows the
    // new name from then on.
    // ------------------------------------------------------------------

    /** Effective time categories, in chip order. Defaults when unset. */
    val timeCategories: Flow<List<String>> = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> parseCategories(prefs[timeCategoriesKey]) }

    suspend fun timeCategoriesOnce(): List<String> =
        parseCategories(dataStore.data.first()[timeCategoriesKey])

    suspend fun setTimeCategories(categories: List<String>) {
        val clean = cleanCategories(categories)
        // Never store an empty list: the chips always need at least one.
        val stored = if (clean.isEmpty()) TimeCategories.DEFAULTS else clean
        dataStore.edit { prefs ->
            prefs[timeCategoriesKey] = stored.joinToString("\n")
        }
    }

    private fun parseCategories(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return TimeCategories.DEFAULTS
        val clean = cleanCategories(raw.split("\n"))
        return if (clean.isEmpty()) TimeCategories.DEFAULTS else clean
    }

    private fun cleanCategories(names: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        for (name in names) {
            val trimmed = name.trim()
            if (trimmed.isNotEmpty()) seen.add(trimmed)
        }
        return seen.toList()
    }
}
