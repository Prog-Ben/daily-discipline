package com.daily.discipline.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daily.discipline.R
import com.daily.discipline.TimeViewModel
import com.daily.discipline.data.TimeCategories
import com.daily.discipline.data.TimeSession
import com.daily.discipline.data.formatDurationMillis
import com.daily.discipline.data.formatFullDate
import com.daily.discipline.data.formatTime
import com.daily.discipline.data.timeByCategory
import com.daily.discipline.data.totalTrackedTimeForDay
import kotlinx.coroutines.delay

/** "01:05:09" for the live stopwatch. Hours can exceed 24 for very long runs. */
fun formatStopwatch(millis: Long): String {
    val totalSeconds = maxOf(0L, millis / 1000L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}

/**
 * The Time screen (brief section 09).
 *
 * - A stopwatch for a chosen activity and category, optionally linked
 *   to one of today's tasks. The timer state is persisted, so it
 *   survives the app closing; the elapsed time is computed from
 *   timestamps and ticks once a second while running.
 * - Today's sessions with durations, editable and deletable.
 * - Per-category totals for the day and the tracked-vs-untracked
 *   split of the 24-hour day. Untracked time stays untracked — it is
 *   never assigned to an activity.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeScreen(
    viewModel: TimeViewModel,
    currentDestination: Destination,
    onDestinationSelected: (Destination) -> Unit
) {
    val timer by viewModel.activeTimer.collectAsState()
    val sessions by viewModel.todaySessions.collectAsState()
    val tasks by viewModel.tasks.collectAsState()
    val timerError by viewModel.timerError.collectAsState()
    val categories by viewModel.categories.collectAsState()

    var showManualDialog by remember { mutableStateOf(false) }
    var editingSession by remember { mutableStateOf<TimeSession?>(null) }
    var deletingSession by remember { mutableStateOf<TimeSession?>(null) }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    // Ticks once a second while a timer runs, so the elapsed time moves.
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(timer) {
        val currentTimer = timer
        if (currentTimer != null && !currentTimer.isPaused) {
            while (true) {
                delay(1000)
                nowMillis = System.currentTimeMillis()
            }
        }
    }

    // The app-day key, reset-aware (Phase 4): a 04:00 reset means the
    // hours after midnight still belong to the previous app day.
    val today by viewModel.today.collectAsState()
    val totalToday = totalTrackedTimeForDay(today, sessions)
    val untrackedToday = maxOf(0L, 24L * 3_600_000L - totalToday)
    val byCategory = timeByCategory(sessions)
    val maxCategoryTotal = byCategory.values.maxOrNull() ?: 0L

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.time_title)) }) },
        bottomBar = {
            AppBottomBar(current = currentDestination, onSelect = onDestinationSelected)
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showManualDialog = true }) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(R.string.time_add_session)
                )
            }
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
                Text(
                    text = formatFullDate(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                StopwatchCard(
                    viewModel = viewModel,
                    categories = categories,
                    timerError = timerError,
                    nowMillis = nowMillis,
                    onDiscardClick = { showDiscardConfirm = true }
                )
            }

            item {
                Text(
                    text = stringResource(R.string.time_today),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            item {
                Text(
                    text = stringResource(
                        R.string.time_tracked_line,
                        formatDurationMillis(totalToday),
                        formatDurationMillis(untrackedToday)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (byCategory.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.time_by_category),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                items(byCategory.entries.sortedByDescending { it.value }.toList()) { (category, total) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = TimeCategories.displayName(category),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatDurationMillis(total),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = {
                            if (maxCategoryTotal <= 0L) 0f else total.toFloat() / maxCategoryTotal
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                }
            }

            item {
                Text(
                    text = stringResource(R.string.time_today_sessions, sessions.size),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            if (sessions.isEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.time_no_sessions),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
            items(sessions, key = { it.id }) { session ->
                SessionRow(
                    session = session,
                    onEdit = { editingSession = it },
                    onDelete = { deletingSession = it }
                )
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

    if (showManualDialog) {
        ManualEntryDialog(
            viewModel = viewModel,
            onDismiss = { showManualDialog = false },
            onSaved = { showManualDialog = false }
        )
    }

    editingSession?.let { session ->
        ManualEntryDialog(
            viewModel = viewModel,
            existing = session,
            onDismiss = { editingSession = null },
            onSaved = { editingSession = null }
        )
    }

    deletingSession?.let { session ->
        AlertDialog(
            onDismissRequest = { deletingSession = null },
            title = { Text(stringResource(R.string.time_delete_session_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.time_delete_session_text,
                        session.activityName,
                        formatDurationMillis(session.durationMillis ?: 0L)
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSession(session)
                        deletingSession = null
                    }
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingSession = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(stringResource(R.string.time_discard_title)) },
            text = { Text(stringResource(R.string.time_discard_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.discardTimer()
                        showDiscardConfirm = false
                    }
                ) { Text(stringResource(R.string.common_discard)) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun StopwatchCard(
    viewModel: TimeViewModel,
    categories: List<String>,
    timerError: String?,
    nowMillis: Long,
    onDiscardClick: () -> Unit
) {
    val timer by viewModel.activeTimer.collectAsState()
    val tasks by viewModel.tasks.collectAsState()

    // No category selected to start: tap a chip to select it, tap it
    // again to undo. Saving with none selected stores "Other".
    var activity by remember { mutableStateOf("") }
    var category by remember { mutableStateOf<String?>(null) }
    var linkedTaskId by remember { mutableStateOf<Long?>(null) }
    var taskMenuOpen by remember { mutableStateOf(false) }
    var showAddTaskDialog by remember { mutableStateOf(false) }

    // The form clears only once the timer really started (not on tap, in
    // case the start is rejected), so a failed start never loses the input.
    LaunchedEffect(timer) {
        if (timer != null) {
            activity = ""
            category = null
            linkedTaskId = null
        }
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val active = timer
            if (active == null) {
                Text(
                    text = stringResource(R.string.time_stopwatch),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = activity,
                    onValueChange = { activity = it },
                    label = { Text(stringResource(R.string.time_activity_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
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
                            },
                            label = { Text(TimeCategories.displayName(option)) }
                        )
                    }
                }
                Box {
                    OutlinedButton(
                        onClick = { taskMenuOpen = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = linkedTaskId?.let { id ->
                                tasks.find { it.id == id }?.title
                            } ?: stringResource(R.string.time_link_task_optional),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    DropdownMenu(
                        expanded = taskMenuOpen,
                        onDismissRequest = { taskMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.time_no_task)) },
                            onClick = {
                                linkedTaskId = null
                                taskMenuOpen = false
                            }
                        )
                        for (task in tasks) {
                            DropdownMenuItem(
                                text = { Text(task.title) },
                                onClick = {
                                    linkedTaskId = task.id
                                    taskMenuOpen = false
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.time_add_task)) },
                            onClick = {
                                taskMenuOpen = false
                                showAddTaskDialog = true
                            }
                        )
                    }
                }
                Button(
                    onClick = {
                        viewModel.startTimer(
                            activityName = activity.trim(),
                            category = TimeCategories.normalize(category),
                            taskId = linkedTaskId,
                            description = null
                        )
                    },
                    enabled = activity.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Text(
                        stringResource(R.string.time_start),
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
                timerError?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            } else {
                Text(
                    text = formatStopwatch(active.elapsedMillis(nowMillis)),
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = active.activityName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                val meta = buildList {
                    add(TimeCategories.displayName(active.category))
                    if (active.isPaused) add(stringResource(R.string.time_paused))
                    active.taskId?.let { id ->
                        tasks.find { it.id == id }?.let {
                            add(stringResource(R.string.time_task_link, it.title))
                        }
                    }
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(
                        R.string.time_started, formatTime(active.sessionStartedAtMillis)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (active.isPaused) {
                        Button(
                            onClick = { viewModel.resumeTimer() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Text(
                                stringResource(R.string.time_resume),
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = { viewModel.pauseTimer() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = null)
                            Text(
                                stringResource(R.string.time_pause),
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.stopTimer() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Stop, contentDescription = null)
                        Text(
                            stringResource(R.string.time_stop),
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }
                    TextButton(onClick = onDiscardClick) {
                        Text(stringResource(R.string.common_discard))
                    }
                }
            }
        }
    }

    // "Add a new task…" in the link menu: create the task and link the
    // stopwatch to it right away.
    if (showAddTaskDialog) {
        AddTaskDialog(
            onDismiss = { showAddTaskDialog = false },
            onSave = { title, description, taskCategory, priority, isRecurring, targetMinutes ->
                viewModel.addTaskAndLink(
                    title, description, taskCategory, priority,
                    onCreated = { newId -> linkedTaskId = newId },
                    isRecurring = isRecurring,
                    targetMinutes = targetMinutes
                )
                showAddTaskDialog = false
            }
        )
    }
}

@Composable
private fun SessionRow(
    session: TimeSession,
    onEdit: (TimeSession) -> Unit,
    onDelete: (TimeSession) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = session.activityName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                val end = session.endMillis
                Text(
                    text = buildList {
                        add(TimeCategories.displayName(session.category))
                        if (end != null) {
                            add("${formatTime(session.startMillis)}–${formatTime(end)}")
                        } else {
                            add(stringResource(R.string.time_running))
                        }
                    }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!session.description.isNullOrBlank()) {
                    Text(
                        text = session.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = formatDurationMillis(session.durationMillis ?: 0L),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = { onEdit(session) }) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = stringResource(R.string.time_edit_session)
                )
            }
            IconButton(onClick = { onDelete(session) }) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.time_delete_session_desc)
                )
            }
        }
    }
}
