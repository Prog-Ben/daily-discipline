package com.daily.discipline.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Thrown when a backup file is malformed, damaged, or not a Daily
 * Discipline backup at all. The message is written for the user, not for
 * a log — the UI shows it directly, so keep it plain and specific.
 */
class BackupFormatException(message: String) : Exception(message)

/** Maximum rows allowed in one backup section (guards against a hostile file). */
const val MAX_BACKUP_ROWS_PER_SECTION = 100_000

/**
 * Daily Discipline backup format, version 1.
 *
 * A backup is one JSON document (UTF-8). Plain exports are the raw JSON;
 * password-protected exports are the same JSON encrypted with AES-GCM
 * (see [BackupCrypto] — the encrypted file starts with the magic bytes
 * "DDB1", so the two forms are easy to tell apart).
 *
 * Top-level shape:
 * ```
 * {
 *   "formatVersion": 1,               // int, must be 1 for this reader
 *   "appVersion": "1.0",              // the app version that exported it
 *   "appId": "com.daily.discipline",  // must match when present
 *   "exportedAt": 1733472000000,      // epoch millis of the export
 *   "tasks": [ ... ],                 // every task, current state
 *   "dayRecords": [ ... ],            // every history snapshot row
 *   "timeSessions": [ ... ],          // every tracked-time session
 *   "categories": ["Sleep", ...],     // categories in use (informational)
 *   "reminders": [],                  // always empty in v1: the app has
 *                                     // no reminders yet. A future format
 *                                     // version will fill this in.
 *   "preferences": { ... }            // theme, seeded flag, last day
 * }
 * ```
 *
 * Task row:
 * ```
 * { "id": 1, "title": "Study for 5 hours", "description": null,
 *   "category": null, "priority": 0, "isRecurring": true,
 *   "isCompleted": false, "completedAt": null,
 *   "createdAt": 1733472000000, "sortOrder": 0 }
 * ```
 * `id` is the id the task had on the exporting device. It is stored so
 * time sessions can point at their task, but it is NEVER reused on
 * import — Room generates fresh ids, and the import builds an
 * old-id → new-id map for the session links.
 *
 * History row (DayRecord snapshot):
 * ```
 * { "dayKey": "2026-12-06", "taskTitle": "Study for 5 hours",
 *   "completed": true, "completedAt": 1733472000000 }
 * ```
 *
 * Time-session row:
 * ```
 * { "taskId": 1, "activityName": "Study", "category": "Study",
 *   "dayKey": "2026-12-06", "startMillis": 1733472000000,
 *   "endMillis": 1733475600000, "durationMillis": 3600000,
 *   "description": null, "createdAt": 1733472000000 }
 * ```
 * `taskId` is the exporting device's task id (null for a free-standing
 * activity) and is resolved through the same old-id → new-id map. A
 * running (unfinished) session has `endMillis` null and `durationMillis`
 * null. `durationMillis` is the time actually tracked — pauses excluded —
 * so it is always less than or equal to `endMillis - startMillis`.
 *
 * Preferences:
 * ```
 * { "themeMode": "system", "seeded": true, "lastActiveDay": "2026-12-06" }
 * ```
 * `themeMode` is one of "system", "light", "dark". `lastActiveDay` is
 * the local day the app last rolled over on; a REPLACE import restores
 * it (guarded against a future date), a MERGE import leaves the
 * device's own value alone.
 *
 * Dedupe keys (used by MERGE imports — see [BackupManager]):
 * - Task: title + createdAt.
 * - History row: dayKey + taskTitle.
 * - Time session: activityName + dayKey + startMillis + durationMillis.
 * Two rows with the same key are treated as the same row.
 */
