# LEAN TRACK – Personal Slim Lean Fitness

Native Android app (Kotlin, Jetpack Compose, Material 3, Room, DataStore, Navigation Compose).
Offline-first, no account, no backend. All data stays on the device.

## Build status (read this first)

**This project has NOT been compiled or run, and no APK has been built.** It was written in an
environment without the Android SDK, Gradle or access to Google/Maven repositories. Expect to fix a few
compile errors on the first build. Nothing here has been tested on a device or emulator.

## Build and run

Requirements: Android Studio (Koala 2024.1 or newer), JDK 17, Android SDK 34, internet for Gradle.

1. Open the `LeanTrack` folder in Android Studio. Let it sync (it will create the Gradle wrapper
   files; if not, run `gradle wrapper --gradle-version 8.9` once).
2. Run on an emulator or a USB-debugging phone (Android 8.0+ / API 26+) with the Run button.
3. Release APK: `./gradlew assembleRelease` →
   `app/build/outputs/apk/release/app-release.apk`.
   The release build is signed with the debug key so it installs for personal use. Create your own
   keystore (Build > Generate Signed Bundle / APK) before sharing it.

## Architecture

- `data/` Room entities and DAO (`Db.kt`), DataStore settings (`Settings.kt`), seed foods.
- `domain/` workout plan, weekly schedule and 5K logic (`Plan.kt`); analytics, habits, insights, CSV (`Analytics.kt`).
- `notify/` AlarmManager reminders, receivers for fire and for boot / time / timezone changes.
- `ui/` Compose screens: Home, Workout (Today/Week/Cardio/5K), Nutrition, Progress (Overview/Weight/Body/Habits), Profile.
- One `AppVM` exposes settings and a combined `Snapshot` of all tables; screens derive everything from it.

Tables: weights, measurements, foods, food_logs, exercise_status, sessions, cardio, water, sleep, overrides.

## Behaviour notes

- Schedule: Mon A, Tue cardio, Wed recovery, Thu B, Fri cardio, Sat alternates A/B by ISO week parity, Sun rest. Any day can be rescheduled in Workout > Week.
- 5K mode: in the last 3 days before the event, strength sessions become recovery. Days 4–14 show reduced-volume notes. Running plan is run/walk or easy runs only; no HIIT.
- Habits: calories, protein, water, exercise and weight are derived from your logs; sleep is a manual toggle. Weight is only required on Mon/Wed/Fri. A day counts toward the streak at 80%+.
- Local date rolls over automatically (checked on every app resume); history is never deleted.
- Reminders use inexact alarms (no exact-alarm permission) and are re-armed after reboot, app update, clock and timezone changes. Workout reminders are skipped on rest/recovery days; weigh-in and lunch reminders are skipped when already logged. Android 13+ permission is requested at first launch and from Profile.
- Calorie minimum in the targets form is 1,200 kcal.

## Known limitations

- **No APK built** (see top).
- **No exercise illustrations**: written technique cues only.
- **No full backup/restore**: only a multi-section CSV export (Profile and Progress > Overview).
- **Localization is partial**: nav labels and notification text are in `strings.xml`; other UI text is still hard-coded and should be moved to resources before adding `values-in/strings.xml`.
- Dates are typed as YYYY-MM-DD / HH:mm (no pickers except reminder times).
- Built-in food values are approximate and flagged as estimates; verify against your own products.
- Charts are drawn with Compose Canvas (no third-party chart library).
- No unit or UI tests are included.
