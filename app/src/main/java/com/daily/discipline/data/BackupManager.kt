package com.daily.discipline.data

import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import androidx.room.withTransaction

/** How an import treats the data already on this device. */
enum class ImportMode {
    /** Wipe the local tasks, history and time sessions first, then restore the backup exactly. */
    REPLACE,

    /** Keep what is already here; add only rows the device does not have yet. */
    MERGE
}

/** Counts of rows written, per section. */
data class InsertedCounts(
    val tasks: Int = 0,
    val dayRecords: Int = 0,
    val timeSessions: Int = 0
)

/** Result of checking a backup file before import. */
sealed interface BackupValidation {
    /** The file opened, parsed and passed every check. */
    data class Valid(val summary: BackupSummary) : BackupValidation

    /** The file could not be used. Each reason is one plain-language problem. */
    data class Invalid(val reasons: List<String>) : BackupValidation
}

/** Result of running an import. */
sealed interface ImportResult {
    data class Success(
        val summary: BackupSummary,
        val inserted: InsertedCounts,
        val skippedDuplicates: InsertedCounts,
        /** Reminder entries the file carried that v1 cannot restore (always 0 in v1 files). */
        val droppedReminders: Int,
        val mode: ImportMode
    ) : ImportResult

    /** The file failed validation, so nothing was changed. */
    data class Invalid(val reasons: List<String>) : ImportResult
}

/**
 * The backup and restore engine (brief section 12).
 *
 * Everything stays on the device: a backup is a JSON document (see
 * [BackupDocument] for the exact format), optionally encrypted with
 * AES-GCM ([BackupCrypto]). There is no account, no cloud, no server.
 *
 * How the future UI calls it:
 * - Export: the user picks a file in Android's Storage Access Framework
 *   (ACTION_CREATE_DOCUMENT, MIME type [PLAIN_BACKUP_MIME_TYPE] or
 *   [ENCRYPTED_BACKUP_MIME_TYPE]), the UI opens the returned Uri as an
 *   OutputStream and calls [exportTo]. The engine never touches files
 *   or the SAF UI itself.
 * - Import: the user picks a file (ACTION_OPEN_DOCUMENT), the UI reads
 *   the Uri into a ByteArray (capped at [MAX_BACKUP_BYTES]) and calls
 *   [validate] to show the summary, then asks "Replace everything, or
 *   keep what you have and add the rest?" and calls [importFrom] with
 *   the chosen [ImportMode]. The engine never overwrites silently —
 *   REPLACE is only ever used when the user explicitly chose it.
 * - Password: when the file is encrypted ([BackupCrypto.isEncryptedBackup]),
 *   the UI asks for the password and passes it fresh from the password
 *   field on each call. BackupManager clears the password array after
 *   every call, so the UI must read it from the field again for the
 *   next call instead of reusing the same array.
 *
 * Threading: [exportTo] and [importFrom] do all database work on
 * Dispatchers.IO themselves; call them from a ViewModel scope. [validate]
 * is a plain function (no database access) but does PBKDF2 key
 * derivation when the file is encrypted, so call it off the main thread
 * too.
 *
 * What is NOT backed up: the active stopwatch ([ActiveTimer]) is live
 * device state, not user data — a backup holds only finished sessions.
 * A REPLACE import also clears any running stopwatch on this device.
 * Reminders do not exist yet in the app, so format version 1 always
 * writes an empty reminders list (see [BackupDocument]).
 */
