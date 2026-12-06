package com.daily.discipline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.daily.discipline.data.DEMO_GUIDES

/**
 * The first-launch demo choice (brief section 04), shown once, right
 * after the welcome tour.
 *
 * Two honest options:
 * - "Explore the demo" inserts the three sample tasks and then shows the
 *   short how-to guides. The tasks are marked as Demo, they never
 *   count toward statistics, and they can be removed all at once from
 *   Settings → Demo mode.
 * - "Start with a clean workspace" inserts nothing.
 *
 * Both choices call [onFinish] (which records the choice), so this
 * screen never appears again. [onExploreDemo] only inserts the tasks;
 * the guides are shown here, inside this screen.
 */
@Composable
fun DemoChoiceScreen(
    onExploreDemo: () -> Unit,
    onFinish: () -> Unit
) {
    var showGuides by remember { mutableStateOf(false) }

    if (showGuides) {
        DemoGuides(onDone = onFinish)
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // Edge-to-edge drawing: keep the choice buttons clear of the
            // phone's navigation bar and the title clear of the status bar.
            .safeDrawingPadding()
            // Same theme-background fix as the tour: the window background
            // follows the phone's night mode, not the app theme.
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "How would you like to start?",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Try the app with three sample tasks, or start with a " +
                "clean workspace and add your own. The sample tasks are " +
                "marked as Demo — they never count toward your " +
                "statistics, and you can remove them all at any time " +
                "from Settings.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = {
                onExploreDemo()
                showGuides = true
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Explore the demo") }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onFinish,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Start with a clean workspace") }
    }
}

/** The five short how-to guides, shown after choosing the demo. */
@Composable
private fun DemoGuides(onDone: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            // Same theme-background fix as the tour.
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                start = 24.dp,
                end = 24.dp,
                top = 24.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Text(
                    text = "A quick tour",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            item {
                Text(
                    text = "Three sample tasks are now on your Today screen, " +
                        "marked as Demo. Here is how everything works:",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            items(DEMO_GUIDES) { guide ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = guide.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = guide.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
        ) { Text("Start using the app") }
    }
}
