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
import com.daily.discipline.data.SettingsStore
import com.daily.discipline.data.TaskRepository
import com.daily.discipline.ui.TodayScreen
import com.daily.discipline.ui.theme.DailyDisciplineTheme
import com.daily.discipline.ui.theme.isDarkTheme

/**
 * Single launcher Activity. Everything is Compose — the old Java
 * View-based MainActivity is gone.
 *
 * The back button minimizes the app instead of closing it, so the app
 * stays running and reopens right where it was left.
 */
class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel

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

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            DailyDisciplineTheme(darkTheme = themeMode.isDarkTheme()) {
                BackHandler { moveTaskToBack(true) }
                TodayScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // If midnight passed while the app was closed, roll over now.
        viewModel.ensureToday()
    }
}