class BackupManager(
    private val appDatabase: AppDatabase,
    private val timeDatabase: TimeDatabase,
    private val settings: SettingsStore
) {

    companion object {
        /** The only backup format version this build can write and read. */
        const val CURRENT_FORMAT_VERSION = 1

        /** Largest backup file the app will open (50 MB). */
        const val MAX_BACKUP_BYTES = 50 * 1024 * 1024

        /** MIME type to offer when the user saves a plain (unencrypted) backup. */
        const val PLAIN_BACKUP_MIME_TYPE = "application/json"

        /** MIME type to offer when the user saves a password-protected backup. */
        const val ENCRYPTED_BACKUP_MIME_TYPE = "application/octet-stream"

        /**
         * Honest uninstall warning, shown in Data Management (and during
         * onboarding). The UI shows this string as-is.
         */
        const val UNINSTALL_WARNING: String =
            "Uninstalling Daily Discipline deletes everything stored inside the app — " +
                "your tasks, your history and your tracked time. Export a backup first and " +
                "keep the file somewhere safe, like your Files app or cloud storage. You can " +
                "restore it after reinstalling or on a new phone. A backup is the only way " +
                "your data survives an uninstall; Android does not keep an uninstalled app's data for you."
    }

    /**
     * Writes a complete backup to [output] (supplied by the caller, e.g.
     * from a Storage Access Framework Uri). When [password] is non-null
     * and non-empty the bytes are the encrypted form; otherwise they are
     * plain JSON. Returns the number of bytes written.
     * @throws java.io.IOException if the stream cannot be written.
     */
    suspend fun exportTo(
        output: OutputStream,
        password: CharArray? = null,
        appVersion: String = "1.0"
    ): Long = withContext(Dispatchers.IO) {
        val tasks = appDatabase.taskDao().getTasksOnce()
        val records = appDatabase.dayRecordDao().getAll()
        val sessions = timeDatabase.timeSessionDao()
            .getSessionsInRangeOnce("0000-01-01", "9999-12-31")
        val categories = (
            TimeCategories.DEFAULTS +
                tasks.mapNotNull { it.category } +
                sessions.map { it.category }
            ).distinct().sorted()
        val preferences = BackupPreferences(
            themeMode = settings.themeMode.first().storageName(),
            seeded = settings.isSeeded(),
            lastActiveDay = settings.lastActiveDay()
        )
        val document = BackupDocument(
            formatVersion = CURRENT_FORMAT_VERSION,
            appVersion = appVersion,
            appId = "com.daily.discipline",
            exportedAt = System.currentTimeMillis(),
            tasks = tasks.map { it.toBackup() },
            dayRecords = records.map { it.toBackup() },
            timeSessions = sessions.map { it.toBackup() },
            categories = categories,
            reminderCount = 0,
            preferences = preferences
        )
        val jsonBytes = document.toJson().toString().toByteArray(Charsets.UTF_8)
        val bytes = if (password != null && password.isNotEmpty()) {
            try {
                BackupCrypto.encryptBackup(jsonBytes, password)
            } finally {
                password.fill('\u0000')
            }
        } else {
            jsonBytes
        }
        output.write(bytes)
        output.flush()
        bytes.size.toLong()
    }

    /**
     * Checks a backup file without changing any data. Opens it (asking
     * for [password] only when it is encrypted), parses it and runs every
     * validation check. The UI shows the summary from [BackupValidation.Valid]
     * and asks the user to confirm before calling [importFrom].
     */
    fun validate(bytes: ByteArray, password: CharArray? = null): BackupValidation {
        return try {
            val parsed = parseAndValidate(bytes, password)
            if (parsed.problems.isEmpty()) {
                BackupValidation.Valid(parsed.document.toSummary())
            } else {
                BackupValidation.Invalid(parsed.problems)
            }
        } catch (e: BackupFormatException) {
            BackupValidation.Invalid(listOf(e.message ?: "This file is not a valid Daily Discipline backup."))
        } catch (e: BackupCryptoException) {
            BackupValidation.Invalid(listOf(e.message ?: "This backup could not be opened."))
        } finally {
            password?.fill('\u0000')
        }
    }

    /**
     * Restores a backup. The file is validated first — an invalid file
     * returns [ImportResult.Invalid] and nothing on the device changes.
     * REPLACE wipes local data before restoring; MERGE keeps what is
     * here and adds only missing rows. The caller must already have the
     * user's confirmation for the chosen mode.
     */
    suspend fun importFrom(
        bytes: ByteArray,
        mode: ImportMode,
        password: CharArray? = null
    ): ImportResult = withContext(Dispatchers.IO) {
        try {
            val parsed = parseAndValidate(bytes, password)
            if (parsed.problems.isNotEmpty()) {
                return@withContext ImportResult.Invalid(parsed.problems)
            }
            applyImport(parsed.document, mode)
        } catch (e: BackupFormatException) {
            ImportResult.Invalid(listOf(e.message ?: "This file is not a valid Daily Discipline backup."))
        } catch (e: BackupCryptoException) {
            ImportResult.Invalid(listOf(e.message ?: "This backup could not be opened."))
        } finally {
            password?.fill('\u0000')
        }
    }

    // ------------------------------------------------------------------
    // Parsing + validation (shared by validate() and importFrom()).
    // ------------------------------------------------------------------

    private data class ParsedBackup(
        val document: BackupDocument,
        val problems: List<String>
    )

    private fun parseAndValidate(bytes: ByteArray, password: CharArray?): ParsedBackup {
        if (bytes.size > MAX_BACKUP_BYTES) {
            throw BackupFormatException(
                "This backup file is too large (${bytes.size / 1_048_576} MB). " +
                    "Daily Discipline only opens backups up to ${MAX_BACKUP_BYTES / 1_048_576} MB."
            )
        }
        val document = parseBackup(bytes, password)
        return ParsedBackup(document, validateBackupDocument(document))
    }

    /** Decrypts when needed, then parses the JSON. Throws on any problem. */
    private fun parseBackup(bytes: ByteArray, password: CharArray?): BackupDocument {
        if (BackupCrypto.isEncryptedBackup(bytes)) {
            if (password == null || password.isEmpty()) {
                throw BackupCryptoException(
                    "This backup is password-protected. Enter the password you used when you exported it."
                )
            }
            val plain = BackupCrypto.decryptBackup(bytes, password)
            return BackupDocument.fromJsonText(String(plain, Charsets.UTF_8))
        }
        // Plain JSON. A password supplied for a plain file is ignored.
        return BackupDocument.fromJsonText(String(bytes, Charsets.UTF_8))
    }

    // ------------------------------------------------------------------
    // Applying an import.
    // ------------------------------------------------------------------

    private suspend fun applyImport(document: BackupDocument, mode: ImportMode): ImportResult.Success {
        val summary = document.toSummary()
        return when (mode) {
            ImportMode.REPLACE -> applyReplace(document, summary)
            ImportMode.MERGE -> applyMerge(document, summary)
        }
    }

    private suspend fun applyReplace(
        document: BackupDocument,
        summary: BackupSummary
    ): ImportResult.Success {
        // Step 1: wipe both databases. Each clear runs in its own
        // transaction. If the app is killed between the wipe and the
        // insert below, just run the import again — the backup file is
        // untouched, so nothing is lost. The TimeDatabase wipe also
        // clears any running stopwatch on this device.
        appDatabase.clearAllTables()
        timeDatabase.clearAllTables()

        // Step 2: restore, in one transaction per database. Task ids are
        // regenerated by Room; the map below lets sessions keep their
        // task links (backup task id -> new local task id).
        val taskIdMap = mutableMapOf<Long, Long>()
        appDatabase.withTransaction {
            val taskDao = appDatabase.taskDao()
            for (backupTask in document.tasks) {
                taskIdMap[backupTask.id] = taskDao.insert(backupTask.toTask())
            }
            appDatabase.dayRecordDao()
                .insertAll(document.dayRecords.map { it.toDayRecord() })
        }
        timeDatabase.withTransaction {
            val sessionDao = timeDatabase.timeSessionDao()
            for (backupSession in document.timeSessions) {
                sessionDao.insert(
                    backupSession.toTimeSession(taskIdMap[backupSession.taskId])
                )
            }
        }
        applyPreferences(document.preferences)
        // The imported data IS the seeded state — never let initialize()
        // seed the 15 defaults over it on the next launch.
        settings.setSeeded()
        return ImportResult.Success(
            summary = summary,
            inserted = InsertedCounts(
                tasks = document.tasks.size,
                dayRecords = document.dayRecords.size,
                timeSessions = document.timeSessions.size
            ),
            skippedDuplicates = InsertedCounts(),
            droppedReminders = document.reminderCount,
            mode = ImportMode.REPLACE
        )
    }

    private suspend fun applyMerge(
        document: BackupDocument,
        summary: BackupSummary
    ): ImportResult.Success {
        val taskIdMap = mutableMapOf<Long, Long>()
        var insertedTasks = 0
        var skippedTasks = 0
        var insertedRecords = 0
        var skippedRecords = 0
        var insertedSessions = 0
        var skippedSessions = 0

        appDatabase.withTransaction {
            val taskDao = appDatabase.taskDao()
            // Tasks already here, keyed by title + createdAt. Newly
            // inserted tasks join the map too, so a backup that lists
            // the same task twice cannot insert it twice.
            val taskByKey = taskDao.getTasksOnce()
                .associateBy { taskDedupeKey(it.title, it.createdAt) }
                .toMutableMap()
            var nextOrder = (taskDao.getMaxSortOrder() ?: -1) + 1
            for (backupTask in document.tasks) {
                val key = taskDedupeKey(backupTask.title, backupTask.createdAt)
                val existing = taskByKey[key]
                if (existing != null) {
                    taskIdMap[backupTask.id] = existing.id
                    skippedTasks++
                } else {
                    val local = backupTask.toTask().copy(sortOrder = nextOrder++)
                    val newId = taskDao.insert(local)
                    taskByKey[key] = local.copy(id = newId)
                    taskIdMap[backupTask.id] = newId
                    insertedTasks++
                }
            }
            val recordDao = appDatabase.dayRecordDao()
            val existingRecordKeys = recordDao.getAll()
                .map { dayRecordDedupeKey(it.dayKey, it.taskTitle) }
                .toSet()
            val newRecords = document.dayRecords.filter {
                dayRecordDedupeKey(it.dayKey, it.taskTitle) !in existingRecordKeys
            }
            skippedRecords = document.dayRecords.size - newRecords.size
            if (newRecords.isNotEmpty()) {
                recordDao.insertAll(newRecords.map { it.toDayRecord() })
            }
            insertedRecords = newRecords.size
        }

        timeDatabase.withTransaction {
            val sessionDao = timeDatabase.timeSessionDao()
            val existingKeys = sessionDao
                .getSessionsInRangeOnce("0000-01-01", "9999-12-31")
                .map {
                    timeSessionDedupeKey(
                        it.activityName, it.dayKey, it.startMillis, it.durationMillis
                    )
                }
                .toMutableSet()
            for (backupSession in document.timeSessions) {
                val key = timeSessionDedupeKey(
                    backupSession.activityName,
                    backupSession.dayKey,
                    backupSession.startMillis,
                    backupSession.durationMillis
                )
                if (key in existingKeys) {
                    skippedSessions++
                    continue
                }
                sessionDao.insert(
                    backupSession.toTimeSession(taskIdMap[backupSession.taskId])
                )
                existingKeys += key
                insertedSessions++
            }
        }

        // MERGE never changes the device's own settings — but mark the
        // app seeded so initialize() cannot seed defaults over data the
        // user just imported.
        settings.setSeeded()
        return ImportResult.Success(
            summary = summary,
            inserted = InsertedCounts(insertedTasks, insertedRecords, insertedSessions),
            skippedDuplicates = InsertedCounts(skippedTasks, skippedRecords, skippedSessions),
            droppedReminders = document.reminderCount,
            mode = ImportMode.MERGE
        )
    }

    /**
     * Applies the backup's preferences (REPLACE only). A "last active
     * day" in the future — from a device whose clock was ahead — would
     * make the next midnight rollover snapshot a future day, so it
     * falls back to today.
     */
    private suspend fun applyPreferences(preferences: BackupPreferences) {
        settings.setThemeMode(ThemeMode.fromName(preferences.themeMode))
        val lastDay = preferences.lastActiveDay
        val today = todayKey()
        settings.setLastActiveDay(
            if (lastDay != null && lastDay <= today) lastDay else today
        )
    }
}

/** Entity -> backup-row mappings, kept next to the format they feed. */
private fun Task.toBackup(): BackupTask = BackupTask(
    id = id,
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

private fun DayRecord.toBackup(): BackupDayRecord = BackupDayRecord(
    dayKey = dayKey,
    taskTitle = taskTitle,
    completed = completed,
    completedAt = completedAt
)

private fun TimeSession.toBackup(): BackupTimeSession = BackupTimeSession(
    taskId = taskId,
    activityName = activityName,
    category = category,
    dayKey = dayKey,
    startMillis = startMillis,
    endMillis = endMillis,
    durationMillis = durationMillis,
    description = description,
    createdAt = createdAt
)
