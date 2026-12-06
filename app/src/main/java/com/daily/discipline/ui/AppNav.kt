package com.daily.discipline.ui

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import com.daily.discipline.DataManagementViewModel
import com.daily.discipline.HistoryViewModel
import com.daily.discipline.InsightsViewModel
import com.daily.discipline.MainViewModel
import com.daily.discipline.OnboardingViewModel
import com.daily.discipline.SettingsViewModel
import com.daily.discipline.TimeViewModel

/**
 * The destinations. Home is first and is the default landing screen:
 * a small dashboard with today's progress. Data Management lives
 * inside Settings as a real sub-screen, not a bottom-bar destination.
 *
 * Navigation is plain state, not the navigation library: six screens
 * need no NavController, no routes and no extra dependency. The stored
 * value is the enum NAME (a String) because rememberSaveable cannot
 * store an enum directly.
 */
enum class Destination(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    HOME("Home", Icons.Outlined.Home, Icons.Filled.Home),
    TODAY("Today", Icons.Outlined.Today, Icons.Filled.Today),
    TIME("Time", Icons.Outlined.Timer, Icons.Filled.Timer),
    INSIGHTS("Insights", Icons.Outlined.BarChart, Icons.Filled.BarChart),
    HISTORY("History", Icons.Outlined.History, Icons.Filled.History),
    SETTINGS("Settings", Icons.Outlined.Settings, Icons.Filled.Settings)
}

/** The shared bottom bar, used by every screen's Scaffold. */
@Composable
fun AppBottomBar(
    current: Destination,
    onSelect: (Destination) -> Unit
) {
    NavigationBar {
        for (destination in Destination.entries) {
            NavigationBarItem(
                selected = current == destination,
                onClick = { onSelect(destination) },
                icon = {
                    Icon(
                        imageVector = if (current == destination) {
                            destination.selectedIcon
                        } else {
                            destination.icon
                        },
                        contentDescription = destination.label
                    )
                },
                label = { Text(destination.label) }
            )
        }
    }
}

/**
 * The app's root screen: holds the current destination and shows the
 * matching screen. Each screen keeps its own Scaffold (top bar, FAB)
 * and renders [AppBottomBar] as its bottom bar.
 *
 * Back navigation is a real stack: tapping a bottom-bar tab pushes the
 * previous destination (never a duplicate of the one already showing),
 * and the back button pops one step. The Data Management sub-screen
 * inside Settings is part of that stack too — back closes it first,
 * then pops to the previous tab. Only at the root (Home) with no
 * sub-screen open does back call [onBackAtRoot], which minimizes the
 * app instead of closing it.
 */
@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    timeViewModel: TimeViewModel,
    insightsViewModel: InsightsViewModel,
    historyViewModel: HistoryViewModel,
    settingsViewModel: SettingsViewModel,
    dataManagementViewModel: DataManagementViewModel,
    onboardingViewModel: OnboardingViewModel,
    onBackAtRoot: () -> Unit = {}
) {
    var stack by rememberSaveable { mutableStateOf(listOf(Destination.HOME.name)) }
    var showDataManagement by rememberSaveable { mutableStateOf(false) }
    val destination = Destination.valueOf(stack.last())
    val select: (Destination) -> Unit = { next ->
        showDataManagement = false
        if (next.name != stack.last()) {
            stack = stack + next.name
        }
    }

    BackHandler {
        when {
            showDataManagement -> showDataManagement = false
            stack.size > 1 -> stack = stack.dropLast(1)
            else -> onBackAtRoot()
        }
    }

    when (destination) {
        Destination.HOME -> HomeScreen(
            mainViewModel = mainViewModel,
            timeViewModel = timeViewModel,
            insightsViewModel = insightsViewModel,
            currentDestination = destination,
            onDestinationSelected = select
        )
        Destination.TODAY -> TodayScreen(
            viewModel = mainViewModel,
            currentDestination = destination,
            onDestinationSelected = select
        )
        Destination.TIME -> TimeScreen(
            viewModel = timeViewModel,
            currentDestination = destination,
            onDestinationSelected = select
        )
        Destination.INSIGHTS -> InsightsScreen(
            viewModel = insightsViewModel,
            currentDestination = destination,
            onDestinationSelected = select
        )
        Destination.HISTORY -> HistoryScreen(
            viewModel = historyViewModel,
            currentDestination = destination,
            onDestinationSelected = select
        )
        Destination.SETTINGS -> SettingsScreen(
            viewModel = settingsViewModel,
            dataManagementViewModel = dataManagementViewModel,
            onboardingViewModel = onboardingViewModel,
            currentDestination = destination,
            onDestinationSelected = select,
            showDataManagement = showDataManagement,
            onDataManagementChange = { showDataManagement = it }
        )
    }
}
