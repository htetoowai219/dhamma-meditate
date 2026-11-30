# 13. Quick Start Home Screen Widget, Burmese Copy & v1.0.0 Release Prep

- **Date:** 2026-11-30
- **Phase:** 13 — Quick Start Home Screen Widget, Burmese Copy & v1.0.0 Release Prep
- **Project Mode:** Prototype / MVP
- **Build Approach:** Journey
- **Status:** Verified
- **Stack & Libraries:** Native Android (Kotlin, `compileSdk = 35`, `minSdk = 26`), Android `AppWidgetProvider` + XML `RemoteViews` + Compose `ComponentActivity` configuration screen (zero new dependencies), Material 3 (flat Monastic Maroon & Saffron), Room SQLite v4, `SharedPreferences` (`dhamma_meditate_prefs`), Kotlin Coroutines, JUnit 4

## Summary
Adds a compact `2×1` (horizontally resizable) **Quick Start Home Screen Widget** where users choose a saved meditation session when placing or reconfiguring the widget, see its title and target duration on a flat Monastic Maroon card, and tap to open the Session Player and auto-start playback (respecting the Distraction Check). Also completes **Burmese localization** for all v1 strings (Phases 10–13) by auto-drafting translations from the existing app Burmese glossary and reporting every auto-translated line for user review/fixes, updates `docs/spec/dhammameditate-shared-spec.md` to `v1.5` (Android `v1.0.0` parity), and bumps Android to `v1.0.0` (`versionCode = 6`).

## Rationale & Trade-Offs
- **Chosen direction:** Native Android `AppWidgetProvider` + XML `RemoteViews` + Compose `QuickStartWidgetConfigActivity`. Zero new dependencies, reliable across API 26–35, instant flat maroon styling via XML drawables, and clean integration with the existing `AppContainer`, `SessionRepository`, and `AppLanguageStore`.
- **Runner-up considered:** Jetpack Glance (`androidx.glance:glance-appwidget`) — skipped to avoid adding an extra dependency layer and RemoteViews translation overhead for a single compact `2×1` card.
- **Trade-off accepted:** Tapping the widget opens `MainActivity` → `SessionPlayerScreen` rather than starting headless background playback, so Android 12+ foreground-service launch restrictions are respected and the existing Distraction Check (Airplane Mode / silent check) and notification permission flow stay intact.

## Requirements & Acceptance Criteria
- **AC-1 (Widget Placement & Configuration):** Users can add one or more Quick Start widgets to the Android home screen, select any saved playable session in `QuickStartWidgetConfigActivity` (with a clear empty state when no saved sessions exist), and see the chosen session's name (up to 2 lines), target duration (Western digits `0-9`), and Play icon on a flat `2×1` (horizontally resizable) Monastic Maroon card. Widgets support Android 12+ reconfiguration (`reconfigurable`).
- **AC-2 (Tap-to-Launch & Auto-Start with Distraction Check):** Tapping a configured widget opens `MainActivity` directly to `SessionPlayer` for that session and automatically triggers the start flow (`rememberSessionStartLauncher`): if silent or in Airplane Mode, playback (including Settle-in Delay if configured) starts immediately; otherwise `DistractionCheckDialog` is shown first. If that exact session is already active, tapping the widget opens its `SessionPlayer` without restarting. Multiple widgets each launch their own assigned session independently.
- **AC-3 (Renamed, Deleted & Language-Switched Resilience):** Renaming a session, changing its target duration, deleting a session (or its last Main track), or switching the in-app language (`English` / `မြန်မာ`) refreshes all placed widgets automatically. A widget whose linked session was deleted or became unplayable displays a localized `"Session removed"` / `"Tap to choose"` state, and tapping it opens `QuickStartWidgetConfigActivity` to pick a replacement. Deleting a widget cleans up its `SharedPreferences` mapping.
- **AC-4 (Complete v1 Burmese Localization with User Review):** Every string key in `app/src/main/res/values/strings.xml` (including Phases 10, 11, 12, and 13) has a corresponding Burmese entry in `app/src/main/res/values-my/strings.xml`, auto-drafted consistently with the existing Burmese glossary and preserving Western digits (`0-9`) for timers/durations/storage sizes. Every auto-translated line is presented to the user during `/develop` for review and wording adjustments.
- **AC-5 (Shared Spec & v1.0.0 Release Bump):** `docs/spec/dhammameditate-shared-spec.md` is updated to `v1.5` (Android `v1.0.0` parity) documenting Phases 10–13 (Playback Settings, Session Duplication, Multi-Tag Track Grouping, Storage Usage Indicator, Quiet Practice Log, Quick Start Home Screen Widget, and v1.0.0 Burmese glossary), and `app/build.gradle.kts` is bumped to `versionCode = 6`, `versionName = "1.0.0"`.

