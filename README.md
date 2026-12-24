# growth — Android Goals & Reminders Widget

**growth** is an offline-first Android home-screen widget and companion app for tracking recurring personal goals and reminders on custom reset schedules, visualizing consistency scores, and growing a tree over time.

Built with **Kotlin**, **Jetpack Glance**, **Jetpack Compose (Material 3)**, **Room**, and **WorkManager**.

> **Note:** The app is branded **growth** while retaining the `com.pulsecheck.goals` Android package/namespace and `pulsecheck_goals.db` Room database name to preserve continuity for existing installs and exported schemas.

## Features

- **Home-Screen Widget with Inline Two-Tap Confirmation**
  - **Tap 1** on an active goal switches the row into an inline `Mark done?` confirmation strip; **Tap 2** on `[✓]` records completion and updates the score badge across all widget instances.
  - **Tap 1** on a completed goal opens an inline `Undo completion?` strip; **Tap 2** on `[↺]` reverts it.
  - Tapping the confirmation label cancels immediately, and unconfirmed prompts auto-revert after **5 seconds**.
  - Supports light and dark themes plus responsive compact and expanded layouts.
- **Three-Tab Companion App**
  - **Goals**: Current-cycle completion ring, high-threshold swipe-right to complete / swipe-left to undo (with haptic feedback and undo snackbar), tap to edit/pause/delete, and a one-tap **Add Widget** button.
  - **Scores**: **Daily**, **Weekly**, and **Monthly** completion scores (`completed ÷ scheduled`), trend bar charts (last 7 days, 8 weeks, 6 months), per-goal breakdown with **current streak** and **best streak**, missed-cycle list, and **retroactive charting** on Daily view (with confirmation before changing past days).
  - **Growth**: Animated Canvas tree illustration that evolves across 7 milestone stages (**Seed → Sprout → Seedling → Sapling → Young Tree → Mature Tree → Ancient Tree**, 0 to 60+ growth days), along with daily growth status, streaks, and a 7-day activity strip.
- **Flexible Refresh Schedules**
  - **Daily** (custom reset time, default `4:00 AM` so late-night habits still count for the right logical day)
  - **Specific days of the week** (e.g., Mon / Wed / Fri)
  - **Weekly** (custom start day and reset time)
  - **Monthly** (custom day of month 1–28 and reset time)
- **Offline & Reliable Background Refresh**
  - Local Room SQLite persistence pre-seeded synchronously with starter goals (zero network dependency).
  - `WorkManager` + inexact `AlarmManager` schedule the next cycle rollover (and cancel automatically when no active tasks remain), backed by a 6-hour periodic safety net and reboot/time/timezone/update receiver.

## Project Structure

```text
app/src/main/java/com/pulsecheck/goals/
├── MainActivity.kt                      # Compose host & 3-tab navigation (Goals / Scores / Growth)
├── PulseCheckApplication.kt             # App container, shared background scope & startup sync
├── data/                                # Room entities, DAOs, database & repository
│   ├── ScheduleType.kt
│   ├── TaskEntity.kt
│   ├── TaskCompletionEntity.kt
│   ├── Converters.kt
│   ├── TaskDao.kt
│   ├── CompletionDao.kt
│   ├── PulseCheckDatabase.kt            # Synchronously seeded with starter goals
│   └── PulseCheckRepository.kt
├── domain/                              # Pure Kotlin scheduling, scoring & growth logic (JVM-testable)
│   ├── Models.kt
│   ├── ScheduleEngine.kt
│   ├── ScoreCalculator.kt
│   └── TreeGrowth.kt
├── widget/                              # Jetpack Glance home-screen widget
│   ├── GoalsWidget.kt
│   ├── GoalsWidgetReceiver.kt
│   ├── WidgetActions.kt                 # Two-tap complete/undo/cancel callbacks
│   ├── WidgetStateKeys.kt
│   ├── ConfirmTimeoutScheduler.kt       # 5s coroutine timer + AlarmManager fallback
│   ├── ConfirmTimeoutReceiver.kt
│   └── WidgetUpdater.kt
├── worker/                              # Background cycle rollover & boot/time listeners
│   ├── RolloverScheduler.kt
│   ├── ScheduleRolloverWorker.kt
│   ├── RolloverAlarmReceiver.kt
│   └── BootAndTimeReceiver.kt
└── ui/                                  # Material 3 companion app screens
    ├── MainViewModel.kt
    ├── theme/Theme.kt
    ├── components/ScoreRing.kt
    ├── components/ScoreBarChart.kt
    ├── components/SwipeToChartContainer.kt
    ├── tasks/TasksScreen.kt
    ├── tasks/TaskEditorSheet.kt
    ├── scores/ScoresScreen.kt
    └── growth/
        ├── GrowthScreen.kt
        └── TreeIllustration.kt
```

## Opening, Building & Testing

### Requirements
- **Android Studio** Ladybug or newer
- **JDK 17–21** (Gradle 8.11.1 does not support JDK 25+)
- **Android SDK 35** (`minSdk 26`, `targetSdk 35`, `compileSdk 35`)

### Option 1: Android Studio (Recommended)
1. Open the project directory in **Android Studio**.
2. Let Gradle sync (Gradle `8.11.1`, AGP `8.7.3`, Kotlin `2.1.20`, KSP `2.1.20-1.0.31`).
3. Ensure **Android SDK 35** and a **JDK 17–21** Gradle JVM are selected in *Settings → Build, Execution, Deployment → Build Tools → Gradle*.
4. Run the `app` configuration on an emulator or Android device.
5. Tap **Add Widget** in the app (or long-press the home screen → Widgets → **growth Goals**).

### Option 2: Command Line
If a Gradle wrapper script is not generated locally yet, generate it once or invoke Gradle `8.11.1` directly with `JAVA_HOME` pointing to JDK 17–21:

```powershell
gradle wrapper --gradle-version 8.11.1
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug
```

## Unit Tests

Pure Kotlin scheduling, scoring, streak, and tree-growth logic is covered by JVM unit tests under `app/src/test/java/com/pulsecheck/goals/`:
- `ScheduleEngineTest.kt`
- `ScoreCalculatorTest.kt`
- `TreeGrowthCalculatorTest.kt`
