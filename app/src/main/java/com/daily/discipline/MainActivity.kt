package com.daily.discipline

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.daily.discipline.data.AppDatabase
import com.daily.discipline.data.BackupManager
import com.daily.discipline.data.ReminderDatabase
import com.daily.discipline.data.ReminderScheduler
import com.daily.discipline.data.SettingsStore
import com.daily.discipline.data.TaskRepository
import com.daily.discipline.data.TimeDatabase
import com.daily.discipline.data.TimeRepository
import com.daily.discipline.ui.DemoChoiceScreen
import com.daily.discipline.ui.MainScreen
import com.daily.discipline.ui.OnboardingScreen
import com.daily.discipline.ui.theme.DailyDisciplineTheme
import com.daily.discipline.ui.theme.isDarkTheme
import kotlinx.coroutines.launch

/**
 * Single launcher Activity. Everything is Compose — the old Java
 * View-based MainActivity is gone.
 *
 * Time tracking lives in its own Room database (TimeDatabase) next to
 * the tasks database (AppDatabase), and reminder definitions live in a
 * third one (ReminderDatabase). Deliberately NOT merged: a merge would
 * need an untested Room Migration for a database already on the user's
 * phone, and a wrong migration crashes the app on launch. Each
 * separate database is created fresh at version 1, so there is no
 * migration risk at all.
 *
 * First launch: the welcome tour shows once, then the demo choice
 * (explore the demo, or start clean). Upgrading users skip both —
 * see [OnboardingViewModel]. While the stored first-launch state is
 * still loading, a blank surface shows instead of the wrong screen.
 *
 * The back button minimizes the app instead of closing it — but only
 * at the root. Inside the main screen, back goes one step back through
 * the destinations (see [MainScreen]); during the welcome tour and
 * the demo choice, back just minimizes, so it can never skip the tour.
 */
class MainActivity : ComponentActivity() {

    private lateinit var viewModel: MainViewModel
    private lateinit var timeViewModel: TimeViewModel
    private lateinit var insightsViewModel: InsightsViewModel
    private lateinit var historyViewModel: HistoryViewModel
    private lateinit var settingsViewModel: SettingsViewModel
    private lateinit var dataManagementViewModel: DataManagementViewModel
    private lateinit var onboardingViewModel: OnboardingViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "daily-discipline.db"
        )
            // v1 → v2 adds the nullable targetMinutes column. A real
            // Migration, never a destructive fallback: an upgrade must
            // never wipe the user's tasks and history.
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()
        val settings = SettingsStore(applicationContext)
        val repository = TaskRepository(database, settings, applicationContext)
        val reminderDatabase = Room.databaseBuilder(
            applicationContext,
            ReminderDatabase::class.java,
            "daily-discipline-reminders.db"
        ).build()
        val scheduler = ReminderScheduler(applicationContext, settings, reminderDatabase)
        viewModel = ViewModelProvider(
            this,
            MainViewModelFactory(repository, settings, scheduler)
        )[MainViewModel::class.java]

        val timeDatabase = Room.databaseBuilder(
            applicationContext,
            TimeDatabase::class.java,
            "daily-discipline-time.db"
        ).build()
        val timeRepository = TimeRepository(timeDatabase, settings)
        timeViewModel = ViewModelProvider(
            this,
            TimeViewModelFactory(timeRepository, repository, settings)
        )[TimeViewModel::class.java]
        insightsViewModel = ViewModelProvider(
            this,
            InsightsViewModelFactory(
                repository, database.dayRecordDao(), timeRepository, settings
            )
        )[InsightsViewModel::class.java]
        historyViewModel = ViewModelProvider(
            this,
            HistoryViewModelFactory(database.dayRecordDao())
        )[HistoryViewModel::class.java]
        settingsViewModel = ViewModelProvider(
            this,
            SettingsViewModelFactory(repository, settings, scheduler)
        )[SettingsViewModel::class.java]
        val backupManager = BackupManager(database, timeDatabase, settings)
        dataManagementViewModel = ViewModelProvider(
            this,
            DataManagementViewModelFactory(backupManager, applicationContext)
        )[DataManagementViewModel::class.java]
        onboardingViewModel = ViewModelProvider(
            this,
            OnboardingViewModelFactory(settings)
        )[OnboardingViewModel::class.java]

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val onboardingCompleted by onboardingViewModel.completed.collectAsState()
            val demoChoiceMade by onboardingViewModel.demoChoiceMade.collectAsState()
            // Capture the delegated state into plain locals first: a
            // delegated property cannot be smart-cast after a null check.
            val completed = onboardingCompleted
            val choiceMade = demoChoiceMade
            DailyDisciplineTheme(darkTheme = themeMode.isDarkTheme()) {
                when {
                    completed == null || choiceMade == null -> {
                        // The stored first-launch state is still loading:
                        // show a blank surface, never the wrong screen.
                        // Back just minimizes here — there is nothing to
                        // go back to yet.
                        BackHandler { moveTaskToBack(true) }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                        )
                    }
                    !completed -> {
                        // Back minimizes during the tour — it must never
                        // skip the welcome screens.
                        BackHandler { moveTaskToBack(true) }
                        OnboardingScreen(
                            onFinished = { onboardingViewModel.completeOnboarding() }
                        )
                    }
                    !choiceMade -> {
                        BackHandler { moveTaskToBack(true) }
                        DemoChoiceScreen(
                            onExploreDemo = { viewModel.insertDemoTasks() },
                            onFinish = { onboardingViewModel.markDemoChoiceMade() }
                        )
                    }
                    else -> {
                        NotificationPermissionRequester(settings)
                        MainScreen(
                            mainViewModel = viewModel,
                            timeViewModel = timeViewModel,
                            insightsViewModel = insightsViewModel,
                            historyViewModel = historyViewModel,
                            settingsViewModel = settingsViewModel,
                            dataManagementViewModel = dataManagementViewModel,
                            onboardingViewModel = onboardingViewModel,
                            onBackAtRoot = { moveTaskToBack(true) }
                        )
                    }
                }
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

/**
 * Asks for the notification permission (Android 13+) at most once,
 * the first time the main screen is reached. The "asked" flag is
 * recorded before the request is launched, so a rotation or a
 * process restart can never ask twice. A denial is final: the app
 * keeps working, reminders just never show a notification, and the
 * user can still turn reminders on or off in Settings.
 */
@Composable
private fun NotificationPermissionRequester(settings: SettingsStore) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val asked by settings.notificationPermissionAsked.collectAsState(initial = null)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        // The result is intentionally ignored: a denial simply means
        // no notifications, and the app never asks again.
    }
    LaunchedEffect(asked) {
        if (asked != false) return@LaunchedEffect
        scope.launch { settings.setNotificationPermissionAsked() }
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) return@LaunchedEffect
        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
