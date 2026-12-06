# ProGuard / R8 rules for the release build (minifyEnabled + shrinkResources).
# Only what the release build needs: the app code itself is allowed to be
# shrunk and obfuscated. These rules exist because Room, DataStore,
# WorkManager and the backup engine all rely on classes, fields or
# constructors being found by name or by annotation at RUNTIME — R8
# cannot see those reflective uses from static code, so without a keep
# rule it can strip or rename them and the app breaks only in release.

# Keep annotations and generic signatures: Room and DataStore read
# annotations at runtime, and generic type info survives only via
# Signature attributes.
-keepattributes *Annotation*, Signature

# --- Room ---------------------------------------------------------------
# The three databases (AppDatabase, TimeDatabase, ReminderDatabase) and
# their generated implementations. Room instantiates the *_Impl classes
# reflectively; stripping them breaks database creation on first launch.
-keep class * extends androidx.room.RoomDatabase
-keep class com.daily.discipline.data.*_Impl { *; }
# Entities: Room reads their fields via the generated code. Keeping the
# @Entity classes and their members stops R8 renaming a column field
# out from under a DAO query.
-keep @androidx.room.Entity class * { *; }
-keepclassmembers @androidx.room.Entity class * { *; }
# DAOs are interfaces Room implements at runtime; keep them and their
# methods so the generated implementation still matches.
-keep @androidx.room.Dao interface * { *; }

# --- DataStore ----------------------------------------------------------
# SettingsStore uses Preferences DataStore; keep the DataStore classes
# (serializers / delegates are resolved by name at runtime).
-keep class androidx.datastore.** { *; }
-dontwarn androidx.datastore.**

# --- WorkManager --------------------------------------------------------
# ReminderWorker (com.daily.discipline.data.ReminderWorker, a
# CoroutineWorker) is instantiated reflectively by WorkManager's default
# WorkerFactory, which needs its public (Context, WorkerParameters)
# constructor by name. Keep it explicitly, plus the base classes, so a
# future worker is covered the same way.
-keep class com.daily.discipline.data.ReminderWorker { *; }
-keep class * extends androidx.work.Worker { *; }
-keep class * extends androidx.work.CoroutineWorker { *; }
# WorkManager's own initialiser / factory lookup.
-keep class androidx.work.WorkerFactory { *; }

# --- Backup engine (org.json) -------------------------------------------
# BackupData / BackupManager serialise with org.json.JSONObject and
# JSONArray. org.json ships in the Android framework itself, not in the
# app dex, so R8 does not normally touch it — this rule is documentation
# and a guard: if R8 ever processes those classes, their names must stay.
-keep class org.json.** { *; }

# --- App data classes used by backup JSON --------------------------------
# BackupData.kt writes every task / day-record / time-session / setting
# to JSON by hand (explicit JSONObject.put/get calls, not reflection),
# so strictly this keep is not required for the JSON itself. It is kept
# anyway, deliberately, for two reasons: (1) the data package is where
# ALL Room entities, DAOs and databases live, so one package rule covers
# them as a safety net behind the specific Room rules above; (2) it is
# a small, app-owned package with no third-party code, so the cost in
# APK size and obfuscation is negligible. The rest of the app
# (ui/, MainActivity, theme) is NOT kept here and is still shrunk.
-keep class com.daily.discipline.data.** { *; }
