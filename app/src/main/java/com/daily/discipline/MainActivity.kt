package com.daily.discipline

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.daily.discipline.data.AppDatabase
import com.daily.discipline.data.BackupManager
import com.daily.discipline.data.SettingsStore
import com.daily.discipline.data.TaskRepository
import com.daily.discipline.data.TimeDatabase
import com.daily.discipline.data.TimeRepository
import com.daily.discipline.ui.MainScreen
import com.daily.discipline.ui.theme.DailyDisciplineTheme
import com.daily.discipline.ui.theme.isDarkTheme

/**
 * Single launcher Activity. Everything is Compose — the old Java
 * View-based MainActivity is gone.
 *
 * Time tracking lives in its own Room database (TimeDatabase) next to
 * the tasks database (AppDatabase). Deliberately NOT merged: a merge
 * would need an untested Room Migration(1 -> 2) for the database
 * already on Ben's phone, and a wrong migration crashes the app on
 * launch. The separate database is created fresh at version 1, so
 * there is no migration risk at all.
 *
 * The back button minimizes the app instead of closing it, so the app
 * stays running and reopens right where it was left.
 */
class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel
    private lateinit var timeViewModel: TimeViewModel
    private lateinit var insightsViewModel: InsightsViewModel
    private lateinit var historyViewModel: HistoryViewModel
    private lateinit var settingsViewModel: SettingsViewModel
    private lateinit var dataManagementViewModel: DataManagementViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "daily-discipline.db"
        ).build()
        val settings = SettingsStore(applicationContext)
        val repository = TaskRepository(database, settings, applicationContext)
        viewModel = ViewModelProvider(
            this,
            MainViewModelFactory(repository, settings)
        )[MainViewModel::class.java]

        val timeDatabase = Room.databaseBuilder(
            applicationContext,
            TimeDatabase::class.java,
            "daily-discipline-time.db"
        ).build()
        val timeRepository = TimeRepository(timeDatabase)
        timeViewModel = ViewModelProvider(
            this,
            TimeViewModelFactory(timeRepository, repository)
        )[TimeViewModel::class.java]
        insightsViewModel = ViewModelProvider(
            this,
            InsightsViewModelFactory(repository, database.dayRecordDao(), timeRepository)
        )[InsightsViewModel::class.java]
        historyViewModel = ViewModelProvider(
            this,
            HistoryViewModelFactory(database.dayRecordDao())
        )[HistoryViewModel::class.java]
        settingsViewModel = ViewModelProvider(
            this,
            SettingsViewModelFactory(settings)
        )[SettingsViewModel::class.java]
        val backupManager = BackupManager(database, timeDatabase, settings)
        dataManagementViewModel = ViewModelProvider(
            this,
            DataManagementViewModelFactory(backupManager, applicationContext)
        )[DataManagementViewModel::class.java]

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            DailyDisciplineTheme(darkTheme = themeMode.isDarkTheme()) {
                BackHandler { moveTaskToBack(true) }
                MainScreen(
                    mainViewModel = viewModel,
                    timeViewModel = timeViewModel,
                    insightsViewModel = insightsViewModel,
                    historyViewModel = historyViewModel,
                    settingsViewModel = settingsViewModel,
                    dataManagementViewModel = dataManagementViewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // If midnight passed while the app was closed, roll over now.
        viewModel.ensureToday()
        // History only changes at the rollover, so reload it too.
        insightsViewModel.refresh()
        historyViewModel.refresh()
    }
}
