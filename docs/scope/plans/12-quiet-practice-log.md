# 12. Quiet Practice Log

- **Date:** 2026-11-30
- **Phase:** 12 — Quiet Practice Log
- **Project Mode:** Prototype / MVP
- **Build Approach:** Journey
- **Status:** Verified
- **Stack & Libraries:** Native Android (Kotlin, Gradle Kotlin DSL, `compileSdk = 35`, `minSdk = 26`), Jetpack Compose + Material 3 (flat Monastic Maroon & Saffron tokens, `tonalElevation = 0.dp`), Jetpack Media3 (`ExoPlayer` + `MediaSessionService`), Room SQLite (KSP, `AppDatabase` v3 → v4 via `MIGRATION_3_4`), Kotlin Coroutines + `StateFlow`, `java.time` (`Instant`, `ZoneId`, `DateTimeFormatter`), manual `AppContainer` DI, JUnit 4

## Summary
Add a plain, chronological **Quiet Practice Log** accessible from a 3rd bottom navigation tab (`Log`) that automatically records completed meditation sits—Saved Sessions, Quick Meditate, and single-track Library plays—showing Session Name, Date & Time (`MMM d, yyyy · HH:mm`), and Duration (`MM:SS` / `HH:MM:SS`). Entries are stored in a decoupled Room v4 `practice_log` table so historical records survive subsequent session/track renames or deletions, with confirmed individual delete and Clear log actions and strictly zero streaks, badges, counters, or notifications.

## Rationale & Trade-Offs
- **Chosen direction:** A standalone `practice_log` Room table (no foreign keys to `sessions` or `tracks`) plus a dedicated `HomeTab.LOG` bottom navigation tab keeps the log self-contained, preserves past sit names even if templates or audio files are deleted, and gives calm one-tap access without crowding the maroon top bar.
- **Runner-up considered:** Putting Practice Log behind a top-bar icon button next to Settings (keeps 2 bottom tabs, but crowds the header alongside the language pill and Settings icon and buries the log two taps deep).
- **Trade-off accepted:** No manual entry creation, editing, filtering, CSV export, or aggregate statistics—keeping the log intentionally quiet, honest, and minimal. Burmese localization for Phase 12 strings is deferred to Phase 13 per the v1.0.0 roadmap.

## Requirements & Acceptance Criteria
- **AC-1 (Automatic Completion Recording):** When a timed sit completes its full Main timer (Saved Session, Quick Meditate, or single-track Library play), `MeditationPlaybackService` automatically records exactly **one** entry in `practice_log` with the completion timestamp, session/track name snapshot (or `QUICK_MEDITATE` source marker), and the completed target timer duration (`activeTargetDurationMs`).
- **AC-2 (Zero Partial Sits & Zero Duplicates):** Manually stopping/resetting (`Stop / Reset`), cancelling during `SETTLING`, playback errors (`onPlayerError`), service destruction (`onDestroy`), or an Intro-phase `STATE_ENDED` never record a log entry. A per-run idempotency guard ensures a single completed run can never insert duplicate rows.
- **AC-3 (Decoupled History & Language-Aware Quick Meditate Label):** Deleting or renaming a saved session or library track does not delete or corrupt existing log entries; Saved Session and single-track rows retain their completion-time name snapshot, while `QUICK_MEDITATE` rows render using the current localized `quick_meditate_title` resource.
- **AC-4 (Chronological Quiet Log Tab):** A 3rd bottom navigation tab (`Log`) displays all completed entries newest-first (`completed_at_epoch_ms DESC`) in flat Material 3 cards showing Session Name, compact Date & Time (`Nov 30, 2026 · 07:15`, Western digits `0-9`), and Duration (`TimerValidation.formatDuration`, Western digits `0-9`), with a calm empty state when no sits have been completed yet and strictly zero streaks, badges, summary totals, or notifications.
- **AC-5 (Confirmed Entry & Log Deletion):** Users can delete an individual entry via a per-row delete button (with confirmation dialog) or clear the entire log via a `"Clear log"` action (visible only when entries exist, with confirmation dialog). Both operations persist immediately in Room.
- **AC-6 (Room v4 Migration & Offline Reliability):** Upgrading from `AppDatabase` v3 to v4 via `MIGRATION_3_4` preserves all existing tracks, tags, and sessions cleanly, and screen-off session completions persist reliably even when the app UI is backgrounded.

## Technical Design

