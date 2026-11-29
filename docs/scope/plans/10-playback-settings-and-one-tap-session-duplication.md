# 10. Playback Settings & One-Tap Session Duplication

- **Date:** 2026-11-29
- **Phase:** 10 — Playback Settings & One-Tap Session Duplication
- **Project Mode:** Prototype / MVP
- **Build Approach:** Journey
- **Status:** Verified
- **Stack & Libraries:** Native Android (Kotlin, Gradle Kotlin DSL, `compileSdk = 35`, `minSdk = 26`), Jetpack Compose + Material 3 (flat Monastic Maroon & Saffron tokens), Jetpack Media3 (`ExoPlayer` + `MediaSessionService`), Room SQLite (KSP), `SharedPreferences` (`dhamma_meditate_prefs`), Kotlin Coroutines + `StateFlow`, manual `AppContainer` DI, JUnit 4 (zero new dependencies)

## Summary
This phase adds global **Playback Settings** for an optional **Settle-in Delay** (`Off`, `10s`, `15s`, `30s`, `60s`) and a **Configurable Fade-Out Window** (`Off`, `5s`, `10s`, `15s`, `30s`), accessible via a top-header Settings gear button on the Sessions and Library screens, alongside **One-Tap Session Duplication** directly from each saved session card. Playback settings are persisted in `dhamma_meditate_prefs` and snapshotted when playback starts so saved sessions, Quick Meditate, and single-track playback all honor them consistently—including when the user locks the screen immediately during settle-in.

## Rationale & Trade-Offs
- **Chosen direction:** Store global playback preferences in the existing `dhamma_meditate_prefs` `SharedPreferences` file (matching `AppLanguageStore`, `TutorialPreferencesStore`, and `QuickMeditateStore`), model settle-in as a first-class `PlaybackStatus.SETTLING` state in `MeditationTimerEngine`, and hold a bounded `PowerManager.PARTIAL_WAKE_LOCK` during `SETTLING` so locking the screen never stalls or drifts the countdown before `ExoPlayer` begins audio playback.
- **Runner-up considered:** Adding a 3rd `Settings` bottom navigation tab and/or custom numeric seconds inputs. Skipped to keep the 2-tab navigation (`Sessions` | `Library`) uncluttered and make playback settings one-tap with preset chips.
- **Trade-off accepted:** Per-session settle-in / fade-out overrides are intentionally deferred (per `SCOPE.md` Non-Goals), and Burmese translations for the new English strings are batched into Phase 13 (`Quick Start Home Screen Widget, Burmese Copy & v1.0.0 Release Prep`).

## Requirements & Acceptance Criteria
- **AC-1 (Global Playback Settings UI & Persistence):** Tapping the Settings gear button in the top header of `Sessions` or `Library` opens `PlaybackSettingsScreen`. Users can choose **Settle-in Delay** (`Off`, `10s`, `15s`, `30s`, `60s`; default `Off`) and **Fade-Out Window** (`Off`, `5s`, `10s`, `15s`, `30s`; default `10s`). Selections persist across app restarts in `dhamma_meditate_prefs` and take effect on the next session start without mutating any currently active sit.
- **AC-2 (Settle-in Delay Playback & Screen-Off Reliability):** When Settle-in Delay is non-zero, starting a saved session, Quick Meditate, or single-track session enters `PlaybackStatus.SETTLING` with audio silent, displays the settle-in countdown (`MM:SS`) in the player and `ActiveSessionBanner`, and counts down monotonically using `SystemClock.elapsedRealtime()` while holding a bounded `PARTIAL_WAKE_LOCK` so locking the screen immediately still triggers Intro/Main audio playback on time.
- **AC-3 (Settle-in Controls):** While in `SETTLING`, the player offers **Start now** (immediately skips the remaining settle-in delay and starts Intro/Main playback) and **Stop / Reset** (cancels settle-in and resets to `IDLE` at `00:00`). Lock-screen controls remain restricted.
- **AC-4 (Configurable Exponential Fade-Out):** Main playback uses the snapshotted global fade-out duration (`0s`, `5s`, `10s`, `15s`, `30s`), automatically capped to `minOf(fadeDurationMs, targetDurationMs)` for shorter timers. When set to `Off` (`0s`), audio stays at full `1.0f` volume until `00:00`, never enters `FADING`, and stops cleanly at `00:00`.
- **AC-5 (One-Tap Session Duplication):** Each `SessionCard` displays a flat Duplicate icon button alongside Edit and Delete. Tapping it immediately creates a new saved session in Room with a unique copy name (`"<Original Name> (Copy)"`, incrementing to `"(Copy 2)"`, `"(Copy 3)"`, etc. if needed), copies all Intro and Main queue tracks in exact order plus `targetDurationMs`, places the new copy at the top of the Sessions list (`updatedAtEpochMs = now`), and leaves the original session untouched.
- **AC-6 (Unit Test & Build Verification):** Pure-Kotlin unit tests cover `PlaybackSettings` sanitization, parameterized `FadeCurve`, `MeditationTimerEngine` (`SETTLING`, `skipSettleIn`, configurable `fadeDurationMs` including `0L`), and `SessionDuplication.buildCopyName`, and `./gradlew testDebugUnitTest assembleDebug` passes cleanly.

