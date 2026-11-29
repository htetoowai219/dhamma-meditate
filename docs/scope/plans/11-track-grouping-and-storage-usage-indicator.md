# 11. Track Grouping & Storage Usage Indicator

- **Date:** 2026-11-29
- **Phase:** 11 — Track Grouping & Storage Usage Indicator
- **Project Mode:** Prototype / MVP
- **Build Approach:** Journey
- **Status:** Verified
- **Stack & Libraries:** Native Android (Kotlin, Gradle Kotlin DSL, `compileSdk = 35`, `minSdk = 26`), Jetpack Compose + Material 3 (flat Monastic Maroon & Saffron tokens, `tonalElevation = 0.dp`, Western `0-9` numerals), Room SQLite (`AppDatabase` v3 via `MIGRATION_2_3`, KSP), Kotlin Coroutines + `StateFlow`, manual `AppContainer` DI, JUnit 4

## Summary
Adds multi-tag audio track organization (`track_tags` + `track_tag_cross_ref`) so libraries with 50+ files stay fast to scan via one-tap filter chips in the Library, Session Editor track picker, and Quick Meditate track picker, alongside a reactive Storage Usage summary strip at the top of the Library showing total disk space used by app-private imported audio files. Tag assignment lives inside an upgraded combined Edit Track dialog (Title + Tags + inline tag creation) so `TrackCard` stays uncluttered, paired with a lightweight Manage Tags dialog for creating, renaming, and deleting tags.

## Rationale & Trade-Offs
- **Chosen direction:** Many-to-many Room join table (`track_tags` + `track_tag_cross_ref`) with cascade deletes, combined Edit Track dialog (reusing the existing Edit icon), single-select horizontal filter chips (`All` / `<Tags>` / `Untagged`), and live filesystem byte summation in `TrackRepository` derived from Room's `observeTracks()` flow.
- **Runner-up considered:** Single folder column (`group_name`) on `tracks` or persisting `file_size_bytes` in SQLite. Skipped single-folder because users want cross-cutting tags (e.g., `"Sayadaw A"` + `"Main"`), and skipped storing a duplicate `file_size_bytes` column because summing `File.length()` over `filesDir/audio/` on `Dispatchers.IO` whenever `tracks` changes is fast for 50–500 files, requires no backfill migration for existing tracks, and never drifts from disk truth.
- **Trade-off accepted:** Filter chips use single-select filtering (`All`, one tag, or `Untagged`) rather than multi-tag boolean AND/OR queries so scanning a 50+ track picker stays one tap. Burmese localization for new Phase 11 strings is deferred to Phase 13 per `docs/scope/SCOPE.md`.

## Requirements & Acceptance Criteria
- **AC-1:** Existing tracks can be assigned zero, one, or multiple tags (and renamed) in a single combined **Edit Track** dialog opened from the existing Edit icon on `TrackCard`, including creating a new tag inline and immediately selecting it.
- **AC-2:** Users can create, rename, and delete tags from a **Manage Tags** dialog opened from the Library summary strip; deleting a tag unlinks it from tracks without deleting any audio files or sessions, and duplicate tag names (case-insensitive) are prevented cleanly.
- **AC-3:** When at least one tag exists, a flat horizontal filter chip row (`All`, tags sorted alphabetically, and `Untagged` when untagged tracks exist) appears in the **Library**, **Session Editor** track picker, and **Quick Meditate** track picker; selecting a chip filters the displayed list immediately, and `TrackCard` / picker rows show subtle tag labels.
- **AC-4:** When the Library has at least one track, a compact **Storage Usage** summary strip appears at the top of the Library list displaying total track count and formatted audio storage used (e.g., `24 tracks · 412 MB`, Western digits `0-9`), updating immediately when tracks are imported or deleted.
- **AC-5:** Existing Room v2 databases upgrade cleanly to v3 via `MIGRATION_2_3` with zero data loss for existing tracks and sessions, and deleting a track cascades cleanly to `track_tag_cross_ref`.
- **AC-6:** All new UI strictly follows flat Material 3 Monastic Maroon & Saffron styling (`tonalElevation = 0.dp`, zero gradients/emojis), TalkBack `.selectable` / `.toggleable` semantics on chips, and clean empty/filtered-empty states.

