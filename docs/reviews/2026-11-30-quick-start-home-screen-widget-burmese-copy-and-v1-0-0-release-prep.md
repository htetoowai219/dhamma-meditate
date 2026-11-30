# Code Review: Quick Start Home Screen Widget, Burmese Copy & v1.0.0 Release Prep (`2026-11-30`)

- **Project Mode:** Prototype / MVP
- **Scope:** 22 files (uncommitted working-tree changes on `main`)
- **Reviewer:** Fresh read-only `research` subagent (`Phase 13 Code Reviewer`)
- **Verdict:** Changes requested

## Summary
Phase 13 is cleanly architected with zero new dependencies, solid multi-widget `PendingIntent` isolation, complete 275-key Burmese localization with verified format-specifier parity and Western digits, and thorough widget refresh wiring across `SessionRepository` and `AppLanguageStore`. However, there are two real lifecycle/state bugs in the widget-to-player launch path (re-triggering auto-start after process recreation / Recents relaunch, and leaking `SessionPlayerScreen` dialog state when switching sessions across two widgets) plus normative spec inaccuracies in `docs/spec/dhammameditate-shared-spec.md` that should be fixed before merge.

## Major

### 🟠 Widget launch intent re-fires auto-start after process recreation / Recents relaunch — `app/src/main/java/com/dhammameditate/MainActivity.kt:230, 671-684`
- **Problem:** `onCreate` unconditionally calls `handleLaunchIntent(intent)` without checking `savedInstanceState == null` or `Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`. While `handleLaunchIntent` strips the extra/action on the in-process `Intent`, Android's `ActivityTaskManagerService` retains the original launch `Intent` across process death and Recents relaunches. When `MainActivity` is recreated, `handleLaunchIntent` runs again with `ACTION_QUICK_START_WIDGET` and mints a fresh `requestId = System.nanoTime()`.
- **Impact:** Because the new `requestId` does not match the saved `lastHandledAutoStartRequestId` in `SessionPlayerScreen`, a user who launched via a widget, later stopped or navigated to Library/Log, and returned from Recents after process death will be forcibly navigated back to `SessionPlayer` and have playback auto-started (or `DistractionCheckDialog` shown) unexpectedly.
- **Suggested Fix:** Guard the `onCreate` call so launch intents are only processed on a genuine fresh launch:
  ```kotlin
  val launchedFromHistory = (intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
  if (savedInstanceState == null && !launchedFromHistory) {
      handleLaunchIntent(intent)
  }
  ```
  (`onNewIntent` continues to call `handleLaunchIntent(intent)` for subsequent widget taps while the activity is alive.)

### 🟠 Unkeyed `SessionPlayerScreen` leaks dialog state when switching sessions via widget — `app/src/main/java/com/dhammameditate/MainActivity.kt:483-512`, `app/src/main/java/com/dhammameditate/ui/sessionplayer/SessionPlayerScreen.kt:96-123`
- **Problem:** When the user is already on `AppDestination.SessionPlayer(sessionId = "A")` and taps a second widget for session `"B"`, the `when (val current = destination)` branch remains on `is AppDestination.SessionPlayer`. Without `key(current.sessionId)`, Compose reuses the same `SessionPlayerScreen` composition slot and `rememberSessionStartLauncher` state (`showDistractionDialog`, `distractionEvaluation`).
- **Impact:** If `DistractionCheckDialog` was open on Session A (e.g., user pressed Home, enabled Airplane Mode, and tapped Widget B), `showDistractionDialog` stays `true`. The `LaunchedEffect` consumes `autoStartRequestId` and calls `requestStartSession()`, which no-ops while `showDistractionDialog == true`, leaving the stale dialog open instead of re-evaluating or auto-starting Session B.
- **Suggested Fix:** Wrap the `AppDestination.SessionPlayer` branch in `key(current.sessionId) { ... }` in `MainActivity.kt` so switching sessions via widget cleanly resets `SessionPlayerScreen` and its start-launcher state.

### 🟠 Normative `v1.5` spec contradicts actual Android v1.0.0 code — `docs/spec/dhammameditate-shared-spec.md:584-585, 621`
- **Problem:**
  - Lines 584–585 state `playback_settle_in_delay_seconds` allowed values are `{0, 5, 10, 15, 30}` and `playback_fade_out_seconds` allowed values are `{5, 10, 15, 30}`. Actual code in `PlaybackSettingsStore.kt:22-23` defines `SETTLE_IN_PRESETS_SECONDS = listOf(0, 10, 15, 30, 60)` and `FADE_OUT_PRESETS_SECONDS = listOf(0, 5, 10, 15, 30)` (fade-out includes `0` = Off).
  - Line 621 omits the `source_type TEXT NOT NULL` column (`SAVED_SESSION`, `QUICK_MEDITATE`, `SINGLE_TRACK`) from `practice_log` (`PracticeLogEntity.kt:8-30`).
- **Impact:** A future iOS port built from this normative spec would ship mismatched settings presets and an incomplete `practice_log` schema.
- **Suggested Fix:** Update lines 584–585 to `{0, 10, 15, 30, 60}` and `{0, 5, 10, 15, 30}`, and add `source_type TEXT NOT NULL` to the `practice_log` schema summary at line 621.

## Minor & Nits
- 🟡 `app/src/main/java/com/dhammameditate/widget/QuickStartWidgetProvider.kt:22-30` — Wrap each `QuickStartWidgetUpdater.updateWidget(appContext, appWidgetId)` call inside `runCatching` so one failing widget ID does not abort updates for the remaining `appWidgetIds` or crash on the IO thread (keeping `pendingResult.finish()` in `finally`).
- 🟡 `app/src/main/java/com/dhammameditate/widget/QuickStartWidgetConfigActivity.kt:126-139` — Wrap `QuickStartWidgetUpdater.updateWidget` in `runCatching` (or reset `isSaving = false` on failure) so a transient failure cannot trap the configuration screen on a spinner with Close disabled.
- ⚪ `app/src/main/java/com/dhammameditate/widget/QuickStartWidgetModel.kt:50` — `formatCompactDurationMs` drops sub-minute seconds when `hours > 0 && minutes == 0` (e.g., `3_630_000L` → `"1h"`). Acceptable for a compact `2×1` card.

## Strengths
- **Clean multi-widget & API 26–35 design:** Distinct per-widget deep-link URIs (`dhammameditate://widget/<appWidgetId>`) + `FLAG_UPDATE_CURRENT | FLAG_IMMUTABLE`, `goAsync()` with `finally { pendingResult.finish() }`, and pure-Kotlin `QuickStartWidgetModel` with unit tests covering Burmese locale Western-digit preservation.
- **Complete, consistent Burmese localization:** All 275 keys match 1:1 between `values/strings.xml` and `values-my/strings.xml` with zero format-specifier mismatches, zero Burmese numerals, and consistent adherence to the existing app glossary.
