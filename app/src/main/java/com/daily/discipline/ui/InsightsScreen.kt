package com.daily.discipline.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daily.discipline.InsightRange
import com.daily.discipline.InsightsViewModel
import com.daily.discipline.data.addDays
import com.daily.discipline.data.bestStreak
import com.daily.discipline.data.completionFromTasks
import com.daily.discipline.data.currentStreak
import com.daily.discipline.data.formatDurationMillis
import com.daily.discipline.data.habitConsistency
import com.daily.discipline.data.heatmapData
import com.daily.discipline.data.periodCompletion
import com.daily.discipline.data.plannedVsActual
import com.daily.discipline.data.studyAndWorkStats
import com.daily.discipline.data.timeByCategory
import com.daily.discipline.data.todayKey
import com.daily.discipline.data.totalCompletedTasks
import com.daily.discipline.data.totalTrackedTime
import com.daily.discipline.data.weekDayKeys

/**
 * The Insights screen (brief section 10).
 *
 * - Daily / weekly / monthly completion, current and best streaks,
 *   total completed tasks, total tracked time.
 * - Time by category, study & work totals, planned vs actual (targets
 *   do not exist yet, so every row honestly says "No target set").
 * - A calendar heatmap of the last five weeks. Days with no records
 *   render as EMPTY cells — never as 0%. A 0% cell only appears for a
 *   day that has records but nothing completed.
 * - Habit consistency for the habits with history.
 *
 * Every number comes from the pure functions in Insights.kt; nothing
 * here invents history.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreen(
    viewModel: InsightsViewModel,
    currentDestination: Destination,
    onDestinationSelected: (Destination) -> Unit
) {
    val range by viewModel.selectedRange.collectAsState()
    val records by viewModel.effectiveRecordsByDay.collectAsState()
    val tasks by viewModel.todayTasks.collectAsState()
    val sessions by viewModel.sessionsInRange.collectAsState()
    val rangeDays by viewModel.rangeDays.collectAsState()

    // History only changes at the midnight rollover, so reload it each
    // time this screen appears.
    LaunchedEffect(Unit) { viewModel.refresh() }

    val today = todayKey()
    val completionPercent: Int?
    val totalTasks: Int
    val doneTasks: Int
    when (range) {
        InsightRange.DAY -> {
            val stats = completionFromTasks(today, tasks)
            completionPercent = stats?.completionPercent
            totalTasks = stats?.totalTasks ?: 0
            doneTasks = stats?.completedTasks ?: 0
        }
        else -> {
            val stats = periodCompletion(rangeDays, records)
            completionPercent = stats?.completionPercent
            totalTasks = stats?.totalTasks ?: 0
            doneTasks = stats?.completedTasks ?: 0
        }
    }

    val streakNow = currentStreak(records, today)
    val streakBest = bestStreak(records)
    val totalDone = totalCompletedTasks(records)
    val trackedMillis = totalTrackedTime(sessions)
    val byCategory = timeByCategory(sessions)
    val maxCategoryTotal = byCategory.values.maxOrNull() ?: 0L
    val studyWork = studyAndWorkStats(sessions)
    val taskNames = tasks.associate { it.id to it.title }
    val planned = plannedVsActual(emptyMap(), sessions, taskNames)
    val heat = heatmapData(records)
    val heatWeeks = (4 downTo 0).map { back -> weekDayKeys(addDays(today, -7 * back)) }
    val habitTitles = (tasks.map { it.title } +
        records.values.flatten().map { it.taskTitle }).distinct()
    val consistency = habitTitles.mapNotNull { title ->
        habitConsistency(records, title)?.let { title to it }
    }.sortedByDescending { it.second }.take(6)

    Scaffold(
        topBar = { TopAppBar(title = { Text("Insights") }) },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in InsightRange.entries) {
                        FilterChip(
                            selected = range == option,
                            onClick = { viewModel.setRange(option) },
                            label = {
                                Text(
                                    when (option) {
                                        InsightRange.DAY -> "Day"
                                        InsightRange.WEEK -> "Week"
                                        InsightRange.MONTH -> "Month"
                                    }
                                )
                            }
                        )
                    }
                }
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
                            text = when (range) {
                                InsightRange.DAY -> "Today's completion"
                                InsightRange.WEEK -> "This week's completion"
                                InsightRange.MONTH -> "This month's completion"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (completionPercent != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "$doneTasks / $totalTasks tasks",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$completionPercent%",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { completionPercent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        } else {
                            Text(
                                text = "No data for this period yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    StatBox(
                        label = "Current streak",
                        value = if (streakNow == 1) "1 day" else "$streakNow days",
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        label = "Best streak",
                        value = if (streakBest == 1) "1 day" else "$streakBest days",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBox(
                        label = "Total completed",
                        value = "$totalDone tasks",
                        modifier = Modifier.weight(1f)
                    )
                    StatBox(
                        label = when (range) {
                            InsightRange.DAY -> "Tracked today"
                            InsightRange.WEEK -> "Tracked this week"
                            InsightRange.MONTH -> "Tracked this month"
                        },
                        value = formatDurationMillis(trackedMillis),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SectionTitle("Time by category")
            }
            if (byCategory.isEmpty()) {
                item {
                    Text(
                        text = "No time tracked in this period yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            for ((category, total) in byCategory.entries.sortedByDescending { it.value }) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = category,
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
                SectionTitle("Study & work")
            }
            item {
                Text(
                    text = "Study ${formatDurationMillis(studyWork.studyMillis)} · " +
                        "Work ${formatDurationMillis(studyWork.workMillis)} · " +
                        "Combined ${formatDurationMillis(studyWork.combinedMillis)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            item {
                SectionTitle("Planned vs actual")
            }
            if (planned.isEmpty()) {
                item {
                    Text(
                        text = "No tracked time in this period yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            for (row in planned) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = row.activityName,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatDurationMillis(row.actualMillis),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "No target set",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SectionTitle("Habit consistency")
            }
            if (consistency.isEmpty()) {
                item {
                    Text(
                        text = "No history yet. Consistency appears after a few days of checkmarks.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            for ((title, percent) in consistency) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${percent.toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (percent / 100.0).toFloat() },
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
                SectionTitle("Last 5 weeks")
            }
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (label in listOf("S", "M", "T", "W", "T", "F", "S")) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        for (week in heatWeeks) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                for (dayKey in week) {
                                    val percent = heat[dayKey]
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(30.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(heatmapColor(percent))
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                            )
                            Text(
                                text = "No data",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.weight(1f))
                            Text(
                                text = "Less",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                    )
                            )
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = "More",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Small steps. Every day.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Heatmap cell colour. Null means the day has no records: an empty
 * cell, never 0%. A day with records but nothing completed is the
 * palest teal, so "no data" and "0%" never look the same.
 */
@Composable
private fun heatmapColor(percent: Int?): androidx.compose.ui.graphics.Color {
    return when {
        percent == null -> MaterialTheme.colorScheme.surfaceVariant
        percent >= 100 -> MaterialTheme.colorScheme.primary
        percent >= 50 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        percent >= 1 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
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
private fun StatBox(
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