## Technical Design

### Files & Module Layout
- `app/src/main/java/com/dhammameditate/data/preferences/PlaybackSettingsStore.kt` *(new)* — `PlaybackSettings` data class, preset constants/sanitization, and `SharedPreferences` + `StateFlow` store (`dhamma_meditate_prefs`).
- `app/src/main/java/com/dhammameditate/data/repository/SessionDuplication.kt` *(new)* — Pure-Kotlin `buildCopyName(originalName, existingNames)` helper for collision-safe copy naming.
- `app/src/main/java/com/dhammameditate/data/repository/SessionRepository.kt` *(modified)* — Add transactional `duplicateSession(sessionId: String): String?` copying session + `session_tracks` with fresh UUIDs and current timestamps.
- `app/src/main/java/com/dhammameditate/data/local/SessionDao.kt` *(modified)* — Add `getAllSessionNames(): List<String>` query for copy-name deduplication inside `duplicateSession`.
- `app/src/main/java/com/dhammameditate/di/AppContainer.kt` *(modified)* — Register lazy `playbackSettingsStore: PlaybackSettingsStore`.
- `app/src/main/java/com/dhammameditate/playback/FadeCurve.kt` *(modified)* — Parameterize `effectiveFadeMs(targetDurationMs, fadeDurationMs)` and `gain(remainingMs, targetDurationMs, fadeDurationMs)` with default `DEFAULT_FADE_DURATION_MS = 10_000L` and `fadeDurationMs <= 0L` instant-stop handling.
- `app/src/main/java/com/dhammameditate/playback/MeditationTimerEngine.kt` *(modified)* — Add `PlaybackStatus.SETTLING`, `TimerTick.settleRemainingMs`, `settleInDelayMs` & `fadeDurationMs` parameters on `start(...)`, and `skipSettleIn(nowMs)` transition.
- `app/src/main/java/com/dhammameditate/playback/PlaybackState.kt` *(modified)* — Add `settleRemainingMs: Long = 0L` to `PlaybackSnapshot` and include `PlaybackStatus.SETTLING` in `isActive`.
- `app/src/main/java/com/dhammameditate/playback/PlaybackClient.kt` *(modified)* — Add `skipSettleIn()` sending `ACTION_SKIP_SETTLE_IN`.
- `app/src/main/java/com/dhammameditate/playback/MeditationPlaybackService.kt` *(modified)* — Read `playbackSettingsStore.settings.value` at start; prepare paused `ExoPlayer` + acquire bounded `PARTIAL_WAKE_LOCK` during `SETTLING`; transition cleanly to audio playback at `settleRemainingMs == 0L` or on `ACTION_SKIP_SETTLE_IN`; use snapshotted `fadeDurationMs` in tick loop; protect `SETTLING` in `onTaskRemoved`; release wake lock on all exit paths.
- `app/src/main/java/com/dhammameditate/ui/settings/PlaybackSettingsScreen.kt` *(new)* — Flat Monastic Maroon & Saffron Material 3 screen with preset chip selectors for Settle-in Delay and Fade-Out Window.
- `app/src/main/java/com/dhammameditate/ui/sessions/SessionsViewModel.kt` *(modified)* — Add `duplicateSession(sessionId: String)`.
- `app/src/main/java/com/dhammameditate/ui/sessions/SessionsScreen.kt` *(modified)* — Add Settings gear button to `SessionsHeader` and Duplicate (`Icons.Outlined.ContentCopy`) `IconButton` to `SessionCard`.
- `app/src/main/java/com/dhammameditate/ui/library/LibraryScreen.kt` *(modified)* — Add Settings gear button to `LibraryHeader` (matching `SessionsHeader`).
- `app/src/main/java/com/dhammameditate/ui/sessionplayer/SessionPlayerViewModel.kt` & `SessionPlayerScreen.kt` *(modified)* — Surface `SETTLING` state (`settleRemainingMs`, status pill/subtitle, **Start now** + **Stop / Reset** buttons, `isActive` lock).
- `app/src/main/java/com/dhammameditate/ui/player/PlayerViewModel.kt` & `PlayerScreen.kt` *(modified)* — Surface `SETTLING` state (`settleRemainingMs`, **Start now** + **Stop / Reset**, timer lock).
- `app/src/main/java/com/dhammameditate/ui/common/ActiveSessionBanner.kt` *(modified)* — Show `"Settling in · MM:SS"` when `playback.status == PlaybackStatus.SETTLING`.
- `app/src/main/java/com/dhammameditate/MainActivity.kt` *(modified)* — Add `AppDestination.PlaybackSettings` (with `returnTab: HomeTab` in `AppDestinationSaver`), wire Settings button callbacks from `SessionsScreen` & `LibraryScreen`, and render `PlaybackSettingsScreen`.
- `app/src/main/res/values/strings.xml` *(modified)* — Add English copy for Playback Settings, Settle-in states/actions, and Duplicate button content description.
- `app/src/test/java/com/dhammameditate/data/preferences/PlaybackSettingsTest.kt` *(new)* — Unit tests for preset validation and sanitization.
- `app/src/test/java/com/dhammameditate/data/repository/SessionDuplicationTest.kt` *(new)* — Unit tests for `buildCopyName` (English, Burmese, repeated copies, whitespace trimming).
- `app/src/test/java/com/dhammameditate/playback/FadeCurveTest.kt` & `MeditationTimerEngineTest.kt` *(modified)* — Add tests for configurable fade (`0s`, `5s`, `15s`, `30s`, short-timer cap) and `SETTLING` countdown / `skipSettleIn` / `stopAndReset`.