data class BackupTask(
    val id: Long,
    val title: String,
    val description: String?,
    val category: String?,
    val priority: Int,
    val isRecurring: Boolean,
    val isCompleted: Boolean,
    val completedAt: Long?,
    val createdAt: Long,
    val sortOrder: Int,
    /** Optional daily time target in minutes; null in v1 backups (pre-Phase 4). */
    val targetMinutes: Int? = null
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        putNullable("description", description)
        putNullable("category", category)
        put("priority", priority)
        put("isRecurring", isRecurring)
        put("isCompleted", isCompleted)
        putNullableLong("completedAt", completedAt)
        put("createdAt", createdAt)
        put("sortOrder", sortOrder)
        if (targetMinutes != null) put("targetMinutes", targetMinutes)
    }

    /** A Room [Task] ready to insert. The id is always 0 so Room generates a fresh one. */
    fun toTask(): Task = Task(
        id = 0,
        title = title,
        description = description,
        category = category,
        priority = priority,
        isRecurring = isRecurring,
        isCompleted = isCompleted,
        completedAt = completedAt,
        createdAt = createdAt,
        sortOrder = sortOrder,
        targetMinutes = targetMinutes
    )

    companion object {
        fun fromJson(obj: JSONObject): BackupTask = BackupTask(
            id = obj.reqLong("id"),
            title = obj.reqString("title"),
            description = obj.optNullableString("description"),
            category = obj.optNullableString("category"),
            priority = obj.reqInt("priority"),
            isRecurring = obj.reqBoolean("isRecurring"),
            isCompleted = obj.reqBoolean("isCompleted"),
            completedAt = obj.optNullableLong("completedAt"),
            createdAt = obj.reqLong("createdAt"),
            sortOrder = obj.reqInt("sortOrder"),
            targetMinutes = obj.optNullableInt("targetMinutes")
        )
    }
}

data class BackupDayRecord(
    val dayKey: String,
    val taskTitle: String,
    val completed: Boolean,
    val completedAt: Long?
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("dayKey", dayKey)
        put("taskTitle", taskTitle)
        put("completed", completed)
        putNullableLong("completedAt", completedAt)
    }

    fun toDayRecord(): DayRecord = DayRecord(
        id = 0,
        dayKey = dayKey,
        taskTitle = taskTitle,
        completed = completed,
        completedAt = completedAt
    )

    companion object {
        fun fromJson(obj: JSONObject): BackupDayRecord = BackupDayRecord(
            dayKey = obj.reqString("dayKey"),
            taskTitle = obj.reqString("taskTitle"),
            completed = obj.reqBoolean("completed"),
            completedAt = obj.optNullableLong("completedAt")
        )
    }
}

data class BackupTimeSession(
    /** The exporting device's task id, or null for a free-standing activity. */
    val taskId: Long?,
    val activityName: String,
    val category: String,
    val dayKey: String,
    val startMillis: Long,
    val endMillis: Long?,
    val durationMillis: Long?,
    val description: String?,
    val createdAt: Long
) {
    fun toJson(): JSONObject = JSONObject().apply {
        putNullableLong("taskId", taskId)
        put("activityName", activityName)
        put("category", category)
        put("dayKey", dayKey)
        put("startMillis", startMillis)
        putNullableLong("endMillis", endMillis)
        putNullableLong("durationMillis", durationMillis)
        putNullable("description", description)
        put("createdAt", createdAt)
    }

    /**
     * A Room [TimeSession] ready to insert, with its task link already
     * resolved to a task id on THIS device (null when the session was
     * free-standing, or when its task could not be matched).
     */
    fun toTimeSession(resolvedTaskId: Long?): TimeSession = TimeSession(
        id = 0,
        taskId = resolvedTaskId,
        activityName = activityName,
        category = category,
        dayKey = dayKey,
        startMillis = startMillis,
        endMillis = endMillis,
        durationMillis = durationMillis,
        description = description,
        createdAt = createdAt
    )

    companion object {
        fun fromJson(obj: JSONObject): BackupTimeSession = BackupTimeSession(
            taskId = obj.optNullableLong("taskId"),
            activityName = obj.reqString("activityName"),
            // A blank category is normalized to "Other", the same rule
            // the app uses everywhere else (see TimeCategories.normalize).
            category = TimeCategories.normalize(obj.reqString("category")),
            dayKey = obj.reqString("dayKey"),
            startMillis = obj.reqLong("startMillis"),
            endMillis = obj.optNullableLong("endMillis"),
            durationMillis = obj.optNullableLong("durationMillis"),
            description = obj.optNullableString("description"),
            createdAt = obj.reqLong("createdAt")
        )
    }
}

data class BackupPreferences(
    /** "system", "light" or "dark". */
    val themeMode: String,
    val seeded: Boolean,
    val lastActiveDay: String?
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("themeMode", themeMode)
        put("seeded", seeded)
        putNullable("lastActiveDay", lastActiveDay)
    }

    companion object {
        fun fromJson(obj: JSONObject): BackupPreferences = BackupPreferences(
            themeMode = obj.reqString("themeMode"),
            seeded = obj.reqBoolean("seeded"),
            lastActiveDay = obj.optNullableString("lastActiveDay")
        )
    }
}