## Technical Design

### Files & Module Layout
- `app/src/main/java/com/dhammameditate/data/preferences/QuickStartWidgetStore.kt` *(new)* — `SharedPreferences` (`dhamma_meditate_prefs`) store mapping `appWidgetId: Int` → `sessionId: String` (`widget_session_<id>`), with `getSessionId`, `setSessionId`, and `removeWidget`.
- `app/src/main/java/com/dhammameditate/widget/QuickStartWidgetModel.kt` *(new)* — pure-Kotlin widget state resolver (`QuickStartWidgetState`: `Configured`, `SessionRemoved`, `Unconfigured`) and compact Western-digit duration formatter (`formatCompactDurationMs`).
- `app/src/main/java/com/dhammameditate/widget/QuickStartWidgetUpdater.kt` *(new)* — builds localized `RemoteViews` (via `AppLanguageStore` + `withAppLanguage`), wires unique per-widget `PendingIntent`s (`dhammameditate://widget/<appWidgetId>`), and pushes updates for a single widget or all placed widgets.
- `app/src/main/java/com/dhammameditate/widget/QuickStartWidgetProvider.kt` *(new)* — `AppWidgetProvider` handling `onUpdate` (using `goAsync()` + coroutine on `Dispatchers.IO`) and `onDeleted` (removing stored mappings).
- `app/src/main/java/com/dhammameditate/widget/QuickStartWidgetConfigActivity.kt` *(new)* — flat Material 3 Compose `ComponentActivity` listing saved playable sessions (with name, queue summary, and target duration), empty state with "Open app" CTA, `RESULT_CANCELED` default, and `RESULT_OK` + immediate widget update on selection.
- `app/src/main/res/xml/quick_start_widget_info.xml` *(new)* — `<appwidget-provider>` metadata (`2×1` target cells, `minWidth="110dp"`, `minHeight="40dp"`, `resizeMode="horizontal"`, `updatePeriodMillis="0"`, `configure` activity, `widgetFeatures="reconfigurable"`).
- `app/src/main/res/layout/widget_quick_start.xml` *(new)* — flat Monastic Maroon `RemoteViews` layout (title `TextView` max 2 lines, subtitle `TextView` 1 line, right Play/Action `ImageView`).
- `app/src/main/res/drawable/bg_widget_quick_start.xml` & `ic_widget_play.xml` *(new)* — flat `#5A1E22` rounded `16dp` background with `1dp` `#73353A` stroke and Saffron (`#D4882A`) play vector icon.
- `app/src/test/java/com/dhammameditate/widget/QuickStartWidgetModelTest.kt` *(new)* — JUnit 4 unit tests covering `Configured` / `SessionRemoved` / `Unconfigured` resolution and compact Western-digit duration formatting.
- `app/src/main/AndroidManifest.xml` *(modified)* — register `QuickStartWidgetProvider` (`APPWIDGET_UPDATE`) and `QuickStartWidgetConfigActivity` (`APPWIDGET_CONFIGURE`).
- `app/src/main/java/com/dhammameditate/di/AppContainer.kt` *(modified)* — add `quickStartWidgetStore` and inject `onWidgetsNeedRefresh = { QuickStartWidgetUpdater.refreshAllAsync(appContext) }` into `SessionRepository` and `AppLanguageStore`.
- `app/src/main/java/com/dhammameditate/data/repository/SessionRepository.kt` *(modified)* — accept optional `onWidgetsNeedRefresh: () -> Unit = {}` and invoke it after `saveSession`, `duplicateSession`, `deleteSession`, and `removeTrackFromSessionsAndClamp` when sessions change.
- `app/src/main/java/com/dhammameditate/data/preferences/AppLanguageStore.kt` *(modified)* — accept optional `onWidgetsNeedRefresh: () -> Unit = {}` and invoke it when `setLanguage` updates the stored language.
- `app/src/main/java/com/dhammameditate/MainActivity.kt` *(modified)* — handle `ACTION_QUICK_START_WIDGET` in `onCreate` and `onNewIntent`, navigating to `AppDestination.SessionPlayer(sessionId)` with a one-shot `autoStartRequestId`.
- `app/src/main/java/com/dhammameditate/ui/sessionplayer/SessionPlayerScreen.kt` *(modified)* — accept optional `autoStartRequestId: Long? = null`, track `lastHandledAutoStartRequestId` via `rememberSaveable`, and invoke `requestStartSession()` once when loaded, playable, and not already active.
- `app/src/main/res/values/strings.xml` & `app/src/main/res/values-my/strings.xml` *(modified)* — add Phase 13 widget strings and complete Burmese translations for Phases 10–13.
- `docs/spec/dhammameditate-shared-spec.md` & `app/build.gradle.kts` *(modified)* — update shared spec to `v1.5` and bump to `versionCode = 6`, `versionName = "1.0.0"`.