### Data Model / State Shape
- **`PlaybackSettings`** (`dhamma_meditate_prefs`):
  - `settleInDelaySeconds: Int = 0` — key `playback_settle_in_delay_seconds`; allowed values: `listOf(0, 10, 15, 30, 60)` (`settleInDelayMs = settleInDelaySeconds * 1_000L`).
  - `fadeOutSeconds: Int = 10` — key `playback_fade_out_seconds`; allowed values: `listOf(0, 5, 10, 15, 30)` (`fadeOutMs = fadeOutSeconds * 1_000L`).
- **`PlaybackStatus` enum:**
  - `IDLE`, `SETTLING`, `INTRO_PLAYING`, `INTRO_PAUSED`, `PLAYING`, `PAUSED`, `FADING`, `COMPLETED`.
- **`TimerTick` & `PlaybackSnapshot` additions:**
  - `settleRemainingMs: Long = 0L` (non-zero only while `status == PlaybackStatus.SETTLING`).
- **Room Schema:** Unchanged (Room v2 `sessions` + `session_tracks` already supports duplication with zero migration).

### Interface Surface (UI Screens & Actions)
| Surface | Controls & States |
|---|---|
| `SessionsHeader` & `LibraryHeader` | Add flat white `Icons.Outlined.Settings` `IconButton` next to `LanguageTogglePill` → navigates to `AppDestination.PlaybackSettings(returnTab)`. |
| `PlaybackSettingsScreen` | Monastic Maroon top bar with Back button + title `"Playback settings"`. Two flat `CardSurface` cards (`1.dp` `OutlineNeutral` border, `tonalElevation = 0.dp`): **Settle-in delay** (`Off`, `10s`, `15s`, `30s`, `60s` chips + helper text) and **Fade-out window** (`Off`, `5s`, `10s`, `15s`, `30s` chips + helper text noting changes apply on next session start). |
| `SessionCard` (`SessionsScreen`) | Row of 3 compact `38.dp` `IconButton`s: Duplicate (`Icons.Outlined.ContentCopy`), Edit (`Icons.Outlined.Edit`), Delete (`Icons.Outlined.DeleteOutline`). Tapping Duplicate inserts copy immediately; list updates reactively via Room `Flow`. |
| `SessionPlayerScreen` & `PlayerScreen` (`SETTLING` state) | Status pill: `"Settle in"`; big countdown displays `settleRemainingMs` (`MM:SS`); subtitle: `"Get into posture before audio starts"`; primary Saffron button: `"Start now"` (`skipSettleIn()`); secondary button: `"Stop / Reset"` (`stopAndReset()`). |
| `ActiveSessionBanner` (`SETTLING` state) | Displays `"<Session/Track Title>"` and `"Settling in · MM:SS"`. |

