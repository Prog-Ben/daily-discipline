package com.daily.discipline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daily.discipline.data.DayRecord
import com.daily.discipline.data.DayRecordDao
import com.daily.discipline.data.DEMO_CATEGORY
import com.daily.discipline.data.SettingsStore
import com.daily.discipline.data.Task
import com.daily.discipline.data.TaskRepository
import com.daily.discipline.data.TimeRepository
import com.daily.discipline.data.TimeSession
import com.daily.discipline.data.appDayKey
import com.daily.discipline.data.dayKeysBetween
import com.daily.discipline.data.millisUntilReset
import com.daily.discipline.data.todayKey
import com.daily.discipline.data.weekDayKeys
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Date-range selection on the Insights screen. Day = today only. */
enum class InsightRange { DAY, WEEK, MONTH }

/** First and last day key of a range that contains [today]. */
fun rangeStartEnd(range: InsightRange, today: String): Pair<String, String> = when (range) {
    InsightRange.DAY -> today to today
    InsightRange.WEEK -> {
        val days = weekDayKeys(today)
        days.first() to days.last()
    }
    InsightRange.MONTH -> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val first = SimpleDateFormatHolder.format(cal)
        cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
        first to SimpleDateFormatHolder.format(cal)
    }
}

/** Every day key in a range that contains [today]. */
fun rangeDayKeys(range: InsightRange, today: String): List<String> {
    val (start, end) = rangeStartEnd(range, today)
    return dayKeysBetween(start, end)
}

private object SimpleDateFormatHolder {
    private val format = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    fun format(cal: Calendar): String = format.format(cal.time)
}

/**
 * Owns the Insights screen's state.
 *
 * - History comes from [DayRecord] rows (one load, refreshed whenever
 *   the screen appears). Today has no DayRecord rows yet — it is still
 *   in the live task list — so [effectiveRecordsByDay] adds today's
 *   tasks as synthetic records, so weekly/monthly stats, streaks and
 *   the heatmap all include today. Nothing is invented: a day with no
 *   records (and not today) simply stays absent.
 * - Time sessions for the selected range arrive live from
 *   [TimeRepository], so a stopwatch stop or a manual entry updates
 *   Insights immediately.
 */
class InsightsViewModel(
    taskRepository: TaskRepository,
    private val dayRecordDao: DayRecordDao,
    private val timeRepository: TimeRepository,
    private val settings: SettingsStore
) : ViewModel() {

    private val _range = MutableStateFlow(InsightRange.WEEK)
    val selectedRange: StateFlow<InsightRange> = _range

    fun setRange(next: InsightRange) {
        _range.value = next
    }

    val todayTasks: StateFlow<List<Task>> = taskRepository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _recordsByDay = MutableStateFlow<Map<String, List<DayRecord>>>(emptyMap())

    /**
     * Today's day key, refreshed by the reset watcher below so the
     * ranges and the synthetic today records follow the app day even
     * when the app stays open across the reset moment. It starts as
     * the calendar day and is corrected to the reset-aware app day as
     * soon as Settings loads.
     */
    private val _today = MutableStateFlow(todayKey())

    /** The current app-day key, for screens that need it (Home). */
    val today: StateFlow<String> = _today.asStateFlow()

    /**
     * History plus today. Today's live tasks become synthetic DayRecord
     * rows so every pure Insights function can treat today like any
     * other day — including a day with no tasks yet, which contributes
     * nothing (an empty list would count as "no data", so today is only
     * added when the task list is non-empty). Demo tasks are filtered
     * out first: samples must never become statistics that look like
     * the user's own record (brief section 04).
     */
    val effectiveRecordsByDay: StateFlow<Map<String, List<DayRecord>>> =
        combine(_recordsByDay, todayTasks, _today) { records, tasks, today ->
            val realTasks = tasks.filter { it.category != DEMO_CATEGORY }
            if (realTasks.isEmpty()) {
                records
            } else {
                records + (today to realTasks.map { task ->
                    DayRecord(
                        dayKey = today,
                        taskTitle = task.title,
                        completed = task.isCompleted,
                        completedAt = task.completedAt
                    )
                })
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    /** Day keys of the selected range, for period statistics. */
    val rangeDays: StateFlow<List<String>> =
        combine(_range, _today) { range, today -> rangeDayKeys(range, today) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** Live sessions inside the selected range, for all time totals. */
    val sessionsInRange: StateFlow<List<TimeSession>> =
        combine(_range, _today) { range, today -> rangeStartEnd(range, today) }
            .flatMapLatest { (start, end) -> timeRepository.sessionsInRange(start, end) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refresh()
        viewModelScope.launch {
            _today.value = appDayKey(
                System.currentTimeMillis(),
                settings.resetHour(),
                settings.resetMinute()
            )
        }
        viewModelScope.launch {
            while (true) {
                delay(
                    millisUntilReset(
                        settings.resetHour(),
                        settings.resetMinute()
                    )
                )
                _today.value = appDayKey(
                    System.currentTimeMillis(),
                    settings.resetHour(),
                    settings.resetMinute()
                )
                refresh()
            }
        }
    }

    /** Reloads history. Called when the Insights screen appears and on resume. */
    fun refresh() {
        viewModelScope.launch {
            _recordsByDay.value = dayRecordDao.getAll().groupBy { it.dayKey }
        }
    }
}

class InsightsViewModelFactory(
    private val taskRepository: TaskRepository,
    private val dayRecordDao: DayRecordDao,
    private val timeRepository: TimeRepository,
    private val settings: SettingsStore
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InsightsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InsightsViewModel(
                taskRepository, dayRecordDao, timeRepository, settings
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
