package com.daily.discipline.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.outlined.BarChart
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
import com.daily.discipline.InsightsViewModel
import com.daily.discipline.MainViewModel
import com.daily.discipline.TimeViewModel

/**
 * The three working destinations. History and Settings are later
 * phases — they are NOT listed here, so no fake or placeholder
 * destination can ever appear in the bar.
 *
 * Navigation is plain state, not the navigation library: three screens
 * need no NavController, no routes and no extra dependency. The stored
 * value is the enum NAME (a String) because rememberSaveable cannot
 * store an enum directly.
 */
enum class Destination(
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector
) {
    TODAY("Today", Icons.Outlined.Today, Icons.Filled.Today),
    TIME("Time", Icons.Outlined.Timer, Icons.Filled.Timer),
    INSIGHTS("Insights", Icons.Outlined.BarChart, Icons.Filled.BarChart)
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
 */
@Composable
fun MainScreen(
    mainViewModel: MainViewModel,
    timeViewModel: TimeViewModel,
    insightsViewModel: InsightsViewModel
) {
    var destinationName by rememberSaveable { mutableStateOf(Destination.TODAY.name) }
    val destination = Destination.valueOf(destinationName)
    val select: (Destination) -> Unit = { destinationName = it.name }

    when (destination) {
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
    }
}