### Value Sourcing & Key Invariants
- **Settle-in delay & fade-out duration:** sourced from `PlaybackSettingsStore.settings.value` snapshotted once in `MeditationPlaybackService` when a session starts · invariant: mid-session setting changes never alter the active sit's fade window or settle-in state.
- **Settle-in countdown (`settleRemainingMs`):** derived solely from `SystemClock.elapsedRealtime()` delta (`settleDurationMs - (nowMs - settleStartedAtMs)`) · invariant: never accumulated from coroutine `delay()` ticks; waking from screen-off always yields exact elapsed time.
- **Main timer anchor after settle-in:** `segmentStartedAtMs` is anchored at the exact `nowMs` when settle-in finishes (or `skipSettleIn` fires) and Main begins (or after Intro completes if `hasIntro == true`) · invariant: settle-in time never consumes any Main meditation timer duration.
- **Wake lock safety during `SETTLING`:** `PowerManager.PARTIAL_WAKE_LOCK` (`DhammaMeditate:SettleIn`) acquired only when entering `SETTLING` with timeout `settleInDelayMs + 5_000L`, and unconditionally released on transition to audio playback, `stopAndReset()`, `onPlayerError()`, and `onDestroy()`.
- **Fade-out `0s` invariant:** when `fadeDurationMs == 0L`, `FadeCurve.effectiveFadeMs` returns `0L`, `FadeCurve.gain` returns `1.0f` for all `remainingMs > 0L` and `0.0f` at `remainingMs == 0L`, and `MeditationTimerEngine` transitions directly `PLAYING -> COMPLETED` without entering `FADING`.
- **Duplicate session naming & integrity:** sourced from `SessionDao.getAllSessionNames()` inside the Room transaction; preserves exact `intro` and `main` track order and `targetDurationMs` (even if the source session currently has `needsMainTrack == true` so duplication never crashes or silently fails).

### Validation & Edge Cases
- **Corrupted/unexpected `SharedPreferences` values:** `PlaybackSettingsStore` sanitizes any stored integer not in the allowed preset lists back to defaults (`0s` settle-in, `10s` fade-out).
- **Audio focus denied when settle-in finishes:** When `SETTLING` transitions to `INTRO_PLAYING` / `PLAYING` and `exoPlayer.play()` is called, check `isPlaybackBlockedOrSuppressed()` and invoke `pauseTimerOnly()` identically to normal session start.
- **External media play button during `SETTLING`:** `handleExternalPlay()` treats `PlaybackStatus.SETTLING` as a safe no-op (or skips settle-in only via explicit in-app `ACTION_SKIP_SETTLE_IN`).
- **Rapid double-tap on Duplicate:** Each tap runs sequentially in Room transaction and `buildCopyName` checks current DB names inside the transaction, producing deterministic `(Copy)` and `(Copy 2)` without crashing.

