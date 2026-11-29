# Code Review: Playback Settings & One-Tap Session Duplication (`2026-11-29`)

- **Project Mode:** Prototype / MVP
- **Scope:** 25 code/test/resource files (uncommitted changes on `main`)
- **Reviewer:** Read-only `research` subagent (fresh-eyes review)
- **Verdict:** Approved (after fixes)

## Summary
Phase 10 is cleanly structured—the monotonic `MeditationTimerEngine` `SETTLING` state, parameterized `FadeCurve`, `PlaybackSettingsStore`, transactional `SessionRepository.duplicateSession`, and flat Material 3 UI wiring are well-implemented and well-tested. However, there is one confirmed Android 12–15 (`targetSdk = 35`) lifecycle blocker in `MeditationPlaybackService`: the service is not promoted to a foreground service during `SETTLING`, which breaks AC-2's screen-off settle-in guarantee when the user locks the phone immediately during a 15s–60s delay.

## Blockers
### 🔴 `MediaSessionService` is not promoted to foreground during `SETTLING` — `app/src/main/java/com/dhammameditate/playback/MeditationPlaybackService.kt:578-588, 842-852, 1112-1126`
- **Problem:** When entering `SETTLING`, both `startQuickTrackSession()` (lines 578–588) and `startTwoZoneSession()` (lines 842–852) call `exoPlayer.pause()` + `exoPlayer.prepare()` (leaving `exoPlayer.playWhenReady == false`), and `MeditationPlaybackService` neither overrides `onUpdateNotification(session, startInForegroundRequired)` nor triggers foreground promotion. In Media3 `1.5.1`, `MediaSessionService` only promotes itself via `startForeground(..., FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)` when `playWhenReady == true` unless `startInForegroundRequired = true` is passed. Holding a `PARTIAL_WAKE_LOCK` alone does not promote a `Service` to foreground or exempt it from Android 12+ background FGS restrictions.
- **Impact:** When a user enables a 15s/30s/60s Settle-in delay, taps Start, and immediately locks the screen (the exact scenario in AC-2 and `settings_settle_in_description`), the app leaves the foreground while `MeditationPlaybackService` is still a background service. On Android 14–15, the process can be frozen before settle-in finishes; even if the wake lock keeps the tick loop alive, calling `exoPlayer.play()` at `settleRemainingMs == 0L` (line 1116) triggers Media3 to call `startForegroundService()` / `startForeground()` from the background, risking `ForegroundServiceStartNotAllowedException` and broken off-screen playback start.
- **Suggested Fix:**
  1. Override `onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean)` in `MeditationPlaybackService` to pass `startInForegroundRequired || timerEngine.currentStatus() == PlaybackStatus.SETTLING` to `super.onUpdateNotification(...)`.
  2. Immediately after `exoPlayer.setMediaItems(...)` + `exoPlayer.pause()` + `exoPlayer.prepare()` in both `SETTLING` branches (lines 584 and 848), explicitly call `mediaSession?.let { onUpdateNotification(it, /* startInForegroundRequired = */ true) }` while the user's Start tap is still in the foreground.
  3. In `stopAndReset(...)` and `onPlayerError(...)`, call `mediaSession?.let { onUpdateNotification(it, /* startInForegroundRequired = */ false) }` (or `stopForeground(STOP_FOREGROUND_REMOVE)` when canceling from `SETTLING`) so canceling settle-in cleanly demotes the foreground notification.

## Minor & Nits
- 🟡 `app/src/main/java/com/dhammameditate/playback/MeditationPlaybackService.kt:914-918, 1113-1117` — `releaseSettleWakeLock()` is called immediately *before* `exoPlayer.play()`; moving it immediately *after* `exoPlayer.play()` ensures ExoPlayer's `C.WAKE_MODE_LOCAL` wake lock is acquired before releasing `settleWakeLock` (gapless handoff).
- 🟡 `app/src/main/java/com/dhammameditate/ui/settings/PlaybackSettingsScreen.kt:195` — `SettingsPresetChip` uses `.clickable(...)` without selection semantics; using `.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)` lets TalkBack announce the selected preset.
- ⚪ `app/src/main/java/com/dhammameditate/ui/sessions/SessionsScreen.kt:156` — Tapping Duplicate inserts the new copy at index 0 (`updatedAtEpochMs = now`), which works well for short lists, though users scrolled down a longer list won't see visual confirmation unless scrolled to top or shown a brief notice.

## Strengths
- **Solid pure-Kotlin state machine & math:** `MeditationTimerEngine` (`SETTLING`, `skipSettleIn`, `fadeDurationMs = 0L`, monotonic `elapsedRealtime()` deltas) and parameterized `FadeCurve` handle short-timer capping, `SETTLING -> FADING` transitions, and instant-stop `0s` fade cleanly with strong JUnit 4 coverage (`MeditationTimerEngineTest`, `FadeCurveTest`, `PlaybackSettingsTest`).
- **Race-safe session duplication:** `SessionRepository.duplicateSession` executes `getSessionById`, `getSessionTracks`, `getAllSessionNames`, and inserts inside a single Room `database.withTransaction`, ensuring rapid double-taps produce deterministic `(Copy)` / `(Copy 2)` names and safely handle `needsMainTrack == true` or concurrently deleted sessions.

## Resolution
All 4 findings (1 Blocker, 2 Minors, 1 Nit) were fixed and re-verified:
- `MeditationPlaybackService`: Overrode `onUpdateNotification(session, startInForegroundRequired)` to keep foreground promotion active during `SETTLING`, explicitly triggered `onUpdateNotification(it, true)` on entering `SETTLING`, demoted with `onUpdateNotification(it, false)` on `stopAndReset` / `onPlayerError` / `publishError`, and moved `releaseSettleWakeLock()` to immediately after `exoPlayer.play()` for gapless wake-lock handoff.
- `PlaybackSettingsScreen`: Switched `SettingsPresetChip` to `.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)`.
- `SessionsScreen`: Added `rememberLazyListState()` and animated scroll to top (`0`) on Duplicate.
- Re-ran `./gradlew testDebugUnitTest assembleDebug` → `BUILD SUCCESSFUL` (10/10 suites, 81 tests passed, debug APK built).
