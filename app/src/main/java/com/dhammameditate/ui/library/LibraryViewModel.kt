package com.dhammameditate.ui.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dhammameditate.R
import com.dhammameditate.data.importer.AudioFileImporter
import com.dhammameditate.data.importer.ImportResult
import com.dhammameditate.data.local.TrackEntity
import com.dhammameditate.data.local.TrackTagEntity
import com.dhammameditate.data.repository.SessionRepository
import com.dhammameditate.data.repository.TagCreateResult
import com.dhammameditate.data.repository.TagRenameResult
import com.dhammameditate.data.repository.TrackFilter
import com.dhammameditate.data.repository.TrackReferenceSummary
import com.dhammameditate.data.repository.TrackRepository
import com.dhammameditate.data.repository.TrackTagging
import com.dhammameditate.data.repository.TrackWithTags
import com.dhammameditate.playback.PlaybackClient
import com.dhammameditate.playback.PlaybackSnapshot
import com.dhammameditate.ui.common.UiText
import com.dhammameditate.ui.common.toUiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportFailureItem(
    val fileName: UiText,
    val reason: UiText
)

data class PendingTrackDeletion(
    val track: TrackEntity,
    val referenceSummary: TrackReferenceSummary
)

data class PendingTrackEdit(
    val track: TrackEntity,
    val draftTitle: String,
    val selectedTagIds: Set<String>,
    val newTagInput: String = "",
    val showBlankTitleError: Boolean = false,
    val newTagError: UiText? = null,
    val isCreatingTag: Boolean = false
) {
    val trimmedTitle: String?
        get() = TrackTitleValidation.normalize(draftTitle)

    val canSave: Boolean
        get() = trimmedTitle != null && !isCreatingTag
}

data class ManageTagsDialogState(
    val isOpen: Boolean = false,
    val newTagInput: String = "",
    val newTagError: UiText? = null,
    val isCreatingTag: Boolean = false,
    val editingTagId: String? = null,
    val editingTagDraft: String = "",
    val editingTagError: UiText? = null,
    val pendingDeleteTagId: String? = null
)

data class LibraryUiState(
    val tracksWithTags: List<TrackWithTags> = emptyList(),
    val filteredTracks: List<TrackWithTags> = emptyList(),
    val allTags: List<TrackTagEntity> = emptyList(),
    val trackCountsByTagId: Map<String, Int> = emptyMap(),
    val activeFilter: TrackFilter = TrackFilter.All,
    val hasUntaggedTracks: Boolean = false,
    val storageUsageBytes: Long = 0L,
    val isImporting: Boolean = false,
    val importFailures: List<ImportFailureItem> = emptyList(),
    val pendingTrackDeletion: PendingTrackDeletion? = null,
    val pendingTrackEdit: PendingTrackEdit? = null,
    val manageTagsState: ManageTagsDialogState = ManageTagsDialogState(),
    val importRenameState: ImportRenameState = ImportRenameState.Hidden,
    val playback: PlaybackSnapshot = PlaybackSnapshot()
)

private data class LibraryDataState(
    val tracksWithTags: List<TrackWithTags>,
    val filteredTracks: List<TrackWithTags>,
    val allTags: List<TrackTagEntity>,
    val trackCountsByTagId: Map<String, Int>,
    val hasUntaggedTracks: Boolean,
    val storageUsageBytes: Long,
    val activeFilter: TrackFilter
)

private data class LibraryModalState(
    val pendingTrackDeletion: PendingTrackDeletion? = null,
    val pendingTrackEdit: PendingTrackEdit? = null,
    val manageTagsState: ManageTagsDialogState = ManageTagsDialogState(),
    val importRenameState: ImportRenameState = ImportRenameState.Hidden
)

