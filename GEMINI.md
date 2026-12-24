---
description: Core architecture, compatibility, and verification rules for the growth Android app.
---

# Project Rules — growth

## Identity & Compatibility
- The user-facing app name is **growth**, while the Android `namespace`, `applicationId`, package (`com.pulsecheck.goals`), and Room DB filename (`pulsecheck_goals.db`) are intentionally preserved. Do not rename them without an explicit migration plan.
- Keep the app strictly offline-first with no network permissions or telemetry dependencies.

## Architecture Boundaries
- **`domain/` must stay pure Kotlin + `java.time`**: Never import Android framework APIs (`android.*`, `androidx.*`) into `com.pulsecheck.goals.domain` so all scheduling, scoring, and growth logic remains fast and JVM-testable.
- **Single write path**: Route all goal and completion mutations through `PulseCheckRepository` so widgets (`WidgetUpdater`) and cycle rollovers (`RolloverScheduler`) always stay synchronized.
- **Logical dates over raw calendar dates**: Use `ScheduleEngine.logicalDateAt` / `ScheduleEngine.effectiveToday` instead of raw `LocalDate.now()` when evaluating active cycles, scores, or daily growth, so custom reset times (default `4:00 AM`) behave consistently after midnight.

## Database & Room Schemas
- `exportSchema = true` is enabled (`app/schemas/`). Any change to `TaskEntity` or `TaskCompletionEntity` must bump the Room database version, provide an explicit `Migration`, and commit the updated schema JSON.
- Avoid `fallbackToDestructiveMigration()` so user completion history is never silently wiped.

## Widget & Background Work
- Do not add `SCHEDULE_EXACT_ALARM` or exact-alarm requirements; rely on WorkManager + inexact `AlarmManager` alarms (and in-process timers for short widget UI confirmations).
- In `BroadcastReceiver` implementations, launch async work on `PulseCheckApplication.applicationScope` with `goAsync()` and always invoke `pendingResult.finish()` inside `finally`.
- When all active tasks are paused or deleted, cancel pending one-time rollover work and alarms rather than leaving stale schedules armed.

## UI & State
- Use `rememberSaveable` for user-facing navigation tab and form editor state so configuration changes do not lose edits or reset tabs.
- Respect system 12h/24h time preferences (`DateFormat.is24HourFormat`) when formatting or picking reset times.
- Keep custom gesture controls (such as swipe-to-chart) accessible via Compose `semantics { customActions = ... }`.

## Verification
- After code changes, run `testDebugUnitTest` and `assembleDebug` (with JDK 17–21 and Gradle 8.11.1).
- Any change to `domain/` logic must include or update JVM unit tests in `app/src/test/java/com/pulsecheck/goals/`.
