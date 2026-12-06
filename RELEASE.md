# Release guide — DailyDiscipline v1.0 (versionCode 2)

How to ship the app to Google Play, step by step. The release build is
`bundleRelease` (an AAB, not an APK) with R8 minification + resource
shrinking, signed with a release keystore that lives **outside** this
repo and is supplied to CI only as GitHub secrets.

> **No keytool exists on this machine**, so the keystore cannot be
> created here. The user (or any machine with a JDK installed) must run
> the `keytool` command in step 1.

## 1. Create the release keystore — ONCE, ever

On a machine with a JDK, in a folder **outside the repo** (for example
`~/keystores/` — never inside the project, never committed):

```sh
keytool -genkeypair -v \
  -keystore daily-discipline-release.keystore \
  -alias daily-discipline \
  -keyalg RSA -keysize 2048 -validity 10000
```

`keytool` will ask for:

- a **keystore password** — this becomes the `KEYSTORE_PASSWORD` secret;
- your name / organisation / city / country (it goes into the
  certificate; for a personal app, your real name and country are fine);
- a **key password** — press Enter at the "key password" prompt to use
  the same password as the keystore, or set a different one (this
  becomes the `KEY_PASSWORD` secret).

Notes:

- `-validity 10000` ≈ 27 years, comfortably past Play's 25-year
  requirement for the signing key.
- The alias (`daily-discipline`) becomes the `KEY_ALIAS` secret.
- **Do this exactly once.** Every future update of the app must be
  signed with this same keystore.

## 2. Add the four GitHub secrets

In the GitHub repo: **Settings → Secrets and variables → Actions →
New repository secret**. Add all four:

| Secret | Value — how to get it |
|---|---|
| `KEYSTORE_BASE64` | Base64 of the keystore file: `base64 -w0 daily-discipline-release.keystore` on Linux, or `base64 -i daily-discipline-release.keystore` on macOS. Copy the whole single-line output. |
| `KEYSTORE_PASSWORD` | The keystore password from step 1. |
| `KEY_ALIAS` | `daily-discipline` (the alias from step 1). |
| `KEY_PASSWORD` | The key password from step 1 (same as the keystore password if you pressed Enter). |

Never paste the keystore, its base64, or any password into a chat,
an issue, or a file in the repo. Secrets are masked in workflow logs.

## 3. Trigger the release workflow

The workflow (`.github/workflows/release.yml`) runs **only manually** —
a push never releases anything.

1. GitHub repo → **Actions** tab → **Build release AAB** (left sidebar).
2. **Run workflow** → branch `main` → **Run workflow**.
3. Wait for the run to finish, then download the artifact from the run
   summary page:
   - **`daily-discipline-aab`** — signed, ready for Play. (This is
     what you get when all four secrets are set.)
   - **`daily-discipline-aab-unsigned`** — built without a keystore
     because `KEYSTORE_BASE64` was not set. It is a smoke-test build
     only: **do not upload it to Play**; set up the secrets and
     re-run instead.

Local equivalent (for a smoke build, not for Play):

```sh
./gradlew bundleRelease
# With signing, from the folder holding the keystore:
KEYSTORE_PATH=$PWD/daily-discipline-release.keystore \
KEYSTORE_PASSWORD=... KEY_ALIAS=daily-discipline KEY_PASSWORD=... \
./gradlew bundleRelease
```

Without the four environment variables the local build also succeeds
unsigned — that is intentional, so machines without the keystore can
still verify that the release build compiles.

## 4. Verify the AAB before uploading

```sh
# 1. Is it actually signed? (a signed AAB verifies; an unsigned one fails)
jarsigner -verify -verbose app-release.aab

# 2. Does it install and run? Build a universal APK from the bundle
#    (bundletool: https://github.com/google/bundletool/releases) and
#    install it on a real device or emulator:
bundletool build-apks --bundle=app-release.aab --output=app.apks \
  --mode=universal
unzip -o app.apks -d app-universal
adb install app-universal/universal.apk
```

Then open the app on the device and check: the launcher icon is the
teal checkmark, the cold-start splash shows, tasks/history/time
screens load, a backup export/import round-trips, and a reminder
fires. R8 minification is exactly the kind of change that can break
things only in release (see "Build risks" below), so this smoke test
matters — do not skip it.

Alternatively, upload the AAB to **Play Console → Internal testing**
and let Play run its pre-launch report.

## 5. Upload to Play

Play Console → the app → **Release → Production** (or Internal
testing first) → **Create new release** → upload `app-release.aab`.

**Bump the version for the next release:** Play rejects an AAB whose
`versionCode` was already used. In `app/build.gradle`, raise
`versionCode` by 1 (3, 4, …) and update `versionName` (e.g. `1.1`)
for every new release.

## ⚠️ Losing the keystore

**If this keystore and its passwords are lost, the app can never be
updated on Google Play under the same package name.** You would have
to publish it as a brand-new app and every user would have to install
it fresh — there is no recovery.

- Keep **two backups** of `daily-discipline-release.keystore` plus the
  passwords, in separate safe places (for example an encrypted USB
  drive and a password manager). Never in this repo, never in a cloud
  folder that is shared or synced publicly.
- One nuance: if the app is enrolled in **Play App Signing**, Google
  holds the actual app-signing key and only the *upload* key (this
  keystore) is yours — losing it is recoverable by requesting an
  upload-key reset from Play support, but it still blocks releases
  until the reset is done. If the app is **not** enrolled in Play App
  Signing, this keystore *is* the app-signing key and losing it is
  final. Either way: back it up.

## Build risks (read before the first release)

- **R8 / minify with Room + WorkManager.** This is the first build
  with `minifyEnabled = true`, and it has never been run yet — the
  release build has **not** been verified. The known danger points
  are covered by `app/proguard-rules.pro` (Room databases /
  `*_Impl` / entities / DAOs, `ReminderWorker` + `CoroutineWorker`,
  DataStore, `org.json`, the `data.*` package), but a missing rule
  would only show up at runtime in the release build: a crash on
  first launch (Room), reminders silently never firing (WorkManager),
  or backup export/import failing. The device smoke test in step 4
  exists to catch exactly this. If the release build fails in CI,
  check the R8 warnings in the Gradle log first.
- **Splash attributes on API 31+ vs minSdk 23.** The
  `windowSplashScreen*` attributes exist only on Android 12 (API 31)
  and later. They are compiled against SDK 35 and are simply ignored
  on older devices, so minSdk 23 is safe — but the splash has also
  never been seen on a real device. Known cosmetic issue: in **light
  mode the white checkmark on the warm-paper splash background is
  very low contrast** and barely visible (in dark mode it reads
  clearly). If that bothers, point
  `windowSplashScreenAnimatedIcon` at `@mipmap/ic_launcher` in
  `app/src/main/res/values/themes.xml` to show the teal tile + check.
- **Adaptive icon masking.** The checkmark is centred inside the
  66dp safe zone, but some launchers crop aggressively. Check the
  icon on a real device (and a round-icon launcher) before calling
  the release done.
- **No monochrome icon layer.** Themed (monochrome) icons on
  Android 13+ fall back to the normal teal icon instead of a tinted
  version. Cosmetic only.
