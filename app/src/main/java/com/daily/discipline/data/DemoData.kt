package com.daily.discipline.data

/**
 * The optional demo experience (brief section 04): neutral sample
 * tasks and short how-to guides for someone opening the app for the
 * first time.
 *
 * HARD RULE — demo data never mixes with real records by default:
 * nothing in this file inserts, updates or deletes anything. The
 * lists below are inert data. Only the UI step may turn them into
 * real tasks, and only behind an explicit user choice ("Explore the
 * demo"). Until that choice is made, a first launch shows an empty
 * Today list, never these tasks.
 *
 * When the UI step does insert demo tasks, it must use [DemoTask.toTask],
 * which stamps them with [DEMO_CATEGORY]. That marker is how the app
 * tells demo tasks apart afterwards:
 * - "Remove all demo data" deletes exactly the tasks whose category
 *   is [DEMO_CATEGORY] — nothing else.
 * - Statistics code must exclude [DEMO_CATEGORY] tasks, so demo
 *   activity can never become fake productivity that looks like the
 *   user's own record.
 */
const val DEMO_CATEGORY = "Demo"

/** One sample task, exactly as the brief lists it (section 04). */
data class DemoTask(
    val title: String,
    val description: String? = null
) {
    /**
     * Converts this sample into a real [Task] row, stamped with the
     * demo marker. The caller — never this file — decides when to
     * insert it, and only after the user chose "Explore the demo".
     */
    fun toTask(sortOrder: Int): Task = Task(
        title = title,
        description = description,
        category = DEMO_CATEGORY,
        isRecurring = true,
        sortOrder = sortOrder
    )
}

/** True when a task is one of the inserted demo tasks. */
fun isDemoTask(task: Task): Boolean = task.category == DEMO_CATEGORY

/** Three neutral sample tasks, suited to everyone and every religion. */
val DEMO_TASKS: List<DemoTask> = listOf(
    DemoTask("Organize my workspace"),
    DemoTask("Read for 30 minutes"),
    DemoTask("Exercise for 20 minutes")
)

/**
 * One short contextual guide. The texts describe the app as it
 * actually works — add button, tap to complete, long-press to edit,
 * Time tab, Insights tab, Settings → Data Management — so the guide
 * can never promise a button that does not exist.
 */
data class DemoGuide(
    val title: String,
    val body: String
)

/** The five core guide topics: add, complete, edit, track time, view statistics. */
val DEMO_GUIDES: List<DemoGuide> = listOf(
    DemoGuide(
        title = "How to add a task",
        body = "Tap the + button on the Today screen and type a title — " +
            "that is all a task needs. You can also add a description, " +
            "a category and a priority, but none of them are required."
    ),
    DemoGuide(
        title = "How to complete a task",
        body = "Tap a task once to mark it done. Your progress bar and " +
            "percentage update at once. Tap it again in the Completed " +
            "section to undo it."
    ),
    DemoGuide(
        title = "How to edit a task",
        body = "Tap the ⋮ button on a task, or press and hold it, to open " +
            "its options: rename it, change its details, set a reminder, " +
            "or delete it."
    ),
    DemoGuide(
        title = "How to track time",
        body = "Open the Time tab. Start the stopwatch for an activity, " +
            "pause and resume it as needed, then stop it to save the " +
            "session. You can also add a session by hand with the + button."
    ),
    DemoGuide(
        title = "How to view statistics",
        body = "Open the Insights tab. It shows your completion " +
            "percentage for the day, week and month, your current and " +
            "best streaks, your totals, and a calendar heatmap of past days."
    )
)