/**
 * One whole backup document. `reminderCount` is the number of reminder
 * entries the file carried — always 0 in format version 1, because the
 * app has no reminders yet. Entries are counted, reported in the import
 * summary, and then dropped on import (see [BackupManager]); that is a
 * documented v1 limitation, not a silent loss.
 */
data class BackupDocument(
    val formatVersion: Int,
    val appVersion: String,
    val appId: String,
    val exportedAt: Long,
    val tasks: List<BackupTask>,
    val dayRecords: List<BackupDayRecord>,
    val timeSessions: List<BackupTimeSession>,
    val categories: List<String>,
    val reminderCount: Int,
    val preferences: BackupPreferences
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("formatVersion", formatVersion)
        put("appVersion", appVersion)
        put("appId", appId)
        put("exportedAt", exportedAt)
        put("tasks", JSONArray().apply { tasks.forEach { put(it.toJson()) } })
        put("dayRecords", JSONArray().apply { dayRecords.forEach { put(it.toJson()) } })
        put("timeSessions", JSONArray().apply { timeSessions.forEach { put(it.toJson()) } })
        put("categories", JSONArray().apply { categories.forEach { put(it) } })
        put("reminders", JSONArray())
        put("preferences", preferences.toJson())
    }

    fun toSummary(): BackupSummary {
        val allDays = dayRecords.map { it.dayKey } + timeSessions.map { it.dayKey }
        return BackupSummary(
            formatVersion = formatVersion,
            appVersion = appVersion,
            exportedAtMillis = exportedAt,
            taskCount = tasks.size,
            dayRecordCount = dayRecords.size,
            timeSessionCount = timeSessions.size,
            categoryCount = categories.size,
            reminderCount = reminderCount,
            historyStartDayKey = allDays.minOrNull(),
            historyEndDayKey = allDays.maxOrNull()
        )
    }

    companion object {
        fun fromJsonText(text: String): BackupDocument {
            val root = try {
                JSONObject(text)
            } catch (e: JSONException) {
                throw BackupFormatException(
                    "This file is not valid backup data. It does not look like JSON at all."
                )
            }
            return try {
                fromJson(root)
            } catch (e: JSONException) {
                throw BackupFormatException(
                    "This backup file is damaged: ${e.message}"
                )
            }
        }

        fun fromJson(root: JSONObject): BackupDocument {
            val formatVersion = root.reqInt("formatVersion")
            if (formatVersion > 1) {
                throw BackupFormatException(
                    "This backup was made by a newer version of Daily Discipline " +
                        "(format version $formatVersion). Update the app to restore it."
                )
            }
            if (formatVersion < 1) {
                throw BackupFormatException(
                    "This backup uses an unknown format version ($formatVersion)."
                )
            }
            val appId = root.optNullableString("appId") ?: "com.daily.discipline"
            if (appId != "com.daily.discipline") {
                throw BackupFormatException(
                    "This backup is for a different app (\"$appId\"), not Daily Discipline."
                )
            }
            val remindersArray = root.optArray("reminders")
            val preferences = if (root.has("preferences") && !root.isNull("preferences")) {
                BackupPreferences.fromJson(root.getJSONObject("preferences"))
            } else {
                BackupPreferences(themeMode = "system", seeded = false, lastActiveDay = null)
            }
            return BackupDocument(
                formatVersion = formatVersion,
                appVersion = root.reqString("appVersion"),
                appId = appId,
                exportedAt = root.reqLong("exportedAt"),
                tasks = root.reqArray("tasks").mapObjects { BackupTask.fromJson(it) },
                dayRecords = root.reqArray("dayRecords").mapObjects { BackupDayRecord.fromJson(it) },
                timeSessions = root.reqArray("timeSessions").mapObjects { BackupTimeSession.fromJson(it) },
                categories = root.optStringList("categories"),
                reminderCount = remindersArray?.length() ?: 0,
                preferences = preferences
            )
        }
    }
}

/** What a validated backup contains, shown to the user before they confirm an import. */
data class BackupSummary(
    val formatVersion: Int,
    val appVersion: String,
    val exportedAtMillis: Long,
    val taskCount: Int,
    val dayRecordCount: Int,
    val timeSessionCount: Int,
    val categoryCount: Int,
    val reminderCount: Int,
    /** Earliest day in the history/sessions, or null when the backup holds no dated rows. */
    val historyStartDayKey: String?,
    /** Latest day in the history/sessions, or null when the backup holds no dated rows. */
    val historyEndDayKey: String?
)