## Technical Design

### Files & Module Layout
- `app/src/main/java/com/dhammameditate/data/local/TrackTagEntity.kt` — *(new)* Room `@Entity` for `track_tags`.
- `app/src/main/java/com/dhammameditate/data/local/TrackTagCrossRef.kt` — *(new)* Room `@Entity` join table `track_tag_cross_ref` with cascade FKs.
- `app/src/main/java/com/dhammameditate/data/local/TrackTagDao.kt` — *(new)* Room `@Dao` for tag CRUD, cross-ref queries, and atomic track-tag replacement.
- `app/src/main/java/com/dhammameditate/data/local/AppDatabase.kt` — *(modified)* Bump DB version `2 -> 3`, register `TrackTagEntity`, `TrackTagCrossRef`, `trackTagDao()`, and `MIGRATION_2_3`.
- `app/src/main/java/com/dhammameditate/data/repository/TrackTagging.kt` — *(new)* Pure-Kotlin `TrackWithTags`, `TrackFilter` (`All`, `Tag(tagId)`, `Untagged`), tag name normalization/keying, filtering, and active-filter fallback logic.
- `app/src/main/java/com/dhammameditate/data/repository/StorageUsageFormatter.kt` — *(new)* Pure-Kotlin SI `MB` / `GB` formatter with `Locale.US` Western digits.
- `app/src/main/java/com/dhammameditate/data/repository/TrackRepository.kt` — *(modified)* Inject `AppDatabase` + `TrackTagDao`; add `observeAllTags()`, `observeTracksWithTags()`, `observeStorageUsageBytes()`, `createTag()`, `renameTag()`, `deleteTag()`, and transactional `updateTrackDetails(trackId, rawTitle, tagIds)`.
- `app/src/main/java/com/dhammameditate/di/AppContainer.kt` — *(modified)* Pass `database` and `database.trackTagDao()` into `TrackRepository`.
- `app/src/main/java/com/dhammameditate/ui/common/TrackTagFilterRow.kt` — *(new)* Shared flat horizontal filter chip bar (`All` / `<Tags>` / `Untagged`) and compact tag pill badge composable.
- `app/src/main/java/com/dhammameditate/ui/library/LibraryViewModel.kt` — *(modified)* Expose `allTags`, `tracksWithTags`, `filteredTracks`, `activeFilter`, `storageUsageBytes`, `pendingTrackEdit` (replaces `pendingTrackRename`), and `manageTagsState`; add tag CRUD, filter selection, and combined edit-track save actions.
- `app/src/main/java/com/dhammameditate/ui/library/LibraryScreen.kt` — *(modified)* Render compact Storage Usage summary strip + `Manage tags` action, `TrackTagFilterRow`, tag pills on `TrackCard`, filtered-empty state, combined `EditTrackDialog`, and `ManageTagsDialog`.
- `app/src/main/java/com/dhammameditate/ui/editor/SessionEditorViewModel.kt` — *(modified)* Observe `tracksWithTags` and `allTags` for the track picker.
- `app/src/main/java/com/dhammameditate/ui/editor/SessionEditorScreen.kt` — *(modified)* Upgrade shared `internal fun TrackPickerSheetContent` to accept `tracks: List<TrackWithTags>` + `allTags: List<TrackTagEntity>`, render `TrackTagFilterRow`, subtle tag labels per track row, and filtered-empty state.
- `app/src/main/java/com/dhammameditate/ui/quickmeditate/QuickMeditateViewModel.kt` — *(modified)* Observe `tracksWithTags` and `allTags` for the track picker.
- `app/src/main/java/com/dhammameditate/ui/quickmeditate/QuickMeditateScreen.kt` — *(modified)* Pass `uiState.libraryTracksWithTags` and `uiState.allTags` into `TrackPickerSheetContent`.
- `app/src/main/res/values/strings.xml` — *(modified)* Add English strings for Storage Usage summary, filter chips, combined Edit Track dialog, Manage Tags dialog, and filtered-empty state.
- `app/src/test/java/com/dhammameditate/data/repository/TrackTaggingTest.kt` — *(new)* Unit tests for tag normalization, filtering (`All`, `Tag`, `Untagged`), multi-tag matches, and deleted-tag filter fallback.
- `app/src/test/java/com/dhammameditate/data/repository/StorageUsageFormatterTest.kt` — *(new)* Unit tests for `0 B`, sub-MB, `< 10 MB`, `10..999 MB`, `>= 1 GB`, and Western numeral output.