### Data Model / State Shape
- **Widget Preference Entry (`QuickStartWidgetStore`):**
  - Key: `"widget_session_${appWidgetId}"` → Value: `sessionId: String` (stored in `dhamma_meditate_prefs`).
  - No Room schema migration required (`AppDatabase` stays at `version = 4`).
- **Resolved Widget Display State (`QuickStartWidgetState`):**
  - `Configured(sessionId: String, title: String, targetDurationMs: Long)` — linked session exists and `session.isPlayable`.
  - `SessionRemoved` — `sessionId != null`, but session is missing from Room or `!session.isPlayable`.
  - `Unconfigured` — no `sessionId` stored for this `appWidgetId`.
- **Widget Launch Intent Contract (`MainActivity`):**
  - Action: `MainActivity.ACTION_QUICK_START_WIDGET`
  - Extra: `MainActivity.EXTRA_WIDGET_SESSION_ID` (`String`)
  - Data URI: `dhammameditate://widget/<appWidgetId>` (guarantees distinct `PendingIntent` instances across multiple widgets).

### Interface Surface (UI Screens & Widget)
- **Home Screen Widget (`2×1`, horizontally resizable):**
  - *Configured:* Title = `session.name` (white, max 2 lines, ellipsized); Subtitle = compact duration (`45 min`, `1h 15m`, `30s`, Western digits, muted warm tone); Right icon = Saffron play icon; Tap = launch `MainActivity` with `ACTION_QUICK_START_WIDGET`.
  - *Session Removed / Unconfigured:* Title = `"Session removed"` (or `"Quick Start"` if unconfigured); Subtitle = `"Tap to choose"` (localized); Tap = launch `QuickStartWidgetConfigActivity` with `EXTRA_APPWIDGET_ID`.
- **Widget Configuration Screen (`QuickStartWidgetConfigActivity`):**
  - Flat Monastic Maroon header (`"Choose a session"` + Close button) over `LightNeutral` surface.
  - *Populated:* Scrollable list of flat `CardSurface` session cards showing session name, Intro/Main track count, and target duration. Single tap saves & finishes.
  - *Empty:* Flat card explaining no playable saved sessions exist, with a `"Open Dhamma Meditate"` button that opens `MainActivity` and cancels widget creation.

### Value Sourcing & Key Invariants
- **Widget session title & duration:** sourced from `SessionRepository.getSession(sessionId)` (`sessions.name`, `sessions.targetDurationMs`) · invariant: always resolved fresh from Room on update so renames and duration edits reflect immediately.
- **Widget compact duration string:** derived by `QuickStartWidgetModel.formatCompactDurationMs(targetDurationMs)` using `Locale.US` Western digits (`0-9`) · invariant: never uses Burmese numerals.
- **Widget locale:** sourced from `AppLanguageStore.language.value` applied via `context.withAppLanguage(language)` · invariant: matches in-app language switcher (`English` / `မြန်မာ`) rather than only OS locale.
- **One-shot auto-start guard:** `autoStartRequestId` (`System.nanoTime()`) paired with `rememberSaveable` `lastHandledAutoStartRequestId` in `SessionPlayerScreen` · invariant: screen rotation or recomposition never re-triggers playback start or a duplicate Distraction Check dialog.
- **Zero-crash async receiver:** `QuickStartWidgetProvider.onUpdate` uses `goAsync()` with `try { ... } finally { pendingResult.finish() }` on `Dispatchers.IO`.

### Validation & Edge Cases
- **Invalid `appWidgetId` (`INVALID_APPWIDGET_ID`):** `QuickStartWidgetConfigActivity` immediately calls `finish()` with `RESULT_CANCELED`.
- **Deleted session tapped before refresh:** `SessionPlayerScreen` loads `session == null`, skips auto-start, and renders its existing `"Session unavailable"` card with a back button cleanly.
- **Same session already playing:** Tapping its widget opens `SessionPlayer` and sees `uiState.isActive == true`, so it does not restart or re-prompt Distraction Check.
- **Different session already playing:** `requestStartSession()` runs Distraction Check (if needed) and `PlaybackClient.startSession(sessionId)` cleanly replaces the active session from `00:00`.