class LibraryViewModel(
    private val trackRepository: TrackRepository,
    private val sessionRepository: SessionRepository,
    private val audioFileImporter: AudioFileImporter,
    private val playbackClient: PlaybackClient
) : ViewModel() {

    private val activeFilter = MutableStateFlow<TrackFilter>(TrackFilter.All)
    private val isImporting = MutableStateFlow(false)
    private val importFailures = MutableStateFlow<List<ImportFailureItem>>(emptyList())
    private val pendingTrackDeletion = MutableStateFlow<PendingTrackDeletion?>(null)
    private val pendingTrackEdit = MutableStateFlow<PendingTrackEdit?>(null)
    private val manageTagsState = MutableStateFlow(ManageTagsDialogState())
    private val importRenameState = MutableStateFlow<ImportRenameState>(ImportRenameState.Hidden)

    private val dataState = combine(
        trackRepository.observeTracksWithTags(),
        trackRepository.observeAllTags(),
        trackRepository.observeStorageUsageBytes(),
        activeFilter
    ) { tracksWithTags, allTags, storageUsageBytes, filter ->
        val resolvedFilter = TrackTagging.resolveActiveFilter(filter, allTags)
        if (resolvedFilter != filter) {
            activeFilter.value = resolvedFilter
        }
        LibraryDataState(
            tracksWithTags = tracksWithTags,
            filteredTracks = TrackTagging.filterTracks(tracksWithTags, resolvedFilter),
            allTags = allTags,
            trackCountsByTagId = TrackTagging.countTracksByTagId(tracksWithTags),
            hasUntaggedTracks = TrackTagging.hasUntaggedTracks(tracksWithTags),
            storageUsageBytes = storageUsageBytes,
            activeFilter = resolvedFilter
        )
    }

    private val modalState = combine(
        pendingTrackDeletion,
        pendingTrackEdit,
        manageTagsState,
        importRenameState
    ) { deletion, edit, manageTags, importRename ->
        LibraryModalState(
            pendingTrackDeletion = deletion,
            pendingTrackEdit = edit,
            manageTagsState = manageTags,
            importRenameState = importRename
        )
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        dataState,
        isImporting,
        importFailures,
        modalState,
        playbackClient.state
    ) { data, importing, failures, modals, playback ->
        LibraryUiState(
            tracksWithTags = data.tracksWithTags,
            filteredTracks = data.filteredTracks,
            allTags = data.allTags,
            trackCountsByTagId = data.trackCountsByTagId,
            activeFilter = data.activeFilter,
            hasUntaggedTracks = data.hasUntaggedTracks,
            storageUsageBytes = data.storageUsageBytes,
            isImporting = importing,
            importFailures = failures,
            pendingTrackDeletion = modals.pendingTrackDeletion,
            pendingTrackEdit = modals.pendingTrackEdit,
            manageTagsState = modals.manageTagsState,
            importRenameState = modals.importRenameState,
            playback = playback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LibraryUiState()
    )

    fun selectFilter(filter: TrackFilter) {
        activeFilter.value = filter
    }

    fun importFiles(uris: List<Uri>) {
        if (uris.isEmpty() || isImporting.value) return
        viewModelScope.launch {
            isImporting.value = true
            importFailures.value = emptyList()
            pendingTrackDeletion.value = null
            pendingTrackEdit.value = null
            manageTagsState.value = ManageTagsDialogState()
            importRenameState.value = ImportRenameState.Hidden
            try {
                val results = audioFileImporter.importUris(uris)
                val succeededTracks = mutableListOf<TrackEntity>()
                val failures = mutableListOf<ImportFailureItem>()
                results.forEach { result ->
                    when (result) {
                        is ImportResult.Success -> succeededTracks.add(result.track)
                        is ImportResult.Failure -> failures.add(
                            ImportFailureItem(
                                fileName = result.displayName?.let { UiText.Dynamic(it) }
                                    ?: UiText.Resource(R.string.import_fallback_file_name),
                                reason = result.reason.toUiText()
                            )
                        )
                    }
                }
                importFailures.value = failures
                importRenameState.value = ImportRenameFlow.fromImportedTracks(succeededTracks)
            } finally {
                isImporting.value = false
            }
        }
    }

    fun dismissImportErrors() {
        importFailures.value = emptyList()
    }

    fun beginBatchImportRename() {
        importRenameState.update { ImportRenameFlow.beginBatchRenaming(it) }
    }

    fun onImportRenameDraftChanged(newTitle: String) {
        importRenameState.update { ImportRenameFlow.updateDraftTitle(it, newTitle) }
    }

    fun confirmCurrentImportRename() {
        val current = importRenameState.value as? ImportRenameState.Renaming ?: return
        val trimmed = current.trimmedTitle
        if (trimmed == null) {
            importRenameState.value = ImportRenameFlow.revealBlankErrorIfInvalid(current)
            return
        }
        val track = current.currentTrack
        importRenameState.value = ImportRenameFlow.advance(current)
        if (trimmed != track.title) {
            viewModelScope.launch {
                val persisted = trackRepository.renameTrack(track.id, trimmed)
                if (persisted != null) {
                    playbackClient.notifyTrackRenamed(track.id, persisted)
                }
            }
        }
    }

    fun skipCurrentImportRename() {
        importRenameState.update { ImportRenameFlow.advance(it) }
    }

    fun skipAllImportRenames() {
        importRenameState.value = ImportRenameFlow.skipAll()
    }

    fun requestEditTrack(item: TrackWithTags) {
        pendingTrackDeletion.value = null
        manageTagsState.value = ManageTagsDialogState()
        importRenameState.value = ImportRenameState.Hidden
        pendingTrackEdit.value = PendingTrackEdit(
            track = item.track,
            draftTitle = item.track.title,
            selectedTagIds = item.tags.map { it.id }.toSet()
        )
    }

    fun onEditTrackTitleChanged(newTitle: String) {
        pendingTrackEdit.update { current ->
            current?.copy(
                draftTitle = newTitle,
                showBlankTitleError = TrackTitleValidation.normalize(newTitle) == null
            )
        }
    }

    fun toggleEditTrackTag(tagId: String) {
        pendingTrackEdit.update { current ->
            current ?: return@update null
            val nextTags = if (tagId in current.selectedTagIds) {
                current.selectedTagIds - tagId
            } else {
                current.selectedTagIds + tagId
            }
            current.copy(selectedTagIds = nextTags)
        }
    }

    fun onEditTrackNewTagInputChanged(input: String) {
        val capped = TrackTagging.truncateTagInput(input)
        pendingTrackEdit.update { current ->
            current?.copy(
                newTagInput = capped,
                newTagError = null
            )
        }
    }

    fun addInlineTagInEditTrack() {
        val current = pendingTrackEdit.value ?: return
        if (current.isCreatingTag) return
        val rawName = current.newTagInput
        pendingTrackEdit.update { it?.copy(isCreatingTag = true, newTagError = null) }
        viewModelScope.launch {
            try {
                when (val result = trackRepository.createTag(rawName)) {
                    is TagCreateResult.Created -> {
                        pendingTrackEdit.update { state ->
                            state?.copy(
                                selectedTagIds = state.selectedTagIds + result.tag.id,
                                newTagInput = "",
                                newTagError = null,
                                isCreatingTag = false
                            )
                        }
                    }
                    is TagCreateResult.AlreadyExists -> {
                        pendingTrackEdit.update { state ->
                            state?.copy(
                                selectedTagIds = state.selectedTagIds + result.tag.id,
                                newTagInput = "",
                                newTagError = null,
                                isCreatingTag = false
                            )
                        }
                    }
                    TagCreateResult.InvalidName -> {
                        pendingTrackEdit.update { state ->
                            state?.copy(
                                newTagError = UiText.Resource(R.string.manage_tags_error_blank),
                                isCreatingTag = false
                            )
                        }
                    }
                }
            } finally {
                pendingTrackEdit.update { state ->
                    if (state?.isCreatingTag == true) state.copy(isCreatingTag = false) else state
                }
            }
        }
    }

    fun dismissEditTrack() {
        pendingTrackEdit.value = null
    }

    fun confirmEditTrack() {
        val pending = pendingTrackEdit.value ?: return
        if (pending.isCreatingTag) return
        val trimmed = pending.trimmedTitle
        if (trimmed == null) {
            pendingTrackEdit.value = pending.copy(showBlankTitleError = true)
            return
        }
        pendingTrackEdit.value = null
        viewModelScope.launch {
            val persistedTitle = trackRepository.updateTrackDetails(
                trackId = pending.track.id,
                rawTitle = trimmed,
                tagIds = pending.selectedTagIds
            )
            if (persistedTitle != null && persistedTitle != pending.track.title) {
                playbackClient.notifyTrackRenamed(pending.track.id, persistedTitle)
            }
        }
    }

    fun openManageTags() {
        pendingTrackDeletion.value = null
        pendingTrackEdit.value = null
        importRenameState.value = ImportRenameState.Hidden
        manageTagsState.value = ManageTagsDialogState(isOpen = true)
    }

    fun dismissManageTags() {
        manageTagsState.value = ManageTagsDialogState()
    }

    fun onManageTagsNewInputChanged(input: String) {
        val capped = TrackTagging.truncateTagInput(input)
        manageTagsState.update { state ->
            state.copy(
                newTagInput = capped,
                newTagError = null
            )
        }
    }

    fun createTagInManageDialog() {
        val current = manageTagsState.value
        if (current.isCreatingTag) return
        val rawName = current.newTagInput
        manageTagsState.update { it.copy(isCreatingTag = true, newTagError = null) }
        viewModelScope.launch {
            try {
                when (trackRepository.createTag(rawName)) {
                    is TagCreateResult.Created -> {
                        manageTagsState.update { state ->
                            state.copy(
                                newTagInput = "",
                                newTagError = null,
                                isCreatingTag = false
                            )
                        }
                    }
                    is TagCreateResult.AlreadyExists -> {
                        manageTagsState.update { state ->
                            state.copy(
                                newTagError = UiText.Resource(R.string.manage_tags_error_duplicate),
                                isCreatingTag = false
                            )
                        }
                    }
                    TagCreateResult.InvalidName -> {
                        manageTagsState.update { state ->
                            state.copy(
                                newTagError = UiText.Resource(R.string.manage_tags_error_blank),
                                isCreatingTag = false
                            )
                        }
                    }
                }
            } finally {
                manageTagsState.update { state ->
                    if (state.isCreatingTag) state.copy(isCreatingTag = false) else state
                }
            }
        }
    }

    fun startRenameTag(tag: TrackTagEntity) {
        manageTagsState.update { state ->
            state.copy(
                editingTagId = tag.id,
                editingTagDraft = tag.name,
                editingTagError = null,
                pendingDeleteTagId = null
            )
        }
    }

    fun onRenameTagDraftChanged(draft: String) {
        val capped = TrackTagging.truncateTagInput(draft)
        manageTagsState.update { state ->
            state.copy(
                editingTagDraft = capped,
                editingTagError = null
            )
        }
    }

    fun cancelRenameTag() {
        manageTagsState.update { state ->
            state.copy(
                editingTagId = null,
                editingTagDraft = "",
                editingTagError = null
            )
        }
    }

    fun confirmRenameTag() {
        val current = manageTagsState.value
        val tagId = current.editingTagId ?: return
        viewModelScope.launch {
            when (trackRepository.renameTag(tagId, current.editingTagDraft)) {
                is TagRenameResult.Renamed,
                TagRenameResult.NotFound -> {
                    manageTagsState.update { state ->
                        state.copy(
                            editingTagId = null,
                            editingTagDraft = "",
                            editingTagError = null
                        )
                    }
                }
                TagRenameResult.InvalidName -> {
                    manageTagsState.update { state ->
                        state.copy(
                            editingTagError = UiText.Resource(R.string.manage_tags_error_blank)
                        )
                    }
                }
                TagRenameResult.DuplicateName -> {
                    manageTagsState.update { state ->
                        state.copy(
                            editingTagError = UiText.Resource(R.string.manage_tags_error_duplicate)
                        )
                    }
                }
            }
        }
    }

    fun requestDeleteTag(tagId: String) {
        manageTagsState.update { state ->
            state.copy(
                pendingDeleteTagId = tagId,
                editingTagId = null,
                editingTagDraft = "",
                editingTagError = null
            )
        }
    }

    fun cancelDeleteTag() {
        manageTagsState.update { state ->
            state.copy(pendingDeleteTagId = null)
        }
    }

    fun confirmDeleteTag(tagId: String) {
        manageTagsState.update { state ->
            state.copy(
                pendingDeleteTagId = if (state.pendingDeleteTagId == tagId) null else state.pendingDeleteTagId
            )
        }
        viewModelScope.launch {
            trackRepository.deleteTag(tagId)
        }
    }

    fun requestDeleteTrack(track: TrackEntity) {
        pendingTrackEdit.value = null
        manageTagsState.value = ManageTagsDialogState()
        importRenameState.value = ImportRenameState.Hidden
        viewModelScope.launch {
            val summary = sessionRepository.getTrackReferenceSummary(track.id)
            pendingTrackDeletion.value = PendingTrackDeletion(
                track = track,
                referenceSummary = summary
            )
        }
    }

    fun dismissDeleteTrack() {
        pendingTrackDeletion.value = null
    }

    fun confirmDeleteTrack() {
        val pending = pendingTrackDeletion.value ?: return
        pendingTrackDeletion.value = null
        viewModelScope.launch {
            playbackClient.stopIfActiveTrackAndWait(pending.track.id)
            sessionRepository.deleteTrackSafely(pending.track)
        }
    }

    companion object {
        fun factory(
            trackRepository: TrackRepository,
            sessionRepository: SessionRepository,
            audioFileImporter: AudioFileImporter,
            playbackClient: PlaybackClient
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LibraryViewModel(
                    trackRepository = trackRepository,
                    sessionRepository = sessionRepository,
                    audioFileImporter = audioFileImporter,
                    playbackClient = playbackClient
                ) as T
            }
        }
    }
}
