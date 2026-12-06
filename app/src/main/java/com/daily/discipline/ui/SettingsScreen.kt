package com.daily.discipline.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daily.discipline.DataManagementViewModel
import com.daily.discipline.OnboardingViewModel
import com.daily.discipline.R
import com.daily.discipline.SettingsViewModel
import com.daily.discipline.data.ReminderKind
import com.daily.discipline.data.ThemeMode
import com.daily.discipline.data.TimeCategories
import com.daily.discipline.data.formatResetTime

/**
 * The Settings screen (brief section 13).
 *
 * Every control here does something real. The theme choice, the
 * notification master switch (which cancels or restores the live
 * reminder schedules), the recurring reminder times, the daily reset
 * time, the editable time categories, the completed-tasks switch, the
 * demo rows and "Replay introduction" all work; Data Management opens
 * the real export/import screen.
 *
 * Renaming a category never rewrites existing sessions — they keep the
 * name they were saved with. The reset time takes effect from the next
 * reset and never wipes today's progress.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    dataManagementViewModel: DataManagementViewModel,
    onboardingViewModel: OnboardingViewModel,
    currentDestination: Destination,
    onDestinationSelected: (Destination) -> Unit,
    showDataManagement: Boolean,
    onDataManagementChange: (Boolean) -> Unit
) {
    if (showDataManagement) {
        DataManagementScreen(
            viewModel = dataManagementViewModel,
            currentDestination = currentDestination,
            onDestinationSelected = onDestinationSelected,
            onBack = { onDataManagementChange(false) }
        )
        return
    }

    val themeMode by viewModel.themeMode.collectAsState()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()
    val showCompletedTasks by viewModel.showCompletedTasks.collectAsState()
    val hasDemoTasks by viewModel.hasDemoTasks.collectAsState()
    val resetHour by viewModel.resetHour.collectAsState()
    val resetMinute by viewModel.resetMinute.collectAsState()
    val timeCategories by viewModel.timeCategories.collectAsState()
    val reminderTimes by viewModel.reminderTimes.collectAsState()
    var showRemoveDemoConfirm by rememberSaveable { mutableStateOf(false) }
    var demoRemovedMessage by rememberSaveable { mutableStateOf(false) }
    // Which time picker is open: "daily", "morning", "evening", "reset", or null.
    var timePickerTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var editingCategory by remember { mutableStateOf<String?>(null) }
    var categoryName by remember { mutableStateOf("") }
    var newCategoryName by remember { mutableStateOf("") }
    var deletingCategory by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.settings_title)) }) },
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
            item { SectionTitle(stringResource(R.string.settings_appearance)) }
            item {
                SettingsCard {
                    // "System" follows the phone's own theme, so picking it
                    // can look like nothing changed when the phone already
                    // uses that theme — the label and the line below say
                    // so plainly, with the phone's current theme.
                    val phoneDark = isSystemInDarkTheme()
                    ThemeOption(
                        label = stringResource(R.string.theme_system),
                        detail = stringResource(
                            R.string.theme_system_detail,
                            if (phoneDark) "dark" else "light",
                            if (phoneDark) "dark" else "light"
                        ),
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) }
                    )
                    ThemeOption(
                        label = stringResource(R.string.theme_light),
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) }
                    )
                    ThemeOption(
                        label = stringResource(R.string.theme_dark),
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { viewModel.setThemeMode(ThemeMode.DARK) }
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_notifications)) }
            item {
                SettingsCard {
                    SwitchRow(
                        title = stringResource(R.string.notif_master_title),
                        detail = stringResource(R.string.notif_master_detail),
                        checked = notificationsEnabled,
                        onCheckedChange = { viewModel.setNotificationsEnabled(it) }
                    )
                    // Recurring reminder times. Each row shows the time
                    // it is set for, or "Not set". Disabled while the
                    // master switch is off — the switch cancels them.
                    ReminderTimeRow(
                        title = stringResource(R.string.reminder_daily_title),
                        detail = stringResource(R.string.reminder_daily_detail),
                        time = reminderTimes[ReminderKind.DAILY],
                        enabled = notificationsEnabled,
                        onClick = { timePickerTarget = "daily" },
                        onClear = { viewModel.clearDailyReminder() }
                    )
                    ReminderTimeRow(
                        title = stringResource(R.string.reminder_morning_title),
                        detail = stringResource(R.string.reminder_morning_detail),
                        time = reminderTimes[ReminderKind.MORNING_SUMMARY],
                        enabled = notificationsEnabled,
                        onClick = { timePickerTarget = "morning" },
                        onClear = { viewModel.clearMorningSummary() }
                    )
                    ReminderTimeRow(
                        title = stringResource(R.string.reminder_evening_title),
                        detail = stringResource(R.string.reminder_evening_detail),
                        time = reminderTimes[ReminderKind.EVENING_REVIEW],
                        enabled = notificationsEnabled,
                        onClick = { timePickerTarget = "evening" },
                        onClear = { viewModel.clearEveningReview() }
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_daily_reset)) }
            item {
                SettingsCard {
                    ActionRow(
                        title = stringResource(R.string.reset_time_title),
                        detail = stringResource(
                            R.string.reset_time_detail,
                            formatResetTime(resetHour, resetMinute)
                        ),
                        onClick = { timePickerTarget = "reset" }
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_task_preferences)) }
            item {
                SettingsCard {
                    SwitchRow(
                        title = stringResource(R.string.show_completed_title),
                        detail = stringResource(R.string.show_completed_detail),
                        checked = showCompletedTasks,
                        onCheckedChange = { viewModel.setShowCompletedTasks(it) }
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_categories)) }
            item {
                SettingsCard {
                    // Renaming a category never rewrites sessions that
                    // were already saved with the old name.
                    for (category in timeCategories) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = TimeCategories.displayName(category),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    editingCategory = category
                                    categoryName = category
                                }
                            ) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = stringResource(
                                        R.string.category_rename_desc, category
                                    )
                                )
                            }
                            if (timeCategories.size > 1) {
                                IconButton(
                                    onClick = { deletingCategory = category }
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(
                                            R.string.category_delete_desc, category
                                        )
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            label = { Text(stringResource(R.string.category_new_label)) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            enabled = newCategoryName.isNotBlank(),
                            onClick = {
                                viewModel.addCategory(newCategoryName)
                                newCategoryName = ""
                            }
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = stringResource(R.string.category_add)
                            )
                        }
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.settings_data_management)) }
            item {
                SettingsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDataManagementChange(true) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Backup,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(
                                text = stringResource(R.string.data_mgmt_title),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.data_mgmt_detail),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = stringResource(R.string.data_mgmt_open),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.settings_demo_mode)) }
            item {
                SettingsCard {
                    InfoRow(
                        title = null,
                        detail = stringResource(R.string.demo_info)
                    )
                    if (hasDemoTasks) {
                        ActionRow(
                            title = stringResource(R.string.demo_remove_title),
                            detail = stringResource(R.string.demo_remove_detail),
                            onClick = { showRemoveDemoConfirm = true }
                        )
                    } else {
                        ActionRow(
                            title = stringResource(R.string.demo_add_title),
                            detail = stringResource(R.string.demo_add_detail),
                            onClick = {
                                viewModel.insertDemoTasks()
                                demoRemovedMessage = false
                            }
                        )
                    }
                    if (!hasDemoTasks && demoRemovedMessage) {
                        InfoRow(
                            title = null,
                            detail = stringResource(R.string.demo_removed)
                        )
                    }
                }
            }

            item { SectionTitle(stringResource(R.string.settings_welcome_tour)) }
            item {
                SettingsCard {
                    ActionRow(
                        title = stringResource(R.string.tour_replay_title),
                        detail = stringResource(R.string.tour_replay_detail),
                        onClick = { onboardingViewModel.replayOnboarding() }
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_help)) }
            item {
                SettingsCard {
                    InfoRow(
                        title = stringResource(R.string.help_title),
                        detail = stringResource(R.string.help_detail)
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_about)) }
            item {
                SettingsCard {
                    InfoRow(
                        title = stringResource(R.string.about_app),
                        detail = stringResource(R.string.about_version)
                    )
                    InfoRow(title = null, detail = stringResource(R.string.about_motto))
                }
            }

            item { SectionTitle(stringResource(R.string.settings_privacy)) }
            item {
                SettingsCard {
                    InfoRow(
                        title = null,
                        detail = stringResource(R.string.privacy_text)
                    )
                }
            }

            item { SectionTitle(stringResource(R.string.settings_terms)) }
            item {
                SettingsCard {
                    InfoRow(
                        title = null,
                        detail = stringResource(R.string.terms_text)
                    )
                }
            }
        }
    }

    if (showRemoveDemoConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveDemoConfirm = false },
            title = { Text(stringResource(R.string.demo_remove_confirm_title)) },
            text = {
                Text(stringResource(R.string.demo_remove_confirm_text))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeAllDemoTasks()
                        demoRemovedMessage = true
                        showRemoveDemoConfirm = false
                    }
                ) { Text(stringResource(R.string.common_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDemoConfirm = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    // Time pickers for the three recurring reminders and the reset time.
    // Initial time is the one already set, or a sensible default.
    when (timePickerTarget) {
        "daily" -> AppTimePickerDialog(
            title = stringResource(R.string.reminder_daily_time_title),
            initialHour = reminderTimes[ReminderKind.DAILY]?.first ?: 9,
            initialMinute = reminderTimes[ReminderKind.DAILY]?.second ?: 0,
            onDismiss = { timePickerTarget = null },
            onConfirm = { hour, minute ->
                viewModel.setDailyReminder(hour, minute)
                timePickerTarget = null
            }
        )
        "morning" -> AppTimePickerDialog(
            title = stringResource(R.string.reminder_morning_time_title),
            initialHour = reminderTimes[ReminderKind.MORNING_SUMMARY]?.first ?: 7,
            initialMinute = reminderTimes[ReminderKind.MORNING_SUMMARY]?.second ?: 0,
            onDismiss = { timePickerTarget = null },
            onConfirm = { hour, minute ->
                viewModel.setMorningSummary(hour, minute)
                timePickerTarget = null
            }
        )
        "evening" -> AppTimePickerDialog(
            title = stringResource(R.string.reminder_evening_time_title),
            initialHour = reminderTimes[ReminderKind.EVENING_REVIEW]?.first ?: 21,
            initialMinute = reminderTimes[ReminderKind.EVENING_REVIEW]?.second ?: 0,
            onDismiss = { timePickerTarget = null },
            onConfirm = { hour, minute ->
                viewModel.setEveningReview(hour, minute)
                timePickerTarget = null
            }
        )
        "reset" -> AppTimePickerDialog(
            title = stringResource(R.string.reset_time_picker_title),
            initialHour = resetHour,
            initialMinute = resetMinute,
            onDismiss = { timePickerTarget = null },
            onConfirm = { hour, minute ->
                viewModel.setResetTime(hour, minute)
                timePickerTarget = null
            }
        )
    }

    editingCategory?.let { oldName ->
        AlertDialog(
            onDismissRequest = { editingCategory = null },
            title = { Text(stringResource(R.string.category_rename_title)) },
            text = {
                OutlinedTextField(
                    value = categoryName,
                    onValueChange = { categoryName = it },
                    label = { Text(stringResource(R.string.category_name_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = categoryName.isNotBlank(),
                    onClick = {
                        viewModel.renameCategory(oldName, categoryName)
                        editingCategory = null
                    }
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = {
                TextButton(onClick = { editingCategory = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    deletingCategory?.let { name ->
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            title = { Text(stringResource(R.string.category_delete_title)) },
            text = {
                Text(stringResource(R.string.category_delete_text, name))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCategory(name)
                        deletingCategory = null
                    }
                ) { Text(stringResource(R.string.common_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun ReminderTimeRow(
    title: String,
    detail: String,
    time: Pair<Int, Int>?,
    enabled: Boolean,
    onClick: () -> Unit,
    onClear: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = time?.let { formatResetTime(it.first, it.second) }
                ?: stringResource(R.string.common_not_set),
            style = MaterialTheme.typography.bodyMedium,
            color = if (enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        if (time != null && enabled) {
            TextButton(onClick = onClear) { Text(stringResource(R.string.common_clear)) }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 12.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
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
            content()
        }
    }
}

@Composable
private fun ThemeOption(
    label: String,
    detail: String? = null,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge
            )
            if (detail != null) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionRow(title: String, detail: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun InfoRow(title: String?, detail: String?) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold
            )
        }
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
