package com.daily.discipline

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daily.discipline.data.BackupCrypto
import com.daily.discipline.data.BackupManager
import com.daily.discipline.data.BackupSummary
import com.daily.discipline.data.ImportMode
import com.daily.discipline.data.ImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

/** State of one export, from tapping EXPORT MY DATA to the result. */
sealed interface ExportState {
    data object Idle : ExportState
    data object Exporting : ExportState
    data class Done(val bytesWritten: Long, val encrypted: Boolean, val fileName: String) : ExportState
    data class Error(val message: String) : ExportState
}

/** State of one import, from picking the file to the result. */
sealed interface ImportState {
    data object Idle : ImportState
    data object Reading : ImportState
    data class NeedsPassword(val bytes: ByteArray) : ImportState
    data class Validated(val summary: BackupSummary, val bytes: ByteArray) : ImportState
    data object Importing : ImportState
    data class Done(val result: ImportResult.Success) : ImportState
    data class Error(val reasons: List<String>) : ImportState
}

/**
 * Owns the Data Management screen's state (brief section 12).
 *
 * The ViewModel does all file and engine work; the screen only shows
 * the state and asks the user to pick files through the Storage Access
 * Framework. Two rules from the engine are honoured here:
 * - A password is always passed fresh from the password field on each
 *   call ([BackupManager] clears the array after every call), so the
 *   screen passes a new `CharArray` every time and never reuses one.
 * - Nothing is ever imported without the user choosing REPLACE or
 *   MERGE first — [importWithMode] only runs from the Validated state.
 *
 * A REPLACE import wipes the local data first, so the screen shows
 * the warning next to the Replace button and this ViewModel never
 * calls it on its own.
 */
class DataManagementViewModel(
    private val backupManager: BackupManager,
    private val context: Context
) : ViewModel() {

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    // ------------------------------------------------------------------
    // Export
    // ------------------------------------------------------------------

    /**
     * Writes a backup to the SAF [uri] the user picked. [password] is
     * null or empty for a plain JSON backup, non-empty for an encrypted
     * one. [fileName] is only the name suggested to the picker, shown
     * back in the success message.
     */
    fun exportTo(uri: Uri, password: CharArray?, fileName: String) {
        _exportState.value = ExportState.Exporting
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: throw IOException("Could not open the file you picked for writing.")
                val encrypted = password != null && password.isNotEmpty()
                val bytesWritten = stream.use {
                    backupManager.exportTo(it, password)
                }
                _exportState.value = ExportState.Done(bytesWritten, encrypted, fileName)
            } catch (e: IOException) {
                _exportState.value = ExportState.Error(
                    e.message ?: "The backup could not be written."
                )
            }
        }
    }

    fun resetExport() {
        _exportState.value = ExportState.Idle
    }

    // ------------------------------------------------------------------
    // Import
    // ------------------------------------------------------------------

    /** Reads the picked file, then either asks for a password or validates it. */
    fun readImportFile(uri: Uri) {
        _importState.value = ImportState.Reading
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val bytes = readBytesCapped(uri)
                if (bytes.isEmpty()) {
                    _importState.value = ImportState.Error(
                        listOf("This file is empty. Pick a Daily Discipline backup file.")
                    )
                    return@launch
                }
                if (BackupCrypto.isEncryptedBackup(bytes)) {
                    _importState.value = ImportState.NeedsPassword(bytes)
                } else {
                    validateBytes(bytes, null)
                }
            } catch (e: IOException) {
                _importState.value = ImportState.Error(
                    listOf(e.message ?: "This file could not be read.")
                )
            }
        }
    }

    /** Opens a password-protected backup with the password the user typed. */
    fun validateWithPassword(password: CharArray) {
        val state = _importState.value
        if (state !is ImportState.NeedsPassword) return
        viewModelScope.launch(Dispatchers.Default) {
            validateBytes(state.bytes, password.toCharArray())
        }
    }

    /**
     * Runs the import the user confirmed. Only callable from the
     * Validated state — the mode was already chosen on screen.
     */
    fun importWithMode(mode: ImportMode, password: CharArray?) {
        val state = _importState.value
        if (state !is ImportState.Validated) return
        _importState.value = ImportState.Importing
        viewModelScope.launch(Dispatchers.IO) {
            when (val result = backupManager.importFrom(
                state.bytes, mode, password?.toCharArray()
            )) {
                is ImportResult.Success -> _importState.value = ImportState.Done(result)
                is ImportResult.Invalid -> _importState.value = ImportState.Error(result.reasons)
            }
        }
    }

    fun resetImport() {
        _importState.value = ImportState.Idle
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private suspend fun validateBytes(bytes: ByteArray, password: CharArray?) {
        val validation = withContext(Dispatchers.Default) {
            backupManager.validate(bytes, password?.toCharArray())
        }
        _importState.value = when (validation) {
            is com.daily.discipline.data.BackupValidation.Valid ->
                ImportState.Validated(validation.summary, bytes)
            is com.daily.discipline.data.BackupValidation.Invalid ->
                ImportState.Error(validation.reasons)
        }
    }

    /**
     * Reads a file, stopping at the engine's size limit. Throws
     * [IOException] when the file cannot be opened or is too large.
     */
    private fun readBytesCapped(uri: Uri): ByteArray {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Could not open the file you picked.")
        input.use {
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val read = it.read(buffer)
                if (read < 0) break
                total += read
                if (total > BackupManager.MAX_BACKUP_BYTES) {
                    throw IOException(
                        "This backup file is too large (${total / 1_048_576} MB). " +
                            "Daily Discipline only opens backups up to " +
                            "${BackupManager.MAX_BACKUP_BYTES / 1_048_576} MB."
                    )
                }
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }
}

class DataManagementViewModelFactory(
    private val backupManager: BackupManager,
    private val context: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(DataManagementViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return DataManagementViewModel(backupManager, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
