package com.daily.discipline.data

/**
 * Time categories from brief section 09.
 *
 * Categories are stored on each [TimeSession] as free text, so a category
 * can be renamed or removed later without a schema change — sessions keep
 * whatever string they were saved with. These defaults are the starting
 * list; category management (add / rename / delete) is a later phase.
 *
 * The stored name is the short form ("Prayer"). [displayName] maps it to
 * the longer label the brief uses ("Prayer or personal activities") for
 * showing on screen.
 */
object TimeCategories {

    const val SLEEP = "Sleep"
    const val STUDY = "Study"
    const val WORK = "Work"
    const val EXERCISE = "Exercise"
    const val PRAYER = "Prayer"
    const val ENTERTAINMENT = "Entertainment"
    const val TRAVEL = "Travel"
    const val OTHER = "Other"

    /** The eight default categories, in the order the brief lists them. */
    val DEFAULTS: List<String> = listOf(
        SLEEP, STUDY, WORK, EXERCISE, PRAYER, ENTERTAINMENT, TRAVEL, OTHER
    )

    /** Longer label shown on screen for a stored category name. */
    fun displayName(category: String): String = when (category) {
        PRAYER -> "Prayer or personal activities"
        else -> category
    }

    /**
     * Cleans up a user-entered category: trims whitespace, and falls back
     * to [OTHER] for a blank value so no session is ever stored with an
     * empty category.
     */
    fun normalize(category: String?): String {
        val clean = category?.trim().orEmpty()
        return if (clean.isEmpty()) OTHER else clean
    }

    /** True when the category is one of the built-in defaults. */
    fun isDefault(category: String): Boolean = category in DEFAULTS
}
