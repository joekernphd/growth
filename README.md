# PulseCheck — Android Goals & Reminders Widget

PulseCheck is a native Android home-screen widget and companion app for tracking personal goals and reminders that automatically refresh on a custom schedule.

Built with **Kotlin**, **Jetpack Glance**, **Jetpack Compose (Material 3)**, **Room**, and **WorkManager**.

## Features

- **Home-Screen Widget with Two-Tap Inline Confirmation**
  - **Tap 1** on any active goal transforms the row into an inline `Mark done? [✕] [✓]` confirmation strip.
  - **Tap 2** on `[✓]` logs the completion for the current cycle and updates the score badge immediately.
  - Auto-cancels after ~8 seconds if not confirmed, preventing accidental check-offs.
  - Completed rows are muted with a checkmark; tapping them opens the app rather than accidentally unchecking.
  - Supports light and dark themes and compact vs. expanded vertical sizing.
- **Flexible Refresh Schedules**
  - **Daily** (with custom reset time, default `4:00 AM` so late-night habits still count for the right day)
  - **Specific days of the week** (e.g., Mon / Wed / Fri)
  - **Weekly** (custom start day and reset time)
  - **Monthly** (custom day of month 1–28 and reset time)
- **Daily / Weekly / Monthly Scores & Streaks**
  - Completion percentage (`completed ÷ scheduled`) across **Daily**, **Weekly**, and **Monthly** views.
  - Trend bar charts (last 7 days, last 8 weeks, last 6 months).
  - Per-goal breakdown with **current streak**, **best streak**, and missed counts.
  - Explicit **Missed** list for reviewing skipped cycles.
- **Reliable Background Refresh**
  - Room persists all goals and period completions locally (zero network dependency).
  - `WorkManager` + `AlarmManager` schedule the next rollover refresh at each goal's reset boundary, plus a 6-hour periodic safety net and reboot/time-change receiver.

## Project Structure

```text
app/src/main/java/com/pulsecheck/goals/
├── MainActivity.kt                  # Compose host & 2-tab navigation (Goals / Scores)
├── PulseCheckApplication.kt         # App container & startup rollover sync
├── data/                            # Room entities, DAOs, database & repository
│   ├── ScheduleType.kt
│   ├── TaskEntity.kt
│   ├── TaskCompletionEntity.kt
│   ├── Converters.kt
│   ├── TaskDao.kt
│   ├── CompletionDao.kt
│   ├── PulseCheckDatabase.kt        # Pre-seeded with sample starter goals
│   └── PulseCheckRepository.kt
├── domain/                          # Pure Kotlin scheduling & scoring logic (JVM-testable)
│   ├── Models.kt
│   ├── ScheduleEngine.kt
│   └── ScoreCalculator.kt
├── widget/                          # Jetpack Glance home-screen widget
│   ├── GoalsWidget.kt
│   ├── GoalsWidgetReceiver.kt
│   ├── WidgetActions.kt             # Two-tap confirm/cancel/refresh callbacks
│   ├── WidgetStateKeys.kt
│   ├── ConfirmTimeoutScheduler.kt   # ~8s auto-cancel alarm
│   ├── ConfirmTimeoutReceiver.kt
│   └── WidgetUpdater.kt
├── worker/                          # Background cycle rollover & boot/time listeners
│   ├── RolloverScheduler.kt
│   ├── ScheduleRolloverWorker.kt
│   ├── RolloverAlarmReceiver.kt
│   └── BootAndTimeReceiver.kt
└── ui/                              # Material 3 companion app screens
    ├── MainViewModel.kt
    ├── theme/Theme.kt
    ├── components/ScoreRing.kt
    ├── components/ScoreBarChart.kt
    ├── tasks/TasksScreen.kt
    ├── tasks/TaskEditorSheet.kt
    └── scores/ScoresScreen.kt
```

## Opening & Building

This machine did not have a JDK, Android Studio, or the Android SDK installed during scaffolding, so the project has not been compiled yet.

### Option 1: Android Studio (Recommended)
1. Open `c:\git\widget` in **Android Studio** (Ladybug or newer).
2. Let Gradle sync (it downloads Gradle 8.11.1, AGP 8.7.3, Kotlin 2.1.20, and dependencies).
3. Ensure an **Android SDK 35** platform and **JDK 17** are selected in *Settings → Build, Execution, Deployment → Build Tools → Gradle*.
4. Run the `app` configuration on an emulator or Android device (`minSdk 26`, `targetSdk 35`).
5. Tap **Add Widget** in the app (or long-press the home screen → Widgets → **PulseCheck Goals**).

### Option 2: Command Line (once JDK 17 + Android SDK + Gradle are installed)
```powershell
gradle wrapper --gradle-version 8.11.1
.\gradlew.bat testDebugUnitTest assembleDebug
```

## Running Unit Tests

Core schedule rollover, streak calculation, and score aggregation live in pure Kotlin and are covered by JVM unit tests:
- `app/src/test/java/com/pulsecheck/goals/ScheduleEngineTest.kt`
- `app/src/test/java/com/pulsecheck/goals/ScoreCalculatorTest.kt`
