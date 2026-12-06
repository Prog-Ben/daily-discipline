# Daily Discipline — Android app

A small, offline Android checklist based on your handwritten habit plan.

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

## Daily reset
- Checkmarks are saved locally on the phone.
- The app clears the checklist at 12:00 AM local device time.
- If the app is closed at midnight, it clears the checklist the next time it is opened.
- If the app remains open, it checks and clears at midnight.

## Build the APK with Android Studio
1. Install Android Studio on a computer.
2. Extract this ZIP.
3. In Android Studio, choose **Open** and select the `DailyDiscipline` folder.
4. Allow Gradle sync and install the Android SDK Platform 35 if prompted.
5. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. When the build finishes, choose **locate**. The APK is normally at:
   `app/build/outputs/apk/debug/app-debug.apk`
7. Transfer `app-debug.apk` to your Android phone and open it to install. If prompted, allow installation from that file manager.

This workspace does not include the Android SDK or Gradle, so the APK itself could not be compiled here. The complete Android Studio project is included.