/** Stable dedupe keys, shared by the export/import engine (see the format KDoc). */
fun taskDedupeKey(title: String, createdAt: Long): String = "$title\u0000$createdAt"
fun dayRecordDedupeKey(dayKey: String, taskTitle: String): String = "$dayKey\u0000$taskTitle"
fun timeSessionDedupeKey(
    activityName: String,
    dayKey: String,
    startMillis: Long,
    durationMillis: Long?
): String = "$activityName\u0000$dayKey\u0000$startMillis\u0000$durationMillis"

/**
 * Semantic checks on a parsed backup document. Returns one plain-language
 * problem per bad row (or per bad section); an empty list means the
 * document is sound. Structural problems (wrong JSON types, missing
 * sections) are caught earlier, in [BackupDocument.fromJson], and throw
 * [BackupFormatException] instead.
 */
fun validateBackupDocument(doc: BackupDocument): List<String> {
    val problems = mutableListOf<String>()
    val now = System.currentTimeMillis()
    val tomorrow = now + 86_400_000L

    if (doc.exportedAt < 0 || doc.exportedAt > tomorrow) {
        problems += "The backup's export date looks wrong (it is in the future)."
    }
    if (doc.tasks.size > MAX_BACKUP_ROWS_PER_SECTION) {
        problems += "The backup holds too many tasks (${doc.tasks.size})."
    }
    if (doc.dayRecords.size > MAX_BACKUP_ROWS_PER_SECTION) {
        problems += "The backup holds too many history rows (${doc.dayRecords.size})."
    }
    if (doc.timeSessions.size > MAX_BACKUP_ROWS_PER_SECTION) {
        problems += "The backup holds too many time sessions (${doc.timeSessions.size})."
    }

    doc.tasks.forEachIndexed { index, task ->
        val where = "task #${index + 1} (\"${task.title}\")"
        if (task.title.isBlank()) problems += "Task #${index + 1} has no title."
        if (task.priority !in 0..3) problems += "$where has an invalid priority (${task.priority})."
        if (task.targetMinutes != null && task.targetMinutes <= 0) {
            problems += "$where has an invalid time target (${task.targetMinutes} minutes)."
        }
        if (task.createdAt < 0) problems += "$where was created before 1970."
        if (task.completedAt != null && (task.completedAt < 0 || task.completedAt > tomorrow)) {
            problems += "$where has an impossible completion time."
        }
    }

    doc.dayRecords.forEachIndexed { index, record ->
        val where = "history row #${index + 1}"
        if (utcMillisForDayKey(record.dayKey) == null) {
            problems += "$where has an invalid date (\"${record.dayKey}\")."
        }
        if (record.taskTitle.isBlank()) problems += "$where has no task title."
        if (record.completedAt != null && record.completedAt < 0) {
            problems += "$where has an impossible completion time."
        }
    }

    doc.timeSessions.forEachIndexed { index, session ->
        val where = "time session #${index + 1} (\"${session.activityName}\")"
        if (session.activityName.isBlank()) problems += "Time session #${index + 1} has no activity name."
        if (utcMillisForDayKey(session.dayKey) == null) {
            problems += "$where has an invalid date (\"${session.dayKey}\")."
        }
        if (session.startMillis < 0) problems += "$where starts before 1970."
        if (session.createdAt < 0) problems += "$where was created before 1970."
        val end = session.endMillis
        val duration = session.durationMillis
        if (end == null) {
            if (duration != null) {
                problems += "$where is still running but already has a duration."
            }
        } else {
            if (end <= session.startMillis) {
                problems += "$where ends before it starts."
            } else if (duration == null) {
                problems += "$where has an end time but no duration."
            } else if (duration < 0 || duration > end - session.startMillis) {
                problems += "$where has a duration longer than the time between its start and end."
            }
        }
    }

    doc.categories.forEach { category ->
        if (category.isBlank()) problems += "The category list contains an empty name."
    }

    if (doc.preferences.themeMode !in setOf("system", "light", "dark")) {
        problems += "The backup's theme setting (\"${doc.preferences.themeMode}\") is not recognized."
    }
    val lastDay = doc.preferences.lastActiveDay
    if (lastDay != null && utcMillisForDayKey(lastDay) == null) {
        problems += "The backup's last active day (\"$lastDay\") is not a real date."
    }
    return problems
}

