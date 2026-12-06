package com.daily.discipline.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.daily.discipline.DataManagementViewModel
import com.daily.discipline.ExportState
import com.daily.discipline.ImportState
import com.daily.discipline.data.BackupManager
import com.daily.discipline.data.ImportMode
import com.daily.discipline.data.formatFullDate
import com.daily.discipline.data.formatShortDate
import com.daily.discipline.data.todayKey
import java.util.Date

/**
 * The Data Management screen (brief section 12).
 *
 * Export and import go through Android's Storage Access Framework, so
 * the user always chooses where the file lives — the app never picks a
 * place on its own. Every button does the real thing:
 * - EXPORT MY DATA writes a real backup (plain JSON, or encrypted
 *   when a password is typed) and reports the bytes written.
 * - IMPORT BACKUP reads the picked file, validates it and shows what
 *   is inside, then asks Replace or Merge — nothing is overwritten
 *   until the user picks one.
 * - The uninstall warning is [BackupManager.UNINSTALL_WARNING], shown
 *   word for word.
 *
 * Passwords are never stored: they live in the text field only, are
 * passed fresh to the engine on each call, and the field is cleared
 * once the job finishes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataManagementScreen(
    viewModel: DataManagementViewModel,
    currentDestination: Destination,
    onDestinationSelected: (Destination) -> Unit,
    onBack: () -> Unit
) {
    val exportState by viewModel.exportState.collectAsState()
    val importState by viewModel.importState.collectAsState()

    // Passwords live in these fields only — never saved anywhere.
    var exportPassword by remember { mutableStateOf("") }
    var importPassword by remember { mutableStateOf("") }

    val suggestedBaseName = "daily-discipline-backup-${todayKey()}"
    val plainFileName = "$suggestedBaseName.json"
    val encryptedFileName = "$suggestedBaseName.ddbackup"

    val plainExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BackupManager.PLAIN_BACKUP_MIME_TYPE)
    ) { uri ->
        uri?.let {
            viewModel.exportTo(
                it,
                exportPassword.toCharArray().takeIf { chars -> chars.isNotEmpty() },
                plainFileName
            )
        }
    }
    val encryptedExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BackupManager.ENCRYPTED_BACKUP_MIME_TYPE)
    ) { uri ->
        uri?.let {
            viewModel.exportTo(it, exportPassword.toCharArray(), encryptedFileName)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            importPassword = ""
            viewModel.readImportFile(it)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Data management") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back to Settings")
                    }
                }
            )
        },
        bottomBar = {
            AppBottomBar(current = currentDestination, onSelect = onDestinationSelected)
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 8.dp,
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                WarningCard(text = BackupManager.UNINSTALL_WARNING)
            }

            item {
                SectionCard(title = "Export my data") {
                    Text(
                        text = "Saves everything — your tasks, history, tracked time, " +
                            "categories and settings — to a file you choose. " +
                            "No internet needed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = exportPassword,
                        onValueChange = { exportPassword = it },
                        label = { Text("Backup password (optional)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (exportPassword.isNotEmpty()) {
                        Text(
                            text = "If you lose this password, the backup cannot be opened — " +
                                "not even by us. Write it down somewhere safe.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Button(
                        onClick = {
                            if (exportPassword.isBlank()) {
                                plainExportLauncher.launch(plainFileName)
                            } else {
                                encryptedExportLauncher.launch(encryptedFileName)
                            }
                        },
                        enabled = exportState !is ExportState.Exporting,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Upload, contentDescription = null)
                        Text(
                            text = "EXPORT MY DATA",
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    when (val state = exportState) {
                        ExportState.Exporting -> LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                        is ExportState.Done -> {
                            Text(
                                text = if (state.encrypted) {
                                    "Saved ${formatBytes(state.bytesWritten)} " +
                                        "to ${state.fileName} (password-protected)."
                                } else {
                                    "Saved ${formatBytes(state.bytesWritten)} " +
                                        "to ${state.fileName}."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = {
                                exportPassword = ""
                                viewModel.resetExport()
                            }) { Text("Export another backup") }
                        }
                        is ExportState.Error -> Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        ExportState.Idle -> Unit
                    }
                }
            }

            item {
                SectionCard(title = "Import backup") {
                    Text(
                        text = "Restore a backup after reinstalling or changing phones. " +
                            "The file is checked first, and nothing is overwritten " +
                            "until you choose how.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { importLauncher.launch(arrayOf("*/*")) },
                        enabled = importState is ImportState.Idle ||
                            importState is ImportState.Error,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = null)
                        Text(
                            text = "IMPORT BACKUP",
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                    when (val state = importState) {
                        ImportState.Reading -> LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                        is ImportState.NeedsPassword -> {
                            Text(
                                text = "This backup is password-protected. Enter the " +
                                    "password you used when you exported it.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            OutlinedTextField(
                                value = importPassword,
                                onValueChange = { importPassword = it },
                                label = { Text("Backup password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    viewModel.validateWithPassword(
                                        importPassword.toCharArray()
                                    )
                                },
                                enabled = importPassword.isNotEmpty(),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("OPEN BACKUP") }
                        }
                        is ImportState.Validated -> {
                            val summary = state.summary
                            Text(
                                text = "Backup from " +
                                    formatFullDate(Date(summary.exportedAtMillis)),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${summary.taskCount} tasks · " +
                                    "${summary.dayRecordCount} history records · " +
                                    "${summary.timeSessionCount} time sessions · " +
                                    "${summary.categoryCount} categories",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (summary.historyStartDayKey != null &&
                                    summary.historyEndDayKey != null
                                ) {
                                    "History: ${formatShortDate(summary.historyStartDayKey)}" +
                                        " – ${formatShortDate(summary.historyEndDayKey)}"
                                } else {
                                    "No dated history in this backup."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "How should this backup be restored?",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                            Button(
                                onClick = {
                                    viewModel.importWithMode(
                                        ImportMode.REPLACE,
                                        importPassword.toCharArray()
                                            .takeIf { chars -> chars.isNotEmpty() }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("REPLACE EVERYTHING") }
                            Text(
                                text = "Deletes everything currently in the app, then " +
                                    "restores the backup exactly.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    viewModel.importWithMode(
                                        ImportMode.MERGE,
                                        importPassword.toCharArray()
                                            .takeIf { chars -> chars.isNotEmpty() }
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("MERGE WITH MY DATA") }
                            Text(
                                text = "Keeps what you have and adds only the records " +
                                    "you do not have yet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ImportState.Importing -> LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                        is ImportState.Done -> {
                            val result = state.result
                            Text(
                                text = "Import complete.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Added ${result.inserted.tasks} tasks, " +
                                    "${result.inserted.dayRecords} history records and " +
                                    "${result.inserted.timeSessions} time sessions.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (result.skippedDuplicates.tasks > 0 ||
                                result.skippedDuplicates.dayRecords > 0 ||
                                result.skippedDuplicates.timeSessions > 0
                            ) {
                                Text(
                                    text = "Skipped ${result.skippedDuplicates.tasks} tasks, " +
                                        "${result.skippedDuplicates.dayRecords} history records " +
                                        "and ${result.skippedDuplicates.timeSessions} time " +
                                        "sessions you already had.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (result.droppedReminders > 0) {
                                Text(
                                    text = "This backup also carried " +
                                        "${result.droppedReminders} reminders, which this " +
                                        "version of the app cannot restore yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = {
                                importPassword = ""
                                viewModel.resetImport()
                            }) { Text("Done") }
                        }
                        is ImportState.Error -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "This backup could not be used:",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                for (reason in state.reasons) {
                                    Text(
                                        text = "• $reason",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            TextButton(onClick = {
                                importPassword = ""
                                viewModel.resetImport()
                            }) { Text("Choose another file") }
                        }
                        ImportState.Idle -> Unit
                    }
                }
            }
        }
    }
}

/** The uninstall warning, shown word for word from the backup engine. */
@Composable
private fun WarningCard(text: String) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Before you uninstall",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            content()
        }
    }
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}
