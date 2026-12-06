package com.daily.discipline.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Today
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daily.discipline.InsightsViewModel
import com.daily.discipline.MainViewModel
import com.daily.discipline.R
import com.daily.discipline.TimeViewModel
import com.daily.discipline.data.currentStreak
import com.daily.discipline.data.formatDurationMillis
import com.daily.discipline.data.formatFullDate
import com.daily.discipline.data.totalTrackedTimeForDay
import java.util.Calendar

/**
 * The Home dashboard — the first bottom-bar tab and the default
 * landing screen.
 *
 * Nothing here is invented: the greeting comes from the time of day,
 * today's completion comes from the live task list (the same numbers
 * the Today screen shows), the streak comes from the same history the
 * Insights screen uses, and the tracked time comes from today's
 * sessions. The quick-action buttons jump straight to Today, Time
 * and Insights.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    mainViewModel: MainViewModel,
    timeViewModel: TimeViewModel,
    insightsViewModel: InsightsViewModel,
    currentDestination: Destination,
    onDestinationSelected: (Destination) -> Unit
) {
    val tasks by mainViewModel.tasks.collectAsState()
    val records by insightsViewModel.effectiveRecordsByDay.collectAsState()
    val sessions by timeViewModel.todaySessions.collectAsState()

    // History only changes at the midnight rollover, so reload it each
    // time this screen appears — same as the Insights screen.
    LaunchedEffect(Unit) { insightsViewModel.refresh() }

    // The app-day key, reset-aware (Phase 4), from the view model —
    // the streak and today's totals must follow the reset time.
    val today by insightsViewModel.today.collectAsState()
    val total = tasks.size
    val done = tasks.count { it.isCompleted }
    val percent = if (total == 0) 0 else done * 100 / total
    val streak = currentStreak(records, today)
    val trackedToday = totalTrackedTimeForDay(today, sessions)

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.home_title)) }) },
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
                Text(
                    text = stringResource(greetingForHour()),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            item {
                Text(
                    text = formatFullDate(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.home_today_progress),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (total == 0) {
                            Text(
                                text = stringResource(R.string.home_no_tasks),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(
                                        R.string.home_tasks_count, done, total
                                    ),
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
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeStatCard(
                        label = stringResource(R.string.home_current_streak),
                        value = if (streak == 1) {
                            stringResource(R.string.home_streak_one)
                        } else {
                            stringResource(R.string.home_streak_days, streak)
                        },
                        modifier = Modifier.weight(1f)
                    )
                    HomeStatCard(
                        label = stringResource(R.string.home_tracked_today),
                        value = formatDurationMillis(trackedToday),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.home_quick_actions),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onDestinationSelected(Destination.TODAY) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.Today,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text(stringResource(R.string.dest_today))
                    }
                    OutlinedButton(
                        onClick = { onDestinationSelected(Destination.TIME) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.Timer,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text(stringResource(R.string.dest_time))
                    }
                    OutlinedButton(
                        onClick = { onDestinationSelected(Destination.INSIGHTS) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.BarChart,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text(stringResource(R.string.dest_insights))
                    }
                }
            }
            item {
                Button(
                    onClick = { onDestinationSelected(Destination.TODAY) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                    if (total == 0) {
                        stringResource(R.string.home_add_first_task)
                    } else {
                        stringResource(R.string.home_open_checklist)
                    }
                )
                }
            }
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.home_motto),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** String resource for the time-of-day greeting. */
private fun greetingForHour(): Int = when (
    Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
) {
    in 0..4 -> R.string.home_greeting_night
    in 5..11 -> R.string.home_greeting_morning
    in 12..16 -> R.string.home_greeting_afternoon
    else -> R.string.home_greeting_evening
}

@Composable
private fun HomeStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
