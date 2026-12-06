package com.daily.discipline.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.daily.discipline.ManualEntryPreview
import com.daily.discipline.R
import com.daily.discipline.TimeViewModel
import com.daily.discipline.data.ManualEntryResult
import com.daily.discipline.data.TimeCategories
import com.daily.discipline.data.TimeSession
import com.daily.discipline.data.formatShortDate
import com.daily.discipline.data.formatTime
import com.daily.discipline.data.hourOf
import com.daily.discipline.data.millisForDayAndTime
import com.daily.discipline.data.minuteOf
import com.daily.discipline.data.utcDateKey
import com.daily.discipline.data.utcMillisForDayKey
import kotlinx.coroutines.launch

private enum class EntryMode { END_TIME, DURATION }

/**
 * Add a manual time entry, or edit a finished session.
 *
 * Fields follow brief section 09: activity, date, start time, end time
 * OR duration, category, optional description. Only the activity is
 * required; everything else has a sensible default.
 *
 * Save flow: the entry is validated first ([TimeViewModel.previewManualEntry]).
 * An invalid entry shows its reason in red. A valid entry that overlaps
 * existing sessions shows a warning and turns the button into
 * "Save anyway" — overlaps never block a save, because the brief's rule
 * is about not double-counting, and the totals resolve overlaps.
 */
