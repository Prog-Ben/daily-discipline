package com.daily.discipline.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Reorder
import androidx.compose.material.icons.filled.SettingsBrightness
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daily.discipline.MainViewModel
import com.daily.discipline.R
import com.daily.discipline.data.Task
import com.daily.discipline.data.ThemeMode
import com.daily.discipline.data.formatFullDate
import com.daily.discipline.data.formatResetTime
import java.util.Calendar
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.longPressDraggableHandle
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The Today screen: the whole Phase 1 app.
 *
 * - Top bar with the completion percentage and task count.
 * - Incomplete tasks, then a collapsible Completed section. Tapping a
 *   task moves it between the two immediately; tapping a completed task
 *   undoes it.
 * - Long-press a task to rename it, set a reminder, or delete it.
 * - A theme button in the top bar cycles System → Light → Dark.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    viewModel: MainViewModel,
    currentDestination: Destination = Destination.TODAY,
    onDestinationSelected: (Destination) -> Unit = {}
) {
    val tasks by viewModel.tasks.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val showCompletedTasks by viewModel.showCompletedTasks.collectAsState()
    val reminderNotice by viewModel.reminderNotice.collectAsState()
    val resetHour by viewModel.resetHour.collectAsState()
    val resetMinute by viewModel.resetMinute.collectAsState()
    val reminderTaskIds by viewModel.reminderTaskIds.collectAsState()

    val incomplete = tasks.filter { !it.isCompleted }
    val completed = tasks.filter { it.isCompleted }
    val total = tasks.size
    val done = completed.size
    val percent = if (total == 0) 0 else (done * 100 / total)

    var showAddDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<Task?>(null) }
    var reminderTask by remember { mutableStateOf<Task?>(null) }
    var completedExpanded by rememberSaveable { mutableStateOf(true) }
    // Reorder mode: drag handles appear on incomplete tasks. Only the
    // incomplete list is reorderable — completed tasks keep their order.
    // Moves are keyed by task id (the LazyColumn item keys), so the
    // header items above the list cannot shift the math. This follows
    // the library README exactly: the reorderable state wraps a plain
    // LazyListState, the LazyColumn uses that state, and the drag
    // handle is Modifier.longPressDraggableHandle() inside the
    // ReorderableItem scope — there is no .reorderable() modifier and
    // no detectReorderAfterLongPress in this library.
    var reorderMode by rememberSaveable { mutableStateOf(false) }
    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val fromId = from.key as? Long
        val toId = to.key as? Long
        if (fromId != null && toId != null) viewModel.moveTask(fromId, toId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.today_title)) },
                actions = {
                    IconButton(
                        onClick = { reorderMode = !reorderMode },
                        content = {
                            Icon(
                                Icons.Filled.Reorder,
                                contentDescription = if (reorderMode) {
                                    stringResource(R.string.today_done_reordering)
                                } else {
                                    stringResource(R.string.today_reorder)
                                },
                                tint = if (reorderMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    )
                    IconButton(
                        onClick = { viewModel.setThemeMode(themeMode.next()) },
                        content = {
                            Icon(
                                imageVector = when (themeMode) {
                                    ThemeMode.LIGHT -> Icons.Filled.LightMode
                                    ThemeMode.DARK -> Icons.Filled.DarkMode
                                    ThemeMode.SYSTEM -> Icons.Filled.SettingsBrightness
                                },
                                contentDescription = stringResource(
                                    R.string.today_theme_desc, themeMode.displayName()
                                )
                            )
                        }
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.today_add_task))
            }
        },
        bottomBar = {
            AppBottomBar(current = currentDestination, onSelect = onDestinationSelected)
        }
    ) { innerPadding ->
        LazyColumn(
            state = lazyListState,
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
                Text(
                    text = formatFullDate(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.today_completed_count, done, total),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(R.string.today_percent, percent),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            item {
                LinearProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
            item {
                Text(
                    text = stringResource(
                        R.string.today_reset_text,
                        formatResetTime(resetHour, resetMinute)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            // One-shot feedback after setting a reminder (or finding out
            // reminders are off). Dismissed with OK.
            if (reminderNotice != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = reminderNotice!!,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.clearReminderNotice() }) {
                                Text(stringResource(R.string.common_ok))
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.today_incomplete, incomplete.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            if (incomplete.isEmpty()) {
                item {
                    Text(
                        text = if (total == 0) {
                            stringResource(R.string.today_no_tasks)
                        } else {
                            stringResource(R.string.today_all_done)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
            items(incomplete, key = { it.id }) { task ->
                ReorderableItem(reorderableState, key = task.id) { _ ->
                    TaskRow(
                        task = task,
                        onToggle = { viewModel.toggleTask(it) },
                        onRename = { editingTask = it },
                        onDelete = { viewModel.deleteTask(it) },
                        onSetReminder = { reminderTask = it },
                        hasReminder = task.id in reminderTaskIds,
                        onCancelReminder = { viewModel.cancelTaskReminder(it) },
                        // longPressDraggableHandle only resolves inside
                        // the ReorderableItem scope — that is why it is
                        // built here, not inside TaskRow.
                        dragHandleModifier = if (reorderMode) {
                            Modifier.longPressDraggableHandle()
                        } else {
                            Modifier
                        }
                    )
                }
            }

            // The Completed section is hidden entirely when the user
            // turned it off in Settings — the tasks are still there, and
            // the percentage still counts them.
            if (showCompletedTasks) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { completedExpanded = !completedExpanded }
                            .padding(top = 12.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.today_completed, completed.size),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (completedExpanded) {
                                Icons.Filled.KeyboardArrowUp
                            } else {
                                Icons.Filled.KeyboardArrowDown
                            },
                            contentDescription = if (completedExpanded) {
                                stringResource(R.string.today_collapse_completed)
                            } else {
                                stringResource(R.string.today_expand_completed)
                            }
                        )
                    }
                }
                if (completedExpanded) {
                    if (completed.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.today_nothing_completed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    items(completed, key = { it.id }) { task ->
                        TaskRow(
                            task = task,
                            onToggle = { viewModel.toggleTask(it) },
                            onRename = { editingTask = it },
                            onDelete = { viewModel.deleteTask(it) },
                            onSetReminder = { reminderTask = it },
                            hasReminder = task.id in reminderTaskIds,
                            onCancelReminder = { viewModel.cancelTaskReminder(it) }
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.today_motto),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (showAddDialog) {
        AddTaskDialog(
            onDismiss = { showAddDialog = false },
            onSave = { title, description, category, priority, isRecurring, targetMinutes ->
                viewModel.addTask(
                    title, description, category, priority, isRecurring, targetMinutes
                )
                showAddDialog = false
            }
        )
    }

    editingTask?.let { task ->
        AddTaskDialog(
            existing = task,
            onDismiss = { editingTask = null },
            onSave = { title, description, category, priority, isRecurring, targetMinutes ->
                viewModel.updateTask(
                    task, title, description, category, priority,
                    isRecurring, targetMinutes
                )
                editingTask = null
            }
        )
    }

    // Long-press → Set reminder: pick a time of day. The reminder fires
    // at the next occurrence of that time (today if still ahead, else
    // tomorrow). The picker opens at one hour from now.
    reminderTask?.let { task ->
        val initial = Calendar.getInstance().apply {
            add(Calendar.HOUR_OF_DAY, 1)
        }
        AppTimePickerDialog(
            title = stringResource(R.string.today_set_reminder),
            initialHour = initial.get(Calendar.HOUR_OF_DAY),
            initialMinute = initial.get(Calendar.MINUTE),
            onDismiss = { reminderTask = null },
            onConfirm = { hour, minute ->
                viewModel.scheduleTaskReminder(task, hour, minute)
                reminderTask = null
            }
        )
    }
}

private fun ThemeMode.next(): ThemeMode = when (this) {
    ThemeMode.SYSTEM -> ThemeMode.LIGHT
    ThemeMode.LIGHT -> ThemeMode.DARK
    ThemeMode.DARK -> ThemeMode.SYSTEM
}

private fun ThemeMode.displayName(): String = when (this) {
    // The System choice follows the phone, so a tap on it can look
    // like nothing changed when the phone already uses that theme.
    ThemeMode.SYSTEM -> "System (follows your phone)"
    ThemeMode.LIGHT -> "Light"
    ThemeMode.DARK -> "Dark"
}
