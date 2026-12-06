# Data Safety — Google Play Data Safety Form (draft)

Status: **DRAFT — not submitted.** This document records the answers to be entered in the Play Console Data Safety section. It must be re-checked against the final shipped build before submission.

App: Daily Discipline (`com.daily.discipline`), version 1.0.
Developer: [Developer Name] — *placeholder: legal name not yet decided.*

## 1. Does the app collect or share any user data?

**No.** Daily Discipline collects no user data and shares no user data with anyone.

- No account, no sign-in, no registration.
- No analytics, no tracking, no advertising SDKs.
- No data is transmitted from the device to any server, by the app or by any third party included in the app.
- All user content (tasks, history, time sessions, reminders, settings) is stored only in on-device databases (Room) and preferences (DataStore).

In the Play Console form, answer **"No"** to "Does your app collect or share any user data?" — and complete the remaining sections below accordingly. (If Play requires a data-type table even for a "no" answer, every data type is "not collected" and "not shared".)

## 2. Data collected

None. For reference, the types of data the app handles **locally only** (never collected or transmitted) are:

| Data | Stored where | Collected / transmitted? |
|---|---|---|
| Task titles, descriptions, categories, priorities, completion status | On-device Room database | No |
| Completion history and daily records | On-device Room database | No |
| Time sessions (activity, category, times, durations) | On-device Room database | No |
| Reminder settings | On-device Room database / DataStore | No |
| App settings and preferences (theme, reset time) | On-device DataStore | No |
| Name, email, location, contacts, photos, device identifiers | — | Not accessed at all |

## 3. Data shared

None. The app shares no data with any third party, and includes no third-party SDK that receives data.

## 4. Encryption in transit

**Not applicable.** The app transmits nothing: it works fully offline and has no network communication with any server. There is no data in transit to encrypt. (Do not claim TLS or any transport encryption for the app itself — there is no transport.)

Encryption that *does* exist is at rest, and only for backups the user chooses to create: an optional password-protected backup is encrypted with AES-256-GCM (PBKDF2 key derivation, 120,000 iterations; SHA-1 fallback with 200,000 iterations on older devices). The password is never stored in the file or in the app.

## 5. Is an account required?

**No.** The app works fully without an account, sign-in, or registration.

## 6. Can users request deletion of their data?

Yes — and deletion is immediate and local, because all data lives on the device:

- **Inside the app:** users can delete individual tasks and their history from the Today and History screens, and can remove demo data from Settings.
- **All data at once:** clearing the app's data in Android system settings, or uninstalling the app, deletes all of the app's private local data.
- **Backups:** a backup file is an ordinary file the user chose to save; the user deletes it like any other file, from wherever they saved it. Deleting a backup file does not affect the data in the app.
- There is no server-side account or stored copy to request deletion of, and no deletion-request form is needed, because no copy exists outside the user's device. If a user contacts support about deletion, the answer is the steps above.

## 7. Permissions — justification for the Play Console

| Permission | Why the app needs it |
|---|---|
| `POST_NOTIFICATIONS` (Android 13+) | To deliver task reminders and optional daily summaries the user sets. Requested once; the app works fully without it if declined. |

No other sensitive permissions are requested: no location, contacts, camera, microphone, or broad storage access.

## 8. Other Play declarations to keep consistent

- **Ads:** the app contains no ads in version 1.0.
- **In-app purchases:** none in version 1.0.
- **Target audience / content rating:** Everyone; no user-generated content is shared between users.
- **Health / financial / sensitive data:** the app does not collect health, financial, or other sensitive data. Time categories are user-chosen labels (e.g. Study, Work, Exercise) stored locally only.

## 9. Before submitting

Re-verify each answer above against the final release build (especially: confirm no analytics or advertising SDK was added during the release build, and that the only permission declared is the notification permission). If anything changed, update this document first, then the form.