### Data Model / State Shape
- **`track_tags` (`TrackTagEntity`):**
  - `id: String` (`@PrimaryKey`, UUID string)
  - `name: String` (`@ColumnInfo(name = "name")`, trimmed display name, 1..40 chars)
  - `normalizedName: String` (`@ColumnInfo(name = "normalized_name")`, `UNIQUE` index; `name.trim().lowercase(Locale.ROOT)`)
  - `createdAtEpochMs: Long` (`@ColumnInfo(name = "created_at_epoch_ms")`)
- **`track_tag_cross_ref` (`TrackTagCrossRef`):**
  - `trackId: String` (`@ColumnInfo(name = "track_id")`, FK -> `tracks(id)` `ON DELETE CASCADE`)
  - `tagId: String` (`@ColumnInfo(name = "tag_id")`, FK -> `track_tags(id)` `ON DELETE CASCADE`)
  - Composite primary key: `primaryKeys = ["track_id", "tag_id"]`
  - Indexes: `track_id`, `tag_id`
- **`TrackWithTags`:**
  - `track: TrackEntity`
  - `tags: List<TrackTagEntity>` (sorted alphabetically by `name`, case-insensitive)
- **`TrackFilter` (sealed interface):**
  - `data object All : TrackFilter`
  - `data class Tag(val tagId: String) : TrackFilter`
  - `data object Untagged : TrackFilter`
- **`PendingTrackEdit` (replaces `PendingTrackRename` for existing tracks; post-import `ImportRenameState` stays unchanged):**
  - `track: TrackEntity`
  - `draftTitle: String`
  - `selectedTagIds: Set<String>`
  - `newTagInput: String`
  - `showBlankTitleError: Boolean`
  - `newTagError: UiText?`

### Interface Surface (UI Screens & Dialogs)
- **Library Storage Summary Strip (`LibraryScreen`):**
  - Visible when `uiState.tracks.isNotEmpty()`.
  - Flat `Surface(color = CardSurface, border = 1.dp OutlineNeutral, shape = 12.dp)` above the filter row/list.
  - Left: `"N tracks · X MB"` (singular `"1 track · X MB"` when `size == 1`), Western numerals.
  - Right: `TextButton` `"Manage tags"` (`MonasticMaroon`).
- **`TrackTagFilterRow` (`LibraryScreen` + `TrackPickerSheetContent`):**
  - Hidden when `allTags.isEmpty()`.
  - Horizontal `LazyRow` of flat 36dp chips (`All`, each tag sorted A–Z, and `Untagged` if any track has `tags.isEmpty()`).
  - Selected chip: `Saffron` fill + `PureWhite` label; unselected: `CardSurface` + `OutlineNeutral` border + `InkPrimary` label; `.selectable(selected, role = Role.RadioButton)`.
- **`TrackCard` (`LibraryScreen`):**
  - Unchanged action buttons (Edit, Delete, Chevron).
  - Below duration, if `trackWithTags.tags.isNotEmpty()`, renders up to 3 compact flat tag pills (`LightNeutral` fill, `OutlineNeutral` border, `InkSecondary` text) plus `"+N"` if more than 3.
