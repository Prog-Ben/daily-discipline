package com.daily.discipline.ui

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import com.daily.discipline.SettingsViewModel
import com.daily.discipline.data.ThemeMode
import com.daily.discipline.data.TimeCategories

/**
 * The Settings screen (brief section 13).
 *
 * Every control here does something real. The theme choice, the
 * notification master switch and the completed-tasks switch all write
 * to [com.daily.discipline.data.SettingsStore]; Data Management opens
 * the real export/import screen.
 *
 * Things that do not exist yet — reminder schedules, editable
 * categories, a changeable reset time, demo mode and the welcome tour
 * — are shown as honest information text, never as switches or
 * buttons that would do nothing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    dataManagementViewModel: DataManagementViewModel,
    currentDestination: Destination,
    onDestinationSelected: (Destination) -> Unit
) {
    var showDataManagement by rememberSaveable { mutableStateOf(false) }

    if (showDataManagement) {
        DataManagementScreen(
            viewModel = dataManagementViewModel,
            currentDestination = currentDestination,
            onDestinationSelected = onDestinationSelected,
            onBack = { showDataManagement = false }
        )
        return
    }

    val themeMode by viewModel.themeMode.collectAsState()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsState()
    val showCompletedTasks by viewModel.showCompletedTasks.collectAsState()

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
                    ThemeOption(
                        label = "Follow system",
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
                        detail = "Master switch for reminders. Reminder schedules " +
                            "themselves arrive in a later update.",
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
                            .clickable { showDataManagement = true }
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
                        title = "Demo data",
                        detail = "Demo data is not set up yet. A guided demo with " +
                            "sample tasks is coming in a later update — it will " +
                            "always be clearly marked, and it will never mix with " +
                            "your real records."
                    )
                }
            }

            item { SectionTitle("Welcome tour") }
            item {
                SettingsCard {
                    InfoRow(
                        title = "Replay introduction",
                        detail = "The welcome tour is coming in the next step. Once " +
                            "it exists, you will be able to replay it from here."
                    )
                }
            }

            item { SectionTitle("Help & tutorials") }
            item {
                SettingsCard {
                    InfoRow(
                        title = "How things work",
                        detail = "Add a task: tap + on the Today screen. Complete " +
                            "a task: tap it once. Rename or delete a task: hold " +
                            "it. Track time: use the stopwatch on the Time screen, " +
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
private fun ThemeOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 8.dp)
        )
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