### Files & Module Layout
- `app/src/main/java/com/dhammameditate/data/local/PracticeLogEntity.kt` *(new)* — Room entity for `practice_log` table + `PracticeLogSource` constants (`SAVED_SESSION`, `QUICK_MEDITATE`, `SINGLE_TRACK`).
- `app/src/main/java/com/dhammameditate/data/local/PracticeLogDao.kt` *(new)* — Room DAO (`observeAll`, `insert`, `deleteById`, `deleteAll`).
- `app/src/main/java/com/dhammameditate/data/local/AppDatabase.kt` *(modified)* — Bump `version = 4`, register `PracticeLogEntity`, expose `practiceLogDao()`, and add `MIGRATION_3_4`.
- `app/src/main/java/com/dhammameditate/data/repository/PracticeLogFormatting.kt` *(new)* — Pure-Kotlin date/time formatting (`formatCompletedAt` using `Locale.US` Western digits `0-9`) and `resolveDisplayName(entry, quickMeditateLabel)`.
- `app/src/main/java/com/dhammameditate/data/repository/PracticeLogRepository.kt` *(new)* — Repository wrapping `PracticeLogDao` (`observeEntries`, `recordCompletedSession`, `deleteEntry`, `clearAll`).
- `app/src/main/java/com/dhammameditate/di/AppContainer.kt` *(modified)* — Expose lazy `practiceLogRepository`.
- `app/src/main/java/com/dhammameditate/playback/MeditationPlaybackService.kt` *(modified)* — Inject `practiceLogRepository`, add per-run `hasRecordedCurrentRun` guard, and persist completion entries inside `finishSessionAtZero(...)` only when the Main timer completed.
- `app/src/main/java/com/dhammameditate/ui/practicelog/PracticeLogViewModel.kt` *(new)* — Combines `practiceLogRepository.observeEntries()` + `playbackClient.state` into `PracticeLogUiState`, exposing `deleteEntry(id)` and `clearAll()`.
- `app/src/main/java/com/dhammameditate/ui/practicelog/PracticeLogScreen.kt` *(new)* — Flat maroon header (title + `LanguageTogglePill` + Settings icon), optional `ActiveSessionBanner`, `"Clear log"` row when non-empty, chronological `LazyColumn` of flat entry cards, `EmptyPracticeLogCard`, and delete/clear confirmation `AlertDialog`s.
- `app/src/main/java/com/dhammameditate/MainActivity.kt` *(modified)* — Add `HomeTab.LOG` to `HomeTab`, `HomeBottomNavigationBar`, and `AppDestination.Home` routing (plus `PlaybackSettings(HomeTab.LOG)` return tab support).
- `app/src/main/res/values/strings.xml` *(modified)* — Add Phase 12 English strings (`BATCH 9: Quiet Practice Log`).
- `app/src/test/java/com/dhammameditate/data/repository/PracticeLogFormattingTest.kt` *(new)* — JUnit 4 unit tests for date/time formatting (Western digits, timezone determinism, midnight/single-digit day padding) and display-name resolution across all 3 `PracticeLogSource` values.

### Data Model / State Shape

#### Room Table: `practice_log` (`AppDatabase` v4, `MIGRATION_3_4`)
| Column | SQLite Type | Nullability | Notes |
|---|---|---|---|
| `id` | `TEXT` | `NOT NULL` | Primary key (UUID string) |
| `session_name` | `TEXT` | `NOT NULL` | Snapshot of saved session name or track title at completion; empty string `""` for `QUICK_MEDITATE` |
| `source_type` | `TEXT` | `NOT NULL` | `"SAVED_SESSION"`, `"QUICK_MEDITATE"`, or `"SINGLE_TRACK"` |
| `duration_ms` | `INTEGER` | `NOT NULL` | Completed Main timer target duration in milliseconds (`> 0`) |
| `completed_at_epoch_ms` | `INTEGER` | `NOT NULL` | Wall-clock completion time (`System.currentTimeMillis()`) |

- **Index:** `index_practice_log_completed_at_epoch_ms` on `practice_log (completed_at_epoch_ms)` for fast newest-first scans.
- **No foreign keys:** Deliberately unlinked from `sessions` and `tracks` so deleting or editing templates/tracks never cascades into or alters past practice records.

#### UI State: `PracticeLogUiState`
- `entries: List<PracticeLogEntity>` (newest first)
- `playback: PlaybackSnapshot` (drives `ActiveSessionBanner`)

