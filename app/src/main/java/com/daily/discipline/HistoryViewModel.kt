package com.daily.discipline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.daily.discipline.data.DayRecord
import com.daily.discipline.data.DayRecordDao
import com.daily.discipline.data.addDays
import com.daily.discipline.data.todayKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Owns the History screen's state (brief section 07).
 *
 * History is read-only: browsing never modifies a record. Records are
 * written once, by the midnight rollover, and this screen only reads
 * them back through [DayRecordDao.getForDay].
 *
 * Navigation is day by day — previous / next buttons, a date picker,
 * and a jump back to today. The next button stops at today: there is
 * no history in the future. A day with no records is shown honestly
 * as an empty day, never as 0%.
 */
class HistoryViewModel(
    private val recordDao: DayRecordDao
) : ViewModel() {

    private val selectedDayFlow = MutableStateFlow(todayKey())
    private val refreshTick = MutableStateFlow(0)

    /** The day being viewed, as a local-day key ("yyyy-MM-dd"). */
    val selectedDay: StateFlow<String> = selectedDayFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), todayKey())

    /** True when the viewed day is today. */
    val isToday: StateFlow<Boolean> = selectedDayFlow
        .map { it == todayKey() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    /** The viewed day's records, reloaded whenever the day changes or [refresh] runs. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val records: StateFlow<List<DayRecord>> =
        combine(selectedDayFlow, refreshTick) { day, _ -> day }
            .flatMapLatest { day -> flow { emit(recordDao.getForDay(day)) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectDay(dayKey: String) {
        selectedDayFlow.value = dayKey
    }

    fun previousDay() {
        selectedDayFlow.value = addDays(selectedDayFlow.value, -1)
    }

    fun nextDay() {
        val next = addDays(selectedDayFlow.value, 1)
        if (next <= todayKey()) selectedDayFlow.value = next
    }

    fun goToToday() {
        selectedDayFlow.value = todayKey()
    }

    /** Re-reads the current day — safe to call on resume, after a rollover may have written it. */
    fun refresh() {
        refreshTick.value++
    }
}

class HistoryViewModelFactory(
    private val recordDao: DayRecordDao
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HistoryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return HistoryViewModel(recordDao) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
