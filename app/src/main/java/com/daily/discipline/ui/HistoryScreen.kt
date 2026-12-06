package com.daily.discipline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daily.discipline.HistoryViewModel
import com.daily.discipline.data.completionFromRecords
import com.daily.discipline.data.formatShortDate
import com.daily.discipline.data.formatTime
import com.daily.discipline.data.utcDateKey
import com.daily.discipline.data.utcMillisForDayKey

/**
 * The History screen (brief section 07).
 *
 * Browse past days, one day at a time — previous / next buttons, a
 * date picker, and a jump back to today. Each day shows its completed
 * and incomplete tasks with completion times, and that day's
 * completion percentage.
 *
 * This screen is strictly read-only: tapping a past record does
 * nothing, so browsing can never change history. A day with no
 * records says so honestly instead of showing 0%.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    currentDestination: Destination,
    onDestinationSelected: (Destination) -> Unit
) {
    val selectedDay by viewModel.selectedDay.collectAsState()
    val isToday by viewModel.isToday.collectAsState()
    val records by viewModel.records.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }

    val stats = completionFromRecords(selectedDay, records)
    val completed = records.filter { it.completed }
    val incomplete = records.filter { !it.completed }

    Scaffold(
        topBar = { TopAppBar(title = { Text("History") }) },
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    IconButton(onClick = { viewModel.previousDay() }) {
                        Icon(
                            Icons.Filled.ChevronLeft,
                            contentDescription = "Previous day"
                        )
                    }
                    TextButton(onClick = { showDatePicker = true }) {
                        Text(
                            text = formatShortDate(selectedDay),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = { viewModel.nextDay() },
                        enabled = !isToday
                    ) {
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = "Next day"
                        )
                    }
                    if (!isToday) {
                        TextButton(onClick = { viewModel.goToToday() }) {
                            Text("Today")
                        }
                    }
                }
            }

            if (records.isEmpty()) {
                item {
                    Text(
                        text = "No records for this day.",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        textAlign = TextAlign.Center
                    )
                }
                item {
                    Text(
                        text = "History is written at midnight, when the day rolls over. " +
                            "Days before you started using Daily Discipline have no records — " +
                            "that is normal, and nothing is invented to fill them in.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val percent = stats?.completionPercent ?: 0
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${completed.size} / ${records.size} completed",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$percent%",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { percent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .padding(top = 12.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }

                if (completed.isNotEmpty()) {
                    item {
                        Text(
                            text = "Completed (${completed.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                    items(completed, key = { it.id }) { record ->
                        HistoryRow(
                            title = record.taskTitle,
                            detail = record.completedAt?.let { "Completed at ${formatTime(it)}" }
                                ?: "Completed"
                        )
                    }
                }

                if (incomplete.isNotEmpty()) {
                    item {
                        Text(
                            text = "Not completed (${incomplete.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                    items(incomplete, key = { it.id }) { record ->
                        HistoryRow(
                            title = record.taskTitle,
                            detail = "Not completed"
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initialSelectedDateMillis = utcMillisForDayKey(selectedDay),
            onDismiss = { showDatePicker = false },
            onConfirm = { millis ->
                viewModel.selectDay(utcDateKey(millis))
                showDatePicker = false
            }
        )
    }
}

/** One past record. Deliberately not clickable — history is read-only. */
@Composable
private fun HistoryRow(title: String, detail: String) {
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
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
