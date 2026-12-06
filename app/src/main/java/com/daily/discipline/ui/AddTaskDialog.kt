package com.daily.discipline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.daily.discipline.R
import com.daily.discipline.data.Task

private val PRIORITY_OPTIONS = listOf(
    0 to R.string.priority_none,
    1 to R.string.priority_low,
    2 to R.string.priority_medium,
    3 to R.string.priority_high
)

/**
 * Add a task, or edit (rename) an existing one.
 *
 * Only the title is required. Description, category and priority are all
 * optional — a simple task needs nothing more than a title.
 *
 * Phase 4: the dialog also asks whether the task repeats every day and
 * whether it has a daily time target in minutes. A one-time task, once
 * completed, stays in Completed and does not come back tomorrow;
 * a recurring task reseeds every day.
 */
@Composable
fun AddTaskDialog(
    existing: Task? = null,
    onDismiss: () -> Unit,
    onSave: (
        title: String, description: String?, category: String?, priority: Int,
        isRecurring: Boolean, targetMinutes: Int?
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "") }
    var priority by remember { mutableStateOf(existing?.priority ?: 0) }
    var isRecurring by remember { mutableStateOf(existing?.isRecurring ?: true) }
    var targetText by remember {
        mutableStateOf(existing?.targetMinutes?.toString() ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (existing == null) R.string.add_task_title else R.string.edit_task_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.task_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(stringResource(R.string.task_description_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(stringResource(R.string.task_category_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    stringResource(R.string.task_priority_label),
                    style = MaterialTheme.typography.labelMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((value, labelRes) in PRIORITY_OPTIONS) {
                        FilterChip(
                            selected = priority == value,
                            onClick = { priority = value },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.task_repeat_daily),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            stringResource(R.string.task_repeat_detail),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isRecurring, onCheckedChange = { isRecurring = it })
                }
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it.filter { c -> c.isDigit() } },
                    label = { Text(stringResource(R.string.task_target_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        title.trim(),
                        description.trim().takeIf { it.isNotEmpty() },
                        category.trim().takeIf { it.isNotEmpty() },
                        priority,
                        isRecurring,
                        targetText.toIntOrNull()?.takeIf { it > 0 }
                    )
                }
            ) {
                Text(
                    stringResource(
                        if (existing == null) R.string.common_add else R.string.common_save
                    )
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}