## Build Plan
- [x] 1. Add `PlaybackSettingsStore` (`dhamma_meditate_prefs`), register in `AppContainer`, add pure-Kotlin `SessionDuplication`, parameterize `FadeCurve`, and extend `MeditationTimerEngine` + `PlaybackSnapshot` for `SETTLING` and configurable fade-out, with JUnit 4 unit tests (`PlaybackSettingsTest`, `SessionDuplicationTest`, `FadeCurveTest`, `MeditationTimerEngineTest`). *(satisfies AC-1, AC-2, AC-4, AC-5, AC-6)*
- [x] 2. Wire `PlaybackSettingsStore`, `SETTLING` wake-locked countdown, `ACTION_SKIP_SETTLE_IN`, `onTaskRemoved` guard, and snapshotted `fadeDurationMs` into `MeditationPlaybackService` and `PlaybackClient`. *(satisfies AC-2, AC-3, AC-4)*
- [x] 3. Update `SessionPlayerViewModel`, `SessionPlayerScreen`, `PlayerViewModel`, `PlayerScreen`, and `ActiveSessionBanner` to render `SETTLING` countdown, status copy, **Start now**, and **Stop / Reset** controls. *(satisfies AC-2, AC-3)*
- [x] 4. Build `PlaybackSettingsScreen`, add English `res/values/strings.xml` entries, wire `AppDestination.PlaybackSettings` in `MainActivity`, and add the Settings gear button to `SessionsHeader` and `LibraryHeader`. *(satisfies AC-1)*
- [x] 5. Add `SessionDao.getAllSessionNames`, `SessionRepository.duplicateSession`, `SessionsViewModel.duplicateSession`, and the Duplicate `IconButton` on `SessionCard` in `SessionsScreen`. *(satisfies AC-5)*

## Implementation Notes
None yet.

## Verification Checklist
### Build & Static Checks
- [x] `./gradlew testDebugUnitTest assembleDebug` passes with zero errors.
- [x] New and updated unit tests pass: `PlaybackSettingsTest`, `SessionDuplicationTest`, `FadeCurveTest`, `MeditationTimerEngineTest`.

### System Integration & Wiring
- [x] `AppContainer.playbackSettingsStore` is wired into `MainActivity` (`PlaybackSettingsScreen`) and `MeditationPlaybackService` with zero orphaned stores or dead intents.
- [x] `AppDestination.PlaybackSettings` survives configuration change / process recreation via `AppDestinationSaver` and returns to the originating tab (`SESSIONS` or `LIBRARY`).
- [x] `PARTIAL_WAKE_LOCK` in `MeditationPlaybackService` is released on every exit path (settle-in complete, `skipSettleIn`, `stopAndReset`, `onPlayerError`, `onDestroy`).

### Functional & Acceptance Checks
- [x] **AC-1:** Tap Settings gear on Sessions or Library -> `PlaybackSettingsScreen` opens -> select `15s` settle-in and `30s` fade-out -> restart app -> settings remain `15s` and `30s`; changing settings during active playback does not alter the running session.
- [x] **AC-2:** With Settle-in Delay set to `15s`, start a saved session and Quick Meditate -> player enters `SETTLING` with audio silent, counts down `00:15` to `00:00` even with screen locked, then starts Intro (or Main + timer) cleanly without consuming Main timer duration.
- [x] **AC-3:** During `SETTLING`, tapping **Start now** immediately begins Intro/Main playback; tapping **Stop / Reset** cancels settle-in and returns cleanly to `IDLE`.
- [x] **AC-4:** With Fade-Out Window set to `Off` (`0s`), audio plays at full volume until `00:00` and stops cleanly without `FADING`; with `30s`, exponential fade begins at `00:30` remaining (or immediately if total timer is `< 30s`).
- [x] **AC-5:** Tap Duplicate on a saved session -> `"<Name> (Copy)"` immediately appears at the top of Sessions with identical Intro/Main queues and timer; tapping Duplicate again creates `"<Name> (Copy 2)"`; original session is unchanged.
