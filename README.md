# Daily Discipline — Android app

A small, offline Android checklist based on your handwritten habit plan.

Built with Kotlin, Jetpack Compose (Material 3), Room for local storage and
DataStore for settings. Everything stays on the device: no accounts, no
internet, no ads.

## Included checklist
- Be truthful (no lying)
- Overcome laziness
- Stay calm
- Talk less; listen more
- Save money
- Pray 5 times
- Read the Quran
- Recite daily duas
- Control emotions
- Control feelings
- React less; think first
- Stay physically fit
- Do morning exercise
- Avoid vulgar words (online and offline)
- Study for 5 hours

## How it looks and feels
- Top bar shows your completion percentage (for example 47%) with a slim progress bar underneath, plus "7 / 15 completed".
- Tasks are split into two sections: Incomplete, and Completed (collapsible). Tap a task to mark it done and it moves into Completed with its completion time; tap it again there to undo.
- Each task sits on its own soft rounded card. A completed card turns a gentle green and the text gets a line through it.
- Long-press a task to rename it or delete it.
- Add your own tasks with the + button: title is required, description, category and priority are optional. Added tasks count toward the percentage and reset at midnight like the rest.
- Light, dark and system themes: tap the sun/moon icon in the top bar to cycle System → Light → Dark. Your choice is remembered.
- The back button minimizes the app to the background instead of closing it, so it reopens right where you left it.
- Warm paper background, soft dark text, and a calm teal accent.

## Daily reset
- Checkmarks are saved locally on the phone (Room database).
- The app clears the checklist at 12:00 AM local device time.
- If the app is closed at midnight, it clears the checklist the next time it is opened.
- If the app remains open, it checks and clears at midnight.
- Yesterday is never erased: before resetting, the app saves a snapshot of yesterday's tasks (done and not done) into a local history table, so past days are preserved for the History screen in a later phase.
- Updating from the old version keeps your data: the first launch imports your previous checkmarks and custom tasks from the old storage into the new database.

## Build the APK

Requirements: Android SDK Platform 35, JDK 17, Gradle 8.9 (the GitHub Actions workflow installs these for you).

With Android Studio:
1. Install Android Studio on a computer.
2. Open this project folder in Android Studio.
3. Allow Gradle sync and install the Android SDK Platform 35 if prompted.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. When the build finishes, choose **locate**. The APK is normally at:
   `app/build/outputs/apk/debug/app-debug.apk`
6. Transfer `app-debug.apk` to your Android phone and open it to install. If prompted, allow installation from that file manager.

With GitHub Actions (no computer needed): pushing to the `main` branch runs the
`Build Android APK` workflow, which builds the debug APK and uploads it as an
artifact named `daily-discipline-apk`.

This workspace does not include the Android SDK or Gradle, so the APK itself could not be compiled here. The complete Android Studio project is included.

## Project layout
- `app/src/main/java/com/daily/discipline/` — `MainActivity.kt` (launcher, theme wiring, back-button minimize), `MainViewModel.kt`
- `.../data/` — Room entities/DAOs/database (`Task`, `DayRecord`), `TaskRepository` (seeding, legacy migration, midnight rollover), `SettingsStore` (DataStore: theme, seed flag, last active day), `DateUtils`
- `.../ui/` — `TodayScreen`, `TaskRow`, `AddTaskDialog`; `ui/theme/` — Material 3 light/dark color schemes
