# Privacy Policy — Daily Discipline

**App:** Daily Discipline (package `com.daily.discipline`), version 1.0
**Developer:** [Developer Name] — *placeholder: the developer's legal name has not been decided yet and must be filled in before publication.*
**Contact:** [support email] — *placeholder: add a real support email address before publication.*
**Effective date:** [Effective Date] — *placeholder: fill in the publication date.*

## In short

Daily Discipline is a local-first, offline app. **We do not collect, transmit, store on any server, sell, or share your personal information, because the app has no server, no account system, no analytics, and no advertising in version 1.0.** Everything you enter stays on your own device unless you choose to export a backup file yourself.

## What the app collects

Nothing leaves your device. The app does not collect, upload, or transmit any personal information to us or to any third party. There is no account, no sign-in, and no registration. We do not know who you are, and we do not track how you use the app.

## What is stored on your device, and why

All of your data is stored locally on your device, in on-device databases (Room) and app preferences (DataStore). It is stored only so the app can work:

- **Tasks and habits** — titles, descriptions, categories, priorities, due dates, recurrence, and completion status, so you can manage your daily tasks.
- **Completion history** — which tasks were completed on which days, so the app can show your history, streaks, and statistics.
- **Time sessions** — activities, categories, start/end times, and durations you track with the stopwatch or enter manually, so the app can show how you spent your time.
- **Reminders** — reminder times you set for tasks, so the app can notify you. Reminders are stored locally only.
- **Settings and preferences** — theme (light/dark/system), daily reset time, and onboarding/demo choices, so the app remembers how you set it up.

No part of this data is sent anywhere. The app works fully offline and does not require an internet connection.

## Backups — your choice, your file

Backup is optional and entirely under your control:

- You export a backup from inside the app (Settings → Data Management). Android's Storage Access Framework lets **you choose where the file is saved** — for example, your own cloud storage, a USB drive, or another folder on your device. The app does not pick a location or upload anything.
- A backup is a versioned JSON file (format version 1) containing your tasks, history, time sessions, categories, and preferences. The `reminders` section of the backup format is empty in version 1.0, so reminder settings are not carried in a backup file.
- You may optionally protect a backup with a password. Password-protected backups are encrypted with AES-256-GCM, with the key derived from your password using PBKDF2 (120,000 iterations; on older devices, PBKDF2 with SHA-1 and 200,000 iterations). **Your password is never stored in the backup file or anywhere in the app.** If you lose the password, an encrypted backup cannot be opened by anyone — including us. There is no recovery.
- Importing a backup first validates the file and shows you a summary of what it contains. You then choose whether the import **replaces** your current data or **merges** with it. The app never silently overwrites your data.
- A backup file is only as private as wherever you save it. If you save it to a shared or cloud location, whoever can access that location can read the file (unless it is password-protected).

## Permissions

The app requests only one permission:

- **Notifications (`POST_NOTIFICATIONS`, Android 13 and above)** — used only to deliver reminders you set, such as task reminders and optional daily summaries. The app asks for this permission once. If you decline, the app still works normally; you simply will not receive reminders. You can change this at any time in your device's system settings.

The app does **not** request location, contacts, camera, microphone, or broad storage access, and it does not access any of those.

## No tracking, no advertising

Version 1.0 contains:

- No analytics or usage tracking.
- No advertising.
- No third-party trackers or software development kits that collect data.
- No in-app purchases. (Premium features, advertising, and Discipline Credits described in early planning documents are **not** part of version 1.0 and are not promised here.)

## Children

Daily Discipline is a general-audience productivity app. It is not directed at children, and because it collects no personal information from anyone, it collects no information from children either. Parents or guardians with questions can contact us at [support email].

## Uninstalling the app

Uninstalling the app deletes its private local data from your device, including all tasks, history, time sessions, and settings. Export a backup first if you want to keep your data or move it to another device.

## Changes to this policy

If this policy changes, the updated version will be published here and linked from the app (Settings → Privacy policy). The effective date above will be updated at that time.

## Contact

Questions about this policy: [support email] — *placeholder: add a real support email address before publication.*