- **Combined `EditTrackDialog` (`LibraryScreen`):**
  - Title `OutlinedTextField` (blank validation preserved).
  - **Tags** section: `FlowRow` of toggleable multi-select tag chips (`.toggleable` semantics) + inline single-line `"New tag"` `OutlinedTextField` with `"Add"` button.
  - Submitting an inline tag name that already exists (case-insensitive) selects the existing tag and clears the input instead of showing an error.
  - Confirm (`Save`) atomically updates title (and calls `playbackClient.notifyTrackRenamed` if changed) and replaces the track's tag links in Room.
- **`ManageTagsDialog` (`LibraryScreen`):**
  - Inline `"New tag"` input + `"Add"` button at top (with duplicate/blank validation).
  - Scrollable list of existing tags showing tag name + track count (`"N tracks"`), Rename icon (toggles inline edit field with Save/Cancel), and Delete icon (triggers inline confirmation warning that audio files are kept).
  - Empty state when no tags exist yet: `"No tags yet. Create a tag above to organize your audio library."`
- **`TrackPickerSheetContent` (`SessionEditorScreen` & `QuickMeditateScreen`):**
  - Keeps local `remember(allTags)` filter state (`TrackFilter.All` default, auto-falling back via `resolveActiveFilter`).
  - Displays `TrackTagFilterRow` below the sheet divider when `allTags.isNotEmpty()`.
  - Displays subtle tag names alongside duration (`"12:30 · Sayadaw A, Main"`) on each picker row.
  - Filtered-empty state when a tag has 0 matching tracks (`"No tracks in this tag"` + `"Show all"` button).

### Value Sourcing & Key Invariants
- **Storage usage bytes:** Sourced from `TrackRepository.observeStorageUsageBytes()` (`trackDao.observeAll().mapLatest { tracks -> withContext(Dispatchers.IO) { tracks.sumOf { resolveAudioFile(it).takeIf(File::exists)?.length() ?: 0L } } }`). Invariant: reflects actual on-disk bytes in `filesDir/audio/` for all registered tracks and updates reactively on import/delete.
- **Formatted storage text:** Sourced from `StorageUsageFormatter.formatBytes(bytes)` using SI units (`1_000_000L` = 1 MB, `1_000_000_000L` = 1 GB) and `Locale.US` Western digits: `0L` → `"0 MB"`, `1..9_999_999` → 1 decimal `"X.X MB"` (minimum `"0.1 MB"`), `10_000_000..999_999_999` → whole `"412 MB"`, `>= 1_000_000_000` → 1 decimal `"1.2 GB"`.
- **Track tags list:** Sourced from `TrackRepository.observeTracksWithTags()` combining `trackDao.observeAll()`, `trackTagDao.observeAllTags()`, and `trackTagDao.observeAllCrossRefs()`. Invariant: every track's tags are sorted alphabetically (case-insensitive); orphaned cross-refs cannot persist due to `ON DELETE CASCADE`.
- **Tag uniqueness:** Enforced by `normalized_name = name.trim().lowercase(Locale.ROOT)` with a SQLite `UNIQUE` index on `track_tags(normalized_name)`.
- **Active filter safety:** `TrackTagging.resolveActiveFilter(current, availableTags)` always resets `TrackFilter.Tag(id)` to `TrackFilter.All` if `id` no longer exists, and resets `TrackFilter.Untagged` to `TrackFilter.All` if no tags exist.

### Security, Validation & Edge Cases
- **Validation:** Tag names are trimmed, internal whitespace preserved, rejected if blank, and capped at 40 characters (`TrackTagging.MAX_TAG_NAME_LENGTH = 40`). Track titles retain `TrackTitleValidation.normalize`.
- **Deletion safety:** Deleting a tag executes `DELETE FROM track_tags WHERE id = :id`, which cascades only to `track_tag_cross_ref`—never touching `tracks`, `sessions`, `session_tracks`, or `filesDir/audio/`.
- **Offline & Performance:** All queries and file-length checks run on `Dispatchers.IO`; `LazyColumn` and `LazyRow` keep 50+ track libraries and pickers smooth with zero main-thread disk I/O.

