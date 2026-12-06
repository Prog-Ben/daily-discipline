package com.daily.discipline.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** One welcome slide: heading and description are the brief's exact words (section 03). */
data class OnboardingSlide(
    val heading: String,
    val description: String,
    val icon: ImageVector
)

/**
 * The full welcome tour (brief section 03), word for word.
 * Illustrations are large tinted icons for now — the project has no
 * illustration assets yet, and the branding step (section 18) is
 * where real artwork belongs. The words are the final copy either way.
 */
val ONBOARDING_SLIDES: List<OnboardingSlide> = listOf(
    OnboardingSlide(
        heading = "Welcome to Daily Discipline.",
        description = "Your day, your goals, your progress. A simple place " +
            "to organize what matters to you.",
        icon = Icons.Filled.WbSunny
    ),
    OnboardingSlide(
        heading = "Everything in its place.",
        description = "Create tasks, organize habits and separate incomplete " +
            "activities from completed ones.",
        icon = Icons.Filled.Checklist
    ),
    OnboardingSlide(
        heading = "Make your 24 hours count.",
        description = "Track your activities, understand your time and " +
            "compare your planned goals with your actual progress.",
        icon = Icons.Filled.Timer
    ),
    OnboardingSlide(
        heading = "Progress you can see.",
        description = "Review completed tasks, daily statistics, historical " +
            "records and personal consistency.",
        icon = Icons.Filled.BarChart
    ),
    OnboardingSlide(
        heading = "Your information belongs to you.",
        description = "Your personal data stays on your device. Export a " +
            "backup whenever you want and restore it whenever you return.",
        icon = Icons.Filled.Shield
    ),
    OnboardingSlide(
        heading = "Ready to begin?",
        description = "Start small. Stay consistent. Build your own discipline.",
        icon = Icons.Filled.Flag
    )
)

/**
 * Full-screen welcome tour, shown on first launch.
 *
 * Horizontal sliding pages with page indicators, Next/Back, Skip,
 * and a GET STARTED button on the final page (brief section 03).
 * Skipping or finishing both call [onFinished] — the UI step records
 * completion in SettingsStore there, so the tour never shows again
 * unless the user replays it from Settings.
 */
@Composable
fun OnboardingScreen(onFinished: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { ONBOARDING_SLIDES.size })
    val scope = rememberCoroutineScope()
    val lastIndex = ONBOARDING_SLIDES.lastIndex
    val isLastPage = pagerState.currentPage == lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            // The app draws edge to edge, so without this the bottom row
            // sits behind the phone's navigation bar and looks cut off,
            // and Skip sits under the status bar.
            .safeDrawingPadding()
            // Paint our own background from the app theme: the window
            // background follows the PHONE's night mode, so without this
            // a Light theme on a dark phone shows dark text on a dark
            // background (unreadable heading).
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            if (!isLastPage) {
                TextButton(onClick = onFinished) { Text("Skip") }
            } else {
                // Keeps the layout from jumping when Skip disappears.
                Spacer(modifier = Modifier.height(48.dp))
            }
        }

        // The whole group (slide + dots + buttons) sits together,
        // centred in the remaining space: the message is never far
        // above the buttons, and the buttons never hug the bottom edge.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
            ) { page ->
                OnboardingPage(slide = ONBOARDING_SLIDES[page])
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                for (index in ONBOARDING_SLIDES.indices) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == pagerState.currentPage) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pagerState.currentPage > 0) {
                    TextButton(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        }
                    ) { Text("Back") }
                } else {
                    Spacer(modifier = Modifier.size(64.dp, 48.dp))
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isLastPage) {
                    Button(onClick = onFinished) { Text("GET STARTED") }
                } else {
                    Button(
                        onClick = {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    ) { Text("Next") }
                }
            }
        }
    }
}

@Composable
private fun OnboardingPage(slide: OnboardingSlide) {
    // Centred inside the pager: the pager itself now sits in a group
    // with the dots and buttons, so the slide is never pushed to the
    // bottom of a tall screen.
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = slide.icon,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = slide.heading,
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = slide.description,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