@Composable
fun ManualEntryDialog(
    viewModel: TimeViewModel,
    existing: TimeSession? = null,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val categories by viewModel.categories.collectAsState()
    val appToday by viewModel.today.collectAsState()

    var activity by remember { mutableStateOf(existing?.activityName ?: "") }
    // No category selected for a new entry: tap a chip to select it,
    // tap it again to undo. Saving with none selected stores "Other".
    // Editing an existing session starts with its saved category.
    var category by remember { mutableStateOf(existing?.category) }
    var dayKey by remember { mutableStateOf(existing?.dayKey ?: appToday) }
    var startHour by remember {
        mutableStateOf(existing?.let { hourOf(it.startMillis) } ?: hourOf(System.currentTimeMillis()))
    }
    var startMinute by remember {
        mutableStateOf(existing?.let { minuteOf(it.startMillis) } ?: minuteOf(System.currentTimeMillis()))
    }
    var mode by remember { mutableStateOf(EntryMode.END_TIME) }
    var endHour by remember {
        mutableStateOf(
            existing?.endMillis?.let { hourOf(it) } ?: (startHour + 1) % 24
        )
    }
    var endMinute by remember {
        mutableStateOf(existing?.endMillis?.let { minuteOf(it) } ?: startMinute)
    }
    var durHours by remember {
        mutableStateOf(
            existing?.durationMillis?.let { (it / 3_600_000L).toString() } ?: "1"
        )
    }
    var durMinutes by remember {
        mutableStateOf(
            existing?.durationMillis?.let { ((it % 3_600_000L) / 60_000L).toString() } ?: "0"
        )
    }
    var description by remember { mutableStateOf(existing?.description ?: "") }

    var showDatePicker by remember { mutableStateOf(false) }
    var startPickerOpen by remember { mutableStateOf(false) }
    var endPickerOpen by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var overlapWarning by remember { mutableStateOf<List<TimeSession>?>(null) }
    var pendingSave by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var saving by remember { mutableStateOf(false) }

    /** Any input change voids a previous overlap warning (its resolved times are stale). */
    fun clearWarning() {
        overlapWarning = null
        pendingSave = null
    }

    fun savePressed() {
        if (saving) return
        scope.launch {
            saving = true
            val startMillis = millisForDayAndTime(dayKey, startHour, startMinute)
            val endMillis = if (mode == EntryMode.END_TIME) {
                millisForDayAndTime(dayKey, endHour, endMinute)
            } else {
                null
            }
            val durationMillis = if (mode == EntryMode.DURATION) {
                ((durHours.toIntOrNull() ?: 0) * 60L + (durMinutes.toIntOrNull() ?: 0)) * 60_000L
            } else {
                null
            }
            val pending = pendingSave
            if (pending != null) {
                // Warning was already shown and the user confirmed: save as-is.
                val result = saveEntry(
                    viewModel = viewModel,
                    existing = existing,
                    activity = activity,
                    category = category,
                    dayKey = dayKey,
                    startMillis = startMillis,
                    endMillis = pending.first,
                    durationMillis = pending.second,
                    description = description
                )
                saving = false
                when (result) {
                    is ManualEntryResult.Success -> onSaved()
                    is ManualEntryResult.Invalid -> errorText = result.reason
                }
                return@launch
            }
            when (
                val preview = viewModel.previewManualEntry(
                    activityName = activity,
                    category = TimeCategories.normalize(category),
                    dayKey = dayKey,
                    startMillis = startMillis,
                    endMillis = endMillis,
                    durationMillis = durationMillis,
                    excludeId = existing?.id ?: -1L
                )
            ) {
                is ManualEntryPreview.Invalid -> {
                    saving = false
                    errorText = preview.reason
                }
                is ManualEntryPreview.Ready -> {
                    if (preview.overlaps.isEmpty()) {
                        val result = saveEntry(
                            viewModel = viewModel,
                            existing = existing,
                            activity = activity,
                            category = category,
                            dayKey = dayKey,
                            startMillis = startMillis,
                            endMillis = preview.endMillis,
                            durationMillis = preview.durationMillis,
                            description = description
                        )
                        saving = false
                        when (result) {
                            is ManualEntryResult.Success -> onSaved()
                            is ManualEntryResult.Invalid -> errorText = result.reason
                        }
                    } else {
                        saving = false
                        overlapWarning = preview.overlaps
                        pendingSave = preview.endMillis to preview.durationMillis
                        errorText = null
                    }
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (existing == null) {
                        R.string.manual_entry_title
                    } else {
                        R.string.manual_edit_title
                    }
                )
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = activity,
                    onValueChange = { activity = it; clearWarning() },
                    label = { Text(stringResource(R.string.manual_activity_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    stringResource(R.string.manual_category_label),
                    style = MaterialTheme.typography.labelMedium
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (option in categories) {
                        FilterChip(
                            selected = category == option,
                            onClick = {
                                category = if (category == option) null else option
                                clearWarning()
                            },
                            label = { Text(TimeCategories.displayName(option)) }
                        )
                    }
                }

                Text(
                    stringResource(R.string.manual_date_label),
                    style = MaterialTheme.typography.labelMedium
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(formatShortDate(dayKey), modifier = Modifier.fillMaxWidth())
                }

                Text(
                    stringResource(R.string.manual_start_label),
                    style = MaterialTheme.typography.labelMedium
                )
                OutlinedButton(
                    onClick = { startPickerOpen = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        formatTime(millisForDayAndTime(dayKey, startHour, startMinute)),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    stringResource(R.string.manual_end_section),
                    style = MaterialTheme.typography.labelMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == EntryMode.END_TIME,
                        onClick = { mode = EntryMode.END_TIME; clearWarning() },
                        label = { Text(stringResource(R.string.manual_end_label)) }
                    )
                    FilterChip(
                        selected = mode == EntryMode.DURATION,
                        onClick = { mode = EntryMode.DURATION; clearWarning() },
                        label = { Text(stringResource(R.string.manual_duration_label)) }
                    )
                }
                if (mode == EntryMode.END_TIME) {
                    OutlinedButton(
                        onClick = { endPickerOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            formatTime(millisForDayAndTime(dayKey, endHour, endMinute)),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        text = stringResource(R.string.manual_end_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = durHours,
                            onValueChange = { durHours = it.filter { ch -> ch.isDigit() }.take(3); clearWarning() },
                            label = { Text(stringResource(R.string.manual_hours)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = durMinutes,
                            onValueChange = { durMinutes = it.filter { ch -> ch.isDigit() }.take(2); clearWarning() },
                            label = { Text(stringResource(R.string.manual_minutes)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; clearWarning() },
                    label = { Text(stringResource(R.string.task_description_label)) },
                    modifier = Modifier.fillMaxWidth()
                )

                overlapWarning?.let { overlaps ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = stringResource(R.string.manual_overlap_title),
                                style = MaterialTheme.typography.labelMedium
                            )
                            for (other in overlaps) {
                                Text(
                                    text = "• ${other.activityName} — " +
                                        "${formatTime(other.startMillis)}–" +
                                        "${formatTime(other.endMillis ?: other.startMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = stringResource(R.string.manual_overlap_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                errorText?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = activity.isNotBlank() && !saving,
                onClick = { savePressed() }
            ) {
                Text(
                    stringResource(
                        when {
                            pendingSave != null -> R.string.manual_save_anyway
                            existing == null -> R.string.common_add
                            else -> R.string.common_save
                        }
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )

    if (showDatePicker) {
        AppDatePickerDialog(
            initialSelectedDateMillis = utcMillisForDayKey(dayKey),
            onDismiss = { showDatePicker = false },
            onConfirm = { millis ->
                dayKey = utcDateKey(millis)
                clearWarning()
                showDatePicker = false
            }
        )
    }
    if (startPickerOpen) {
        AppTimePickerDialog(
            title = stringResource(R.string.manual_start_label),
            initialHour = startHour,
            initialMinute = startMinute,
            onDismiss = { startPickerOpen = false },
            onConfirm = { hour, minute ->
                startHour = hour
                startMinute = minute
                clearWarning()
                startPickerOpen = false
            }
        )
    }
    if (endPickerOpen) {
        AppTimePickerDialog(
            title = stringResource(R.string.manual_end_label),
            initialHour = endHour,
            initialMinute = endMinute,
            onDismiss = { endPickerOpen = false },
            onConfirm = { hour, minute ->
                endHour = hour
                endMinute = minute
                clearWarning()
                endPickerOpen = false
            }
        )
    }
}

/** Calls the right repository path for add vs edit. Add has no task link yet (see report). */
private suspend fun saveEntry(
    viewModel: TimeViewModel,
    existing: TimeSession?,
    activity: String,
    category: String?,
    dayKey: String,
    startMillis: Long,
    endMillis: Long,
    durationMillis: Long,
    description: String
): ManualEntryResult {
    val cleanDescription = description.trim().takeIf { it.isNotEmpty() }
    // No category selected stores "Other" — the repository normalizes
    // again, so this is belt and braces, never a different value.
    val cleanCategory = TimeCategories.normalize(category)
    return if (existing == null) {
        viewModel.saveManualEntry(
            activityName = activity,
            category = cleanCategory,
            dayKey = dayKey,
            startMillis = startMillis,
            endMillis = endMillis,
            durationMillis = durationMillis,
            taskId = null,
            description = cleanDescription
        )
    } else {
        viewModel.saveEditedSession(
            session = existing,
            activityName = activity,
            category = cleanCategory,
            dayKey = dayKey,
            startMillis = startMillis,
            endMillis = endMillis,
            taskId = existing.taskId,
            description = cleanDescription
        )
    }
}