// ---------------------------------------------------------------------------
// Strict org.json helpers. org.json coerces types silently (getString on a
// number returns "42"), so every read here checks the actual JSON type
// first and fails with the field name when it is wrong.
// ---------------------------------------------------------------------------

private fun JSONObject.putNullable(key: String, value: String?) {
    if (value == null) put(key, JSONObject.NULL) else put(key, value)
}

private fun JSONObject.putNullableLong(key: String, value: Long?) {
    if (value == null) put(key, JSONObject.NULL) else put(key, value)
}

private fun Number.toLongStrict(field: String): Long {
    if (this is Double || this is Float) {
        val d = toDouble()
        if (d % 1.0 != 0.0) {
            throw BackupFormatException("Field \"$field\" must be a whole number.")
        }
    }
    return toLong()
}

private fun JSONObject.reqString(key: String): String {
    val value = try {
        get(key)
    } catch (e: JSONException) {
        throw BackupFormatException("Missing field \"$key\".")
    }
    if (value === JSONObject.NULL || value !is String) {
        throw BackupFormatException("Field \"$key\" must be text.")
    }
    return value
}

private fun JSONObject.optNullableString(key: String): String? {
    if (!has(key) || isNull(key)) return null
    val value = get(key)
    if (value !is String) {
        throw BackupFormatException("Field \"$key\" must be text or empty.")
    }
    return value
}

private fun JSONObject.reqLong(key: String): Long {
    val value = try {
        get(key)
    } catch (e: JSONException) {
        throw BackupFormatException("Missing field \"$key\".")
    }
    if (value !is Number) {
        throw BackupFormatException("Field \"$key\" must be a number.")
    }
    return value.toLongStrict(key)
}

private fun JSONObject.optNullableLong(key: String): Long? {
    if (!has(key) || isNull(key)) return null
    val value = get(key)
    if (value !is Number) {
        throw BackupFormatException("Field \"$key\" must be a number or empty.")
    }
    return value.toLongStrict(key)
}

private fun JSONObject.optNullableInt(key: String): Int? {
    if (!has(key) || isNull(key)) return null
    val value = get(key)
    if (value !is Number) {
        throw BackupFormatException("Field \"$key\" must be a number or empty.")
    }
    val long = value.toLongStrict(key)
    if (long < Int.MIN_VALUE || long > Int.MAX_VALUE) {
        throw BackupFormatException("Field \"$key\" is out of range.")
    }
    return long.toInt()
}

private fun JSONObject.reqInt(key: String): Int {
    val value = reqLong(key)
    if (value < Int.MIN_VALUE || value > Int.MAX_VALUE) {
        throw BackupFormatException("Field \"$key\" is out of range.")
    }
    return value.toInt()
}

private fun JSONObject.reqBoolean(key: String): Boolean {
    val value = try {
        get(key)
    } catch (e: JSONException) {
        throw BackupFormatException("Missing field \"$key\".")
    }
    if (value !is Boolean) {
        throw BackupFormatException("Field \"$key\" must be true or false.")
    }
    return value
}

private fun JSONObject.reqArray(key: String): JSONArray {
    val value = try {
        get(key)
    } catch (e: JSONException) {
        throw BackupFormatException("Missing section \"$key\".")
    }
    if (value !is JSONArray) {
        throw BackupFormatException("Section \"$key\" must be a list.")
    }
    return value
}

private fun JSONObject.optArray(key: String): JSONArray? {
    if (!has(key) || isNull(key)) return null
    val value = get(key)
    if (value !is JSONArray) {
        throw BackupFormatException("Section \"$key\" must be a list.")
    }
    return value
}

private fun JSONObject.optStringList(key: String): List<String> {
    val array = optArray(key) ?: return emptyList()
    val out = ArrayList<String>(array.length())
    for (i in 0 until array.length()) {
        val element = array.get(i)
        if (element !is String) {
            throw BackupFormatException("Section \"$key\" must contain only text.")
        }
        out += element
    }
    return out
}

private fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> {
    val out = ArrayList<T>(length())
    for (i in 0 until length()) {
        val element = get(i)
        if (element !is JSONObject) {
            throw BackupFormatException("A row in this backup is not an object.")
        }
        out += transform(element)
    }
    return out
}