## Build Plan
- [x] 1. Add `QuickStartWidgetStore`, pure-Kotlin `QuickStartWidgetModel` (state resolution + compact Western-digit duration formatting), and `QuickStartWidgetModelTest` unit tests *(satisfies AC-1, AC-3)*
- [x] 2. Add widget XML resources (`quick_start_widget_info.xml`, `widget_quick_start.xml`, `bg_widget_quick_start.xml`, `ic_widget_play.xml`) and Phase 13 English strings in `res/values/strings.xml` *(satisfies AC-1)*
- [x] 3. Implement `QuickStartWidgetUpdater`, `QuickStartWidgetProvider`, and Compose `QuickStartWidgetConfigActivity`, and register them in `AndroidManifest.xml` *(satisfies AC-1, AC-2, AC-3)*
- [x] 4. Wire `AppContainer`, `SessionRepository`, and `AppLanguageStore` widget-refresh hooks, plus `MainActivity` intent handling and `SessionPlayerScreen` one-shot auto-start integration *(satisfies AC-2, AC-3)*
- [x] 5. Audit all missing Burmese keys (Phases 10–13), auto-draft Burmese translations in `res/values-my/strings.xml` using the existing glossary, and present every auto-translated line to the user for review and edits *(satisfies AC-4)*
- [x] 6. Update `docs/spec/dhammameditate-shared-spec.md` to `v1.5` (Android `v1.0.0` parity) and bump `app/build.gradle.kts` to `versionCode = 6`, `versionName = "1.0.0"` *(satisfies AC-5)*

## Implementation Notes
- Widget XML drawables/layout use the exact `Color.kt` tokens (`MonasticMaroon` `#5E2418`, `MaroonOutline` `#834234`, `Saffron` `#F06A1A`, `WhiteMuted` `#D9C7C2`, `PureWhite` `#FFFFFF`) for visual parity with the in-app screens.
- `AppLanguageStore` is defined in `data/preferences/AppLanguage.kt` and `SessionRepository`'s track-removal/clamping method is `deleteTrackSafely`; wired `onWidgetsNeedRefresh` into both cleanly.

## Verification Checklist
### Build & Static Checks
- [x] `./gradlew testDebugUnitTest assembleDebug` passes with 0 failures/errors (including `QuickStartWidgetModelTest`).
- [x] Zero missing or mismatched string keys between `app/src/main/res/values/strings.xml` and `app/src/main/res/values-my/strings.xml`.

### System Integration & Wiring
- [x] `AndroidManifest.xml` registers `QuickStartWidgetProvider` (`APPWIDGET_UPDATE` + `@xml/quick_start_widget_info`) and `QuickStartWidgetConfigActivity` (`APPWIDGET_CONFIGURE`).
- [x] `AppContainer` wires `quickStartWidgetStore` and passes `onWidgetsNeedRefresh` into `SessionRepository` and `AppLanguageStore`.
- [x] `MainActivity` handles `ACTION_QUICK_START_WIDGET` in both `onCreate` and `onNewIntent`, forwarding `autoStartRequestId` to `SessionPlayerScreen`.

### Functional & Acceptance Checks
- [x] **AC-1:** Widget metadata defines a `2×1` horizontally resizable, `reconfigurable` flat Monastic Maroon widget; `QuickStartWidgetConfigActivity` lists playable saved sessions, handles empty state, persists `appWidgetId → sessionId`, and updates the widget immediately.
- [x] **AC-2:** Each widget builds a distinct `PendingIntent` (`dhammameditate://widget/<id>`); tapping opens `SessionPlayer` and triggers one-shot `requestStartSession()` (respecting Distraction Check and skipping restart if the same session is already active).
- [x] **AC-3:** Renaming/updating/deleting a session or switching in-app language triggers widget refresh; removed/unplayable sessions display localized removed copy and tap-to-reconfigure; `onDeleted` clears stored widget IDs.
- [x] **AC-4:** All Phases 10–13 Burmese strings are present in `res/values-my/strings.xml`, follow the app glossary with Western digits (`0-9`), and were reported to the user for review.
- [x] **AC-5:** `docs/spec/dhammameditate-shared-spec.md` is updated to `v1.5` covering Phases 10–13, and `app/build.gradle.kts` has `versionCode = 6`, `versionName = "1.0.0"`.