### Interface Surface (UI Screens & Service Hooks)
- **Bottom Navigation (`HomeBottomNavigationBar`):** 3 items — `Sessions` (`Icons.Outlined.SelfImprovement`), `Library` (`Icons.Outlined.LibraryMusic`), `Log` (`Icons.Outlined.History` or `Icons.AutoMirrored.Outlined.EventNote` / `Icons.Outlined.EventNote`, flat Material 3 `NavActivePill` + `MonasticMaroon` active tint).
- **`PracticeLogScreen`:**
  - Top bar: Flat `MonasticMaroon` header matching `SessionsHeader` / `LibraryHeader` (title `Practice Log`, `LanguageTogglePill`, Settings gear button).
  - Active session banner: `ActiveSessionBanner` shown when `uiState.playback.isActive`, tapping returns to active playback.
  - Empty state (`entries.isEmpty()`): Centered flat `CardSurface` card (`BorderStroke(1.dp, OutlineNeutral)`) with title `"No completed sits yet"` and calm helper copy `"When you finish a timed meditation, it will appear here automatically."`
  - Populated state (`entries.isNotEmpty()`):
    - Compact utility row above list with right-aligned `"Clear log"` `TextButton` (`AlertRed` or `MonasticMaroon` muted text) — no total counts, no streaks, no badges.
    - `LazyColumn` of flat `CardSurface` items (`BorderStroke(1.dp, OutlineNeutral)`, `RoundedCornerShape(16.dp)`, `tonalElevation = 0.dp`):
      - Left/main column: Session Name (`titleMedium`, `InkPrimary`, `maxLines = 2`, `Ellipsis`) + Date & Time (`bodySmall`, `InkSecondary`, `"Nov 30, 2026 · 07:15"`).
      - Right cluster: Duration (`titleSmall` / `labelLarge`, `MonasticMaroon`, `TimerValidation.formatDuration(entry.durationMs)`) + quiet per-row delete `IconButton` (`Icons.Outlined.DeleteOutline`, `InkSecondary`).
  - Confirmation dialogs (wrapped in `ProvideLocalizedDialogContext`, flat `1.dp` `OutlineNeutral` border, `tonalElevation = 0.dp`):
    - Single delete: `"Delete log entry?"` / shows entry name + date / `Cancel` & `Delete`.
    - Clear all: `"Clear practice log?"` / `"This removes all recorded sits from this device."` / `Cancel` & `Clear all`.

### Value Sourcing & Key Invariants
- **Date & Time string:** Sourced from `PracticeLogEntity.completedAtEpochMs` captured via `System.currentTimeMillis()` inside `MeditationPlaybackService.finishSessionAtZero(...)`; formatted via `PracticeLogFormatting.formatCompletedAt(epochMs, ZoneId.systemDefault())` with `DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm", Locale.US)` so digits are always Western (`0-9`) regardless of app/device locale.
- **Session Name string:**
  - `SAVED_SESSION`: sourced from `activeSessionName` at completion time, stored in `practice_log.session_name`.
  - `QUICK_MEDITATE`: `source_type = "QUICK_MEDITATE"`, rendered via `stringResource(R.string.quick_meditate_title)` so language switching updates Quick Meditate rows immediately.
  - `SINGLE_TRACK`: sourced from `activeQueueEntries.firstOrNull()?.trackTitle` at completion time, stored in `practice_log.session_name`.
- **Duration string:** Sourced from `activeTargetDurationMs` (the Main timer duration, excluding untimed Intro and settle-in delay), stored in `practice_log.duration_ms` and formatted with `TimerValidation.formatDuration(durationMs)`.
- **Completion-only invariant:**
  - `MeditationPlaybackService` maintains `private var hasRecordedCurrentRun: Boolean = false`, reset to `false` whenever `startQuickTrackSession` or `startTwoZoneSession` begins a new run (and on `stopAndReset`).
  - `finishSessionAtZero(completedTick: TimerTick, recordCompletion: Boolean = true)` inserts into `practiceLogRepository` only when `recordCompletion && !hasRecordedCurrentRun && activeTargetDurationMs > 0L`, setting `hasRecordedCurrentRun = true` synchronously before launching the `Dispatchers.IO` insert inside `serviceScope.launch(NonCancellable)`.
  - `completeSessionEarly()` (called from `onPlaybackStateChanged(STATE_ENDED)`) captures `val previousStatus = timerEngine.currentStatus()` before calling `timerEngine.completeEarly()` and passes `recordCompletion = (previousStatus == PlaybackStatus.PLAYING || previousStatus == PlaybackStatus.FADING)` so an unexpected `STATE_ENDED` during `INTRO_PLAYING` is never logged as a completed sit.
  - `stopAndReset(...)`, `onPlayerError(...)`, `onDestroy()`, and `SETTLING` cancellations never call `finishSessionAtZero`.

