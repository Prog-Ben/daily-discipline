package com.daily.discipline.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.daily.discipline.R
import com.daily.discipline.data.Task
import com.daily.discipline.data.formatTime

/** "High" / "Medium" / "Low" / "" for the priority stored on a task. */
@Composable
fun priorityLabel(priority: Int): String = when (priority) {
    1 -> stringResource(R.string.priority_low)
    2 -> stringResource(R.string.priority_medium)
    3 -> stringResource(R.string.priority_high)
    else -> ""
}

/**
 * One task row.
 *
 * Tap anywhere (or the checkbox) to toggle it. The ⋮ button — or a
 * long-press — opens a small menu with Rename, Set reminder and Delete.
 * Completed tasks show their completion time and a line through the title.
 * When [dragHandleModifier] is non-empty (reorder mode on the Today
 * screen), a drag handle appears at the left edge; dragging it moves
 * the task within the incomplete list.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TaskRow(
    task: Task,
    onToggle: (Task) -> Unit,
    onRename: (Task) -> Unit,
    onDelete: (Task) -> Unit,
    onSetReminder: (Task) -> Unit = {},
    hasReminder: Boolean = false,
    onCancelReminder: (Task) -> Unit = {},
    dragHandleModifier: Modifier = Modifier,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = if (task.isCompleted) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                }
            ),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .combinedClickable(
                        onClick = { onToggle(task) },
                        onLongClick = { menuOpen = true }
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Drag handle, shown only in reorder mode. It is a
                // plain icon; the Today screen supplies the reorder
                // gesture modifier for it.
                if (dragHandleModifier != Modifier) {
                    Icon(
                        Icons.Filled.DragIndicator,
                        contentDescription = stringResource(R.string.task_drag_reorder),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = dragHandleModifier
                    )
                }
                Checkbox(
                    checked = task.isCompleted,
                    onCheckedChange = { onToggle(task) },
                    colors = CheckboxDefaults.colors(
                        checkedColor = MaterialTheme.colorScheme.primary,
                        uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp, top = 6.dp, bottom = 6.dp)
                ) {
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (task.isCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (task.isCompleted) {
                            TextDecoration.LineThrough
                        } else {
                            null
                        }
                    )
                    if (!task.description.isNullOrBlank()) {
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val meta = buildList {
                        if (!task.category.isNullOrBlank()) add(task.category)
                        val label = priorityLabel(task.priority)
                        if (label.isNotEmpty()) add(label)
                        task.targetMinutes?.let {
                            add(stringResource(R.string.task_target, it))
                        }
                        if (task.isCompleted) {
                            val at = task.completedAt
                            add(
                                if (at != null) {
                                    stringResource(R.string.task_completed_at, formatTime(at))
                                } else {
                                    stringResource(R.string.task_completed)
                                }
                            )
                        }
                    }.joinToString(" · ")
                    if (meta.isNotEmpty()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                // Visible menu button: the options used to be
                // long-press-only, and users could not find them.
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.task_options)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false }
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.task_rename)) },
                onClick = {
                    menuOpen = false
                    onRename(task)
                },
                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.task_set_reminder)) },
                onClick = {
                    menuOpen = false
                    onSetReminder(task)
                },
                leadingIcon = { Icon(Icons.Filled.Alarm, contentDescription = null) }
            )
            if (hasReminder) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.task_cancel_reminder)) },
                    onClick = {
                        menuOpen = false
                        onCancelReminder(task)
                    },
                    leadingIcon = { Icon(Icons.Filled.AlarmOff, contentDescription = null) }
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.task_delete)) },
                onClick = {
                    menuOpen = false
                    showDeleteConfirm = true
                },
                leadingIcon = { Icon(Icons.Filled.Delete, contentDescription = null) }
            )
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(stringResource(R.string.task_delete_title)) },
            text = { Text(stringResource(R.string.task_delete_text, task.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete(task)
                    }
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}
