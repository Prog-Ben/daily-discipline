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
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.daily.discipline.DataManagementViewModel
import com.daily.discipline.OnboardingViewModel
import com.daily.discipline.SettingsViewModel
import com.daily.discipline.data.ThemeMode
import com.daily.discipline.data.TimeCategories

/**
 * The Settings screen (brief section 13).
 *
 * Every control here does something real. The theme choice, the
 * notification master switch (which cancels or restores the live
 * reminder schedules), the completed-tasks switch, the demo rows and
 * "Replay introduction" all work; Data Management opens the real
 * export/import screen.
 *
 * Things that do not exist yet — editable categories and a changeable
 * reset time — are shown as honest information text, never as switches
 * or buttons that would do nothing.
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
    var showRemoveDemoConfirm by rememberSaveable { mutableStateOf(false) }
    var demoRemovedMessage by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Settings") }) },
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
            item { SectionTitle("Appearance") }
            item {
                SettingsCard {
                    // "System" follows the phone's own theme, so picking it
                    // can look like nothing changed when the phone already
                    // uses that theme — the label and the line below say
                    // so plainly, with the phone's current theme.
                    val phoneDark = isSystemInDarkTheme()
                    ThemeOption(
                        label = "System — follows your phone",
                        detail = "Your phone is in " +
                            (if (phoneDark) "dark" else "light") +
                            " mode, so the app is " +
                            (if (phoneDark) "dark" else "light") + ".",
                        selected = themeMode == ThemeMode.SYSTEM,
                        onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) }
                    )
                    ThemeOption(
                        label = "Light",
                        selected = themeMode == ThemeMode.LIGHT,
                        onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) }
                    )
                    ThemeOption(
                        label = "Dark",
                        selected = themeMode == ThemeMode.DARK,
                        onClick = { viewModel.setThemeMode(ThemeMode.DARK) }
                    )
                }
            }

            item { SectionTitle("Notifications") }
            item {
                SettingsCard {
                    SwitchRow(
                        title = "Reminders and notifications",
                        detail = "Master switch for reminders. Turning it off " +
                            "cancels all scheduled reminders; turning it back " +
                            "on restores them.",
                        checked = notificationsEnabled,
                        onCheckedChange = { viewModel.setNotificationsEnabled(it) }
                    )
                }
            }

            item { SectionTitle("Daily reset") }
            item {
                SettingsCard {
                    InfoRow(
                        title = "Daily reset time",
                        detail = "12:00 AM — your checklist resets at midnight every day, " +
                            "and yesterday is kept in History. Changing the reset time " +
                            "is coming in a later update."
                    )
                }
            }

            item { SectionTitle("Task preferences") }
            item {
                SettingsCard {
                    SwitchRow(
                        title = "Show completed tasks",
                        detail = "When off, the Completed section is hidden on the " +
                            "Today screen. Your completed tasks are still counted.",
                        checked = showCompletedTasks,
                        onCheckedChange = { viewModel.setShowCompletedTasks(it) }
                    )
                }
            }

            item { SectionTitle("Categories") }
            item {
                SettingsCard {
                    for (category in TimeCategories.DEFAULTS) {
                        InfoRow(
                            title = TimeCategories.displayName(category),
                            detail = null
                        )
                    }
                    InfoRow(
                        title = null,
                        detail = "Adding, renaming and removing categories is coming " +
                            "in a later update."
                    )
                }
            }

            item { SectionTitle("Data management") }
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
                                text = "Export & import your data",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Back up everything, or restore a backup.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "Open data management",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { SectionTitle("Demo mode") }
            item {
                SettingsCard {
                    InfoRow(
                        title = null,
                        detail = "Demo tasks are sample tasks, always marked " +
                            "as Demo. They never count toward your statistics."
                    )
                    if (hasDemoTasks) {
                        ActionRow(
                            title = "Remove all demo data",
                            detail = "Deletes the sample tasks. Your own tasks " +
                                "are not affected.",
                            onClick = { showRemoveDemoConfirm = true }
                        )
                    } else {
                        ActionRow(
                            title = "Add the sample tasks",
                            detail = "Try the app with three sample tasks, marked " +
                                "as Demo. You can remove them any time.",
                            onClick = {
                                viewModel.insertDemoTasks()
                                demoRemovedMessage = false
                            }
                        )
                    }
                    if (!hasDemoTasks && demoRemovedMessage) {
                        InfoRow(
                            title = null,
                            detail = "Demo tasks removed."
                        )
                    }
                }
            }

            item { SectionTitle("Welcome tour") }
            item {
                SettingsCard {
                    ActionRow(
                        title = "Replay introduction",
                        detail = "See the welcome tour again.",
                        onClick = { onboardingViewModel.replayOnboarding() }
                    )
                }
            }

            item { SectionTitle("Help & tutorials") }
            item {
                SettingsCard {
                    InfoRow(
                        title = "How things work",
                        detail = "Add a task: tap + on the Today screen. Complete " +
                            "a task: tap it once. Rename or delete a task: tap " +
                            "the ⋮ button on a task, or hold it. Track time: use the stopwatch on the Time screen, " +
                            "or add time by hand. Your progress: see the Insights " +
                            "screen. Your past days: see the History screen. " +
                            "Your data: back it up from Data management above."
                    )
                }
            }

            item { SectionTitle("About") }
            item {
                SettingsCard {
                    InfoRow(title = "Daily Discipline", detail = "Version 1.0")
                    InfoRow(title = null, detail = "Small steps. Every day.")
                }
            }

            item { SectionTitle("Privacy policy") }
            item {
                SettingsCard {
                    InfoRow(
                        title = null,
                        detail = "Your data stays on your device. Daily Discipline " +
                            "has no account, no sign-in and no cloud storage. " +
                            "Nothing you type is sent anywhere. A backup is a " +
                            "file you choose to save, and it stays wherever you " +
                            "put it. No advertising and no tracking."
                    )
                }
            }

            item { SectionTitle("Terms and conditions") }
            item {
                SettingsCard {
                    InfoRow(
                        title = null,
                        detail = "Daily Discipline is provided as-is for personal " +
                            "use. Your tasks, history and tracked time belong " +
                            "to you. Keep a backup of anything important: " +
                            "uninstalling the app deletes its data, and a lost " +
                            "backup password cannot be recovered."
                    )
                }
            }
        }
    }

    if (showRemoveDemoConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveDemoConfirm = false },
            title = { Text("Remove all demo data?") },
            text = {
                Text(
                    "The sample tasks will be deleted. Your own tasks, " +
                        "history and tracked time are not affected."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeAllDemoTasks()
                        demoRemovedMessage = true
                        showRemoveDemoConfirm = false
                    }
                ) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDemoConfirm = false }) { Text("Cancel") }
            }
        )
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