### Security, Validation & Edge Cases
- **Validation:** `PracticeLogRepository.recordCompletedSession` guards `durationMs > 0L`; blank `sessionName` for non-Quick-Meditate entries falls back gracefully rather than crashing.
- **Background / Screen-Off Completion:** Because `finishSessionAtZero` runs inside the foreground `MeditationPlaybackService` and uses `serviceScope.launch(NonCancellable)` with `Dispatchers.IO`, logging succeeds reliably with the screen off and app UI closed.
- **Process Death / Navigation State:** `HomeTab.LOG` is automatically preserved by `AppDestinationSaver` via `HomeTab.valueOf(...)`, and `PlaybackSettings(returnTab = HomeTab.LOG)` returns cleanly to the Log tab on back press.
- **Burmese-Safe Typography:** All labels use existing `DhammaTypography` styles (`titleMedium`, `bodySmall`, `labelMedium`) with `maxLines` and `TextOverflow.Ellipsis` so Phase 13 Burmese translations will not clip in 3-tab bottom navigation or log cards.

## Build Plan
- [x] 1. Add Room v4 `PracticeLogEntity` (`PracticeLogSource`), `PracticeLogDao`, `AppDatabase` (`version = 4`, `MIGRATION_3_4`), `PracticeLogRepository`, and `AppContainer` wiring *(satisfies AC-1, AC-3, AC-5, AC-6)*
- [x] 2. Add pure-Kotlin `PracticeLogFormatting` (`formatCompletedAt`, `resolveDisplayName`) and JUnit 4 unit tests in `PracticeLogFormattingTest` *(satisfies AC-3, AC-4)*
- [x] 3. Wire completion-only automatic recording with per-run `hasRecordedCurrentRun` idempotency guard into `MeditationPlaybackService` for Saved Sessions, Quick Meditate, and single-track Library plays *(satisfies AC-1, AC-2, AC-6)*
- [x] 4. Add Phase 12 English strings to `res/values/strings.xml`, build `PracticeLogViewModel` & `PracticeLogScreen` (flat cards, empty state, confirmed single delete & Clear log), and wire 3rd bottom nav tab `HomeTab.LOG` in `MainActivity` *(satisfies AC-3, AC-4, AC-5)*

## Implementation Notes
None yet.

## Verification Checklist
### Build & Static Checks
- [x] `./gradlew testDebugUnitTest assembleDebug` passes with 0 errors and all unit tests (including `PracticeLogFormattingTest`) passing.

### System Integration & Wiring
- [x] `AppDatabase` is at `version = 4` with `MIGRATION_3_4` matching `PracticeLogEntity` schema/index exactly; `AppContainer.practiceLogRepository` is wired to both `MeditationPlaybackService` and `PracticeLogViewModel`; `HomeTab.LOG` is wired in `MainActivity` (`HomeBottomNavigationBar`, `AppDestination.Home`, and `PlaybackSettings` return tab) with zero orphaned files or dead handlers.

### Functional & Acceptance Checks
- [x] **AC-1:** Completing a Saved Session, Quick Meditate, or single-track Library play to `00:00` inserts exactly 1 row into `practice_log` with completion timestamp, correct `source_type` / name snapshot, and `activeTargetDurationMs`.
- [x] **AC-2:** `stopAndReset`, `SETTLING` cancellation, `onPlayerError`, `onDestroy`, and `INTRO_PLAYING` `STATE_ENDED` never insert a row, and `hasRecordedCurrentRun` prevents double-logging on repeated completion signals.
- [x] **AC-3:** `practice_log` has zero foreign keys to `sessions` or `tracks`; Saved Session / single-track entries keep their completion-time name after template/track edits or deletion, while `QUICK_MEDITATE` entries resolve dynamically from `R.string.quick_meditate_title`.
- [x] **AC-4:** `Log` tab displays entries newest-first with Western-digit `"MMM d, yyyy · HH:mm"` dates, Session Name, and `MM:SS` / `HH:MM:SS` duration, shows a calm empty card when empty, uses flat `0.dp` elevation Material 3 styling, and contains zero streaks, badges, totals, or notifications.
- [x] **AC-5:** Per-row delete and `"Clear log"` actions require confirmation dialogs and immediately update the persisted list in Room.
- [x] **AC-6:** `MIGRATION_3_4` upgrades existing v3 databases cleanly without data loss, and completion recording runs safely on `Dispatchers.IO` with `NonCancellable` inside `MeditationPlaybackService`.