## Build Plan
- [x] 1. Add Room v3 entities (`TrackTagEntity`, `TrackTagCrossRef`), `TrackTagDao`, `MIGRATION_2_3` in `AppDatabase`, and pure-Kotlin `TrackTagging` + `StorageUsageFormatter` with unit tests (`TrackTaggingTest`, `StorageUsageFormatterTest`). *(satisfies AC-2, AC-4, AC-5)*
- [x] 2. Extend `TrackRepository` and `AppContainer` with `observeAllTags()`, `observeTracksWithTags()`, `observeStorageUsageBytes()`, tag CRUD (`createTag`, `renameTag`, `deleteTag`), and transactional `updateTrackDetails(...)`. *(satisfies AC-1, AC-2, AC-4, AC-5)*
- [x] 3. Build shared `TrackTagFilterRow` and tag pill composables in `ui/common/TrackTagFilterRow.kt`, and add all English strings to `app/src/main/res/values/strings.xml`. *(satisfies AC-3, AC-6)*
- [x] 4. Upgrade `LibraryViewModel` and `LibraryScreen` with the Storage Usage summary strip, `TrackTagFilterRow`, `TrackCard` tag pills, filtered-empty state, combined `EditTrackDialog` (title + multi-select tags + inline tag creation), and `ManageTagsDialog` (create/rename/delete). *(satisfies AC-1, AC-2, AC-3, AC-4, AC-6)*
- [x] 5. Wire `tracksWithTags` and `allTags` into `SessionEditorViewModel`, `QuickMeditateViewModel`, and shared `TrackPickerSheetContent` (`SessionEditorScreen` + `QuickMeditateScreen`). *(satisfies AC-3, AC-6)*

## Implementation Notes
- Kept `PendingTrackRename` in `TrackNaming.kt` so existing Phase 04 `TrackNamingTest` continues covering rename validation while `LibraryViewModel` and `LibraryScreen` use the new combined `PendingTrackEdit` state.

## Verification Checklist
### Build & Static Checks
- [x] `./gradlew testDebugUnitTest assembleDebug` passes with 0 errors and all unit test suites (including `TrackTaggingTest` and `StorageUsageFormatterTest`) pass cleanly.

### System Integration & Wiring
- [x] `AppDatabase` is at `version = 3`, registers `TrackTagEntity`, `TrackTagCrossRef`, and `MIGRATION_2_3`, and `AppContainer` wires `database` + `trackTagDao()` into `TrackRepository`.
- [x] `LibraryViewModel`, `SessionEditorViewModel`, and `QuickMeditateViewModel` observe live `tracksWithTags` and `allTags` from `TrackRepository` with zero orphaned files or dead handlers.

### Functional & Acceptance Checks
- [x] **AC-1:** Tapping Edit on a `TrackCard` opens the combined `EditTrackDialog` with title validation, multi-select tag toggles, and inline tag creation; saving persists both title (updating active playback metadata if renamed) and tag assignments across restarts.
- [x] **AC-2:** Opening `ManageTagsDialog` from the Library summary strip supports creating, renaming (with blank/duplicate validation), and deleting tags without deleting audio files or sessions.
- [x] **AC-3:** `TrackTagFilterRow` (`All` / `<Tags>` / `Untagged`) is hidden when 0 tags exist and appears in Library, Session Editor picker, and Quick Meditate picker once tags exist, filtering tracks immediately and showing subtle tag labels on rows.
- [x] **AC-4:** Library displays the compact Storage Usage summary strip (`N tracks · X MB`, Western digits `0-9`) when tracks exist, updating reactively on audio import and deletion.
- [x] **AC-5:** `MIGRATION_2_3` creates `track_tags` and `track_tag_cross_ref` with unique `normalized_name` index and `ON DELETE CASCADE` foreign keys; deleting a track cleans up its cross-refs automatically.
- [x] **AC-6:** All new UI surfaces use flat Material 3 Monastic Maroon & Saffron tokens (`tonalElevation = 0.dp`, zero gradients/emojis), TalkBack `.selectable`/`.toggleable` semantics on chips, and clean filtered-empty states.
