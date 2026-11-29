package com.dhammameditate.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhammameditate.R
import com.dhammameditate.data.local.TrackTagEntity
import com.dhammameditate.data.preferences.AppLanguage
import com.dhammameditate.data.repository.StorageUsageFormatter
import com.dhammameditate.data.repository.TrackFilter
import com.dhammameditate.data.repository.TrackWithTags
import com.dhammameditate.playback.TimerValidation
import com.dhammameditate.ui.common.ActiveSessionBanner
import com.dhammameditate.ui.common.LanguageTogglePill
import com.dhammameditate.ui.common.ProvideLocalizedDialogContext
import com.dhammameditate.ui.common.TrackTagFilterRow
import com.dhammameditate.ui.common.TrackTagPillRow
import com.dhammameditate.ui.common.TrackTagToggleChip
import com.dhammameditate.ui.common.UiText
import com.dhammameditate.ui.common.asString
import com.dhammameditate.ui.theme.AlertRed
import com.dhammameditate.ui.theme.AlertSurface
import com.dhammameditate.ui.theme.CardSurface
import com.dhammameditate.ui.theme.DeepSaffron
import com.dhammameditate.ui.theme.InkPrimary
import com.dhammameditate.ui.theme.InkSecondary
import com.dhammameditate.ui.theme.LightNeutral
import com.dhammameditate.ui.theme.MonasticMaroon
import com.dhammameditate.ui.theme.OutlineNeutral
import com.dhammameditate.ui.theme.PureWhite
import com.dhammameditate.ui.theme.Saffron
import com.dhammameditate.ui.theme.WhiteMuted
import com.dhammameditate.ui.tutorial.TutorialLauncherButton
import com.dhammameditate.ui.tutorial.TutorialTargetId
import com.dhammameditate.ui.tutorial.tutorialTarget

@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenTrack: (String) -> Unit,
    onOpenActivePlayback: () -> Unit,
    onOpenTutorials: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importFiles(uris)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightNeutral)
    ) {
        LibraryHeader(
            currentLanguage = currentLanguage,
            onSelectLanguage = onSelectLanguage,
            onOpenSettings = onOpenSettings
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (uiState.playback.isActive) {
                ActiveSessionBanner(
                    playback = uiState.playback,
                    onClick = onOpenActivePlayback,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)
                )
            }

            if (uiState.importFailures.isNotEmpty()) {
                ImportErrorBanner(
                    failures = uiState.importFailures,
                    onDismiss = viewModel::dismissImportErrors,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                )
            }

            if (uiState.tracksWithTags.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyLibraryCard()
                }
            } else {
                LibraryStorageSummaryStrip(
                    trackCount = uiState.tracksWithTags.size,
                    storageUsageBytes = uiState.storageUsageBytes,
                    onManageTagsClick = viewModel::openManageTags,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
                )

                if (uiState.allTags.isNotEmpty()) {
                    TrackTagFilterRow(
                        allTags = uiState.allTags,
                        activeFilter = uiState.activeFilter,
                        showUntagged = uiState.hasUntaggedTracks,
                        onSelectFilter = viewModel::selectFilter,
                        modifier = Modifier.padding(top = 10.dp)
                    )
                }

                if (uiState.filteredTracks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        FilteredEmptyLibraryCard(
                            isUntaggedFilter = uiState.activeFilter == TrackFilter.Untagged,
                            onShowAll = { viewModel.selectFilter(TrackFilter.All) }
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = uiState.filteredTracks,
                            key = { it.track.id }
                        ) { item ->
                            TrackCard(
                                item = item,
                                isActiveTrack = uiState.playback.isActive &&
                                    uiState.playback.activeTrackId == item.track.id,
                                onClick = { onOpenTrack(item.track.id) },
                                onEditClick = { viewModel.requestEditTrack(item) },
                                onDeleteClick = { viewModel.requestDeleteTrack(item.track) }
                            )
                        }
                    }
                }
            }
        }

        // Anchored flat primary CTA above bottom NavigationBar
        Surface(
            color = LightNeutral,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TutorialLauncherButton(
                    onClick = onOpenTutorials,
                    modifier = Modifier.align(Alignment.End)
                )
                Button(
                    onClick = {
                        documentPickerLauncher.launch(arrayOf("audio/*", "application/ogg"))
                    },
                    enabled = !uiState.isImporting,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Saffron,
                        contentColor = PureWhite,
                        disabledContainerColor = DeepSaffron,
                        disabledContentColor = PureWhite
                    ),
                    elevation = ButtonDefaults.buttonElevation(
                        defaultElevation = 0.dp,
                        pressedElevation = 0.dp,
                        disabledElevation = 0.dp
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .tutorialTarget(TutorialTargetId.LIBRARY_IMPORT_BUTTON)
                ) {
                    if (uiState.isImporting) {
                        CircularProgressIndicator(
                            color = PureWhite,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.library_importing),
                            style = MaterialTheme.typography.labelLarge
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.library_import_button),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    uiState.pendingTrackDeletion?.let { pending ->
        val track = pending.track
        val summary = pending.referenceSummary
        val isTrackInActivePlayback = uiState.playback.isActive &&
            (uiState.playback.activeTrackId == track.id || track.id in uiState.playback.activeTrackIds)

        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteTrack,
            modifier = Modifier.border(1.dp, OutlineNeutral, RoundedCornerShape(16.dp)),
            containerColor = CardSurface,
            titleContentColor = InkPrimary,
            textContentColor = InkSecondary,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(16.dp),
            title = {
                ProvideLocalizedDialogContext {
                    Text(
                        text = stringResource(R.string.library_delete_track_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                }
            },
            text = {
                ProvideLocalizedDialogContext {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.library_delete_track_message, track.title),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                        if (isTrackInActivePlayback) {
                            Text(
                                text = stringResource(R.string.library_delete_track_active_warning),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = AlertRed
                            )
                        }
                        if (summary.isReferenced) {
                            Text(
                                text = stringResource(
                                    if (summary.affectedSessions.size == 1) {
                                        R.string.library_delete_track_used_one
                                    } else {
                                        R.string.library_delete_track_used_other
                                    },
                                    summary.affectedSessions.size.toString()
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = InkPrimary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                summary.affectedSessions.forEach { affected ->
                                    Column {
                                        Text(
                                            text = "• ${affected.sessionName}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = InkPrimary
                                        )
                                        if (affected.willEmptyMainQueue) {
                                            Text(
                                                text = "  ${stringResource(R.string.library_delete_track_empties_main)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AlertRed
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                ProvideLocalizedDialogContext {
                    TextButton(onClick = viewModel::confirmDeleteTrack) {
                        Text(
                            text = stringResource(R.string.common_delete),
                            style = MaterialTheme.typography.labelLarge,
                            color = AlertRed
                        )
                    }
                }
            },
            dismissButton = {
                ProvideLocalizedDialogContext {
                    TextButton(onClick = viewModel::dismissDeleteTrack) {
                        Text(
                            text = stringResource(R.string.common_cancel),
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary
                        )
                    }
                }
            }
        )
    }

    when (val importRename = uiState.importRenameState) {
        ImportRenameState.Hidden -> Unit

        is ImportRenameState.BatchPrompt -> {
            AlertDialog(
                onDismissRequest = viewModel::skipAllImportRenames,
                modifier = Modifier.border(1.dp, OutlineNeutral, RoundedCornerShape(16.dp)),
                containerColor = CardSurface,
                titleContentColor = InkPrimary,
                textContentColor = InkSecondary,
                tonalElevation = 0.dp,
                shape = RoundedCornerShape(16.dp),
                title = {
                    ProvideLocalizedDialogContext {
                        Text(
                            text = stringResource(R.string.rename_batch_prompt_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = InkPrimary
                        )
                    }
                },
                text = {
                    ProvideLocalizedDialogContext {
                        Text(
                            text = stringResource(
                                R.string.rename_batch_prompt_message,
                                importRename.tracks.size.toString()
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                    }
                },
                confirmButton = {
                    ProvideLocalizedDialogContext {
                        TextButton(onClick = viewModel::beginBatchImportRename) {
                            Text(
                                text = stringResource(R.string.rename_batch_confirm),
                                style = MaterialTheme.typography.labelLarge,
                                color = MonasticMaroon
                            )
                        }
                    }
                },
                dismissButton = {
                    ProvideLocalizedDialogContext {
                        TextButton(onClick = viewModel::skipAllImportRenames) {
                            Text(
                                text = stringResource(R.string.rename_batch_skip_all),
                                style = MaterialTheme.typography.labelLarge,
                                color = InkSecondary
                            )
                        }
                    }
                }
            )
        }

        is ImportRenameState.Renaming -> {
            key(importRename.currentTrack.id) {
                TrackRenameDialog(
                    title = if (importRename.isBatch) {
                        stringResource(
                            R.string.rename_step_title,
                            importRename.stepNumber.toString(),
                            importRename.totalCount.toString()
                        )
                    } else {
                        stringResource(R.string.rename_single_import_title)
                    },
                    durationMs = importRename.currentTrack.durationMs,
                    draftTitle = importRename.draftTitle,
                    showBlankError = importRename.showBlankError,
                    canSave = importRename.canSave,
                    confirmLabel = if (importRename.isBatch && !importRename.isLastStep) {
                        stringResource(R.string.rename_save_and_next)
                    } else {
                        stringResource(R.string.common_save)
                    },
                    secondaryLabel = if (importRename.isBatch) {
                        stringResource(R.string.rename_skip)
                    } else {
                        stringResource(R.string.rename_keep_default)
                    },
                    tertiaryLabel = if (importRename.isBatch) {
                        stringResource(R.string.rename_skip_remaining)
                    } else {
                        null
                    },
                    imeAction = if (importRename.isBatch && !importRename.isLastStep) {
                        ImeAction.Next
                    } else {
                        ImeAction.Done
                    },
                    onDraftTitleChange = viewModel::onImportRenameDraftChanged,
                    onConfirm = viewModel::confirmCurrentImportRename,
                    onSecondary = if (importRename.isBatch) {
                        viewModel::skipCurrentImportRename
                    } else {
                        viewModel::skipAllImportRenames
                    },
                    onTertiary = if (importRename.isBatch) {
                        viewModel::skipAllImportRenames
                    } else {
                        null
                    },
                    onDismiss = viewModel::skipAllImportRenames
                )
            }
        }
    }

    uiState.pendingTrackEdit?.let { pending ->
        EditTrackDialog(
            state = pending,
            allTags = uiState.allTags,
            onDraftTitleChange = viewModel::onEditTrackTitleChanged,
            onToggleTag = viewModel::toggleEditTrackTag,
            onNewTagInputChange = viewModel::onEditTrackNewTagInputChanged,
            onAddNewTag = viewModel::addInlineTagInEditTrack,
            onConfirm = viewModel::confirmEditTrack,
            onDismiss = viewModel::dismissEditTrack
        )
    }

    if (uiState.manageTagsState.isOpen) {
        ManageTagsDialog(
            state = uiState.manageTagsState,
            allTags = uiState.allTags,
            trackCountsByTagId = uiState.trackCountsByTagId,
            onNewTagInputChange = viewModel::onManageTagsNewInputChanged,
            onCreateTag = viewModel::createTagInManageDialog,
            onStartRenameTag = viewModel::startRenameTag,
            onRenameTagDraftChange = viewModel::onRenameTagDraftChanged,
            onConfirmRenameTag = viewModel::confirmRenameTag,
            onCancelRenameTag = viewModel::cancelRenameTag,
            onRequestDeleteTag = viewModel::requestDeleteTag,
            onCancelDeleteTag = viewModel::cancelDeleteTag,
            onConfirmDeleteTag = viewModel::confirmDeleteTag,
            onDismiss = viewModel::dismissManageTags
        )
    }
}

@Composable
private fun LibraryStorageSummaryStrip(
    trackCount: Int,
    storageUsageBytes: Long,
    onManageTagsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formattedSize = StorageUsageFormatter.formatBytes(storageUsageBytes)
    val summaryText = if (trackCount == 1) {
        stringResource(R.string.library_storage_summary_one, formattedSize)
    } else {
        stringResource(R.string.library_storage_summary_other, trackCount.toString(), formattedSize)
    }

    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OutlineNeutral),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = InkSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            TextButton(
                onClick = onManageTagsClick,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.library_manage_tags_button),
                    style = MaterialTheme.typography.labelMedium,
                    color = MonasticMaroon
                )
            }
        }
    }
}

@Composable
private fun FilteredEmptyLibraryCard(
    isUntaggedFilter: Boolean,
    onShowAll: () -> Unit
) {
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, OutlineNeutral),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(
                    if (isUntaggedFilter) {
                        R.string.library_filtered_empty_untagged_title
                    } else {
                        R.string.library_filtered_empty_title
                    }
                ),
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onShowAll,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OutlineNeutral),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MonasticMaroon)
            ) {
                Text(
                    text = stringResource(R.string.library_filtered_empty_show_all),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MonasticMaroon)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.library_header_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = WhiteMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        LanguageTogglePill(
            currentLanguage = currentLanguage,
            onSelectLanguage = onSelectLanguage
        )
        Spacer(modifier = Modifier.width(4.dp))
        IconButton(onClick = onOpenSettings) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = stringResource(R.string.settings_open_cd),
                tint = PureWhite
            )
        }
    }
}

@Composable
private fun ImportErrorBanner(
    failures: List<ImportFailureItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AlertSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, AlertRed),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 6.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (failures.size == 1) {
                        stringResource(R.string.library_import_error_title_one)
                    } else {
                        stringResource(R.string.library_import_error_title_other, failures.size.toString())
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = AlertRed
                )
                Spacer(modifier = Modifier.height(4.dp))
                failures.forEach { failure ->
                    Text(
                        text = "${failure.fileName.asString()}: ${failure.reason.asString()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AlertRed
                    )
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.library_dismiss_import_error_cd),
                    tint = AlertRed,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard() {
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, OutlineNeutral),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Saffron),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.LibraryMusic,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.library_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.library_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditTrackDialog(
    state: PendingTrackEdit,
    allTags: List<TrackTagEntity>,
    onDraftTitleChange: (String) -> Unit,
    onToggleTag: (String) -> Unit,
    onNewTagInputChange: (String) -> Unit,
    onAddNewTag: () -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ProvideLocalizedDialogContext {
            Surface(
                color = CardSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, OutlineNeutral),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp)
                ) {
                    Text(
                        text = stringResource(R.string.edit_track_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = TimerValidation.formatDuration(state.track.durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = state.draftTitle,
                        onValueChange = onDraftTitleChange,
                        label = { Text(text = stringResource(R.string.rename_field_label)) },
                        singleLine = true,
                        isError = state.showBlankTitleError,
                        supportingText = if (state.showBlankTitleError) {
                            {
                                Text(
                                    text = stringResource(R.string.rename_blank_error),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AlertRed
                                )
                            }
                        } else {
                            null
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { onConfirm() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MonasticMaroon,
                            unfocusedBorderColor = OutlineNeutral,
                            errorBorderColor = AlertRed,
                            focusedLabelColor = MonasticMaroon,
                            unfocusedLabelColor = InkSecondary,
                            errorLabelColor = AlertRed,
                            cursorColor = MonasticMaroon
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(R.string.edit_track_tags_section),
                        style = MaterialTheme.typography.labelLarge,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (allTags.isEmpty()) {
                        Text(
                            text = stringResource(R.string.edit_track_tags_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            allTags.forEach { tag ->
                                TrackTagToggleChip(
                                    label = tag.name,
                                    selected = tag.id in state.selectedTagIds,
                                    onToggle = { onToggleTag(tag.id) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = state.newTagInput,
                            onValueChange = onNewTagInputChange,
                            label = { Text(text = stringResource(R.string.edit_track_new_tag_label)) },
                            singleLine = true,
                            isError = state.newTagError != null,
                            supportingText = state.newTagError?.let { error ->
                                {
                                    Text(
                                        text = error.asString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AlertRed
                                    )
                                }
                            },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onAddNewTag() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MonasticMaroon,
                                unfocusedBorderColor = OutlineNeutral,
                                errorBorderColor = AlertRed,
                                focusedLabelColor = MonasticMaroon,
                                unfocusedLabelColor = InkSecondary,
                                errorLabelColor = AlertRed,
                                cursorColor = MonasticMaroon
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onAddNewTag,
                            enabled = state.newTagInput.isNotBlank() && !state.isCreatingTag,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (state.newTagInput.isNotBlank() && !state.isCreatingTag) MonasticMaroon else OutlineNeutral
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MonasticMaroon,
                                disabledContentColor = InkSecondary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.edit_track_add_tag_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = stringResource(R.string.common_cancel),
                                style = MaterialTheme.typography.labelLarge,
                                color = InkSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        TextButton(
                            onClick = onConfirm,
                            enabled = state.canSave
                        ) {
                            Text(
                                text = stringResource(R.string.common_save),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (state.canSave) MonasticMaroon else InkSecondary.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageTagsDialog(
    state: ManageTagsDialogState,
    allTags: List<TrackTagEntity>,
    trackCountsByTagId: Map<String, Int>,
    onNewTagInputChange: (String) -> Unit,
    onCreateTag: () -> Unit,
    onStartRenameTag: (TrackTagEntity) -> Unit,
    onRenameTagDraftChange: (String) -> Unit,
    onConfirmRenameTag: () -> Unit,
    onCancelRenameTag: () -> Unit,
    onRequestDeleteTag: (String) -> Unit,
    onCancelDeleteTag: () -> Unit,
    onConfirmDeleteTag: (String) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ProvideLocalizedDialogContext {
            Surface(
                color = CardSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, OutlineNeutral),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        text = stringResource(R.string.manage_tags_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = state.newTagInput,
                            onValueChange = onNewTagInputChange,
                            label = { Text(text = stringResource(R.string.edit_track_new_tag_label)) },
                            singleLine = true,
                            isError = state.newTagError != null,
                            supportingText = state.newTagError?.let { error ->
                                {
                                    Text(
                                        text = error.asString(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AlertRed
                                    )
                                }
                            },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { onCreateTag() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MonasticMaroon,
                                unfocusedBorderColor = OutlineNeutral,
                                errorBorderColor = AlertRed,
                                focusedLabelColor = MonasticMaroon,
                                unfocusedLabelColor = InkSecondary,
                                errorLabelColor = AlertRed,
                                cursorColor = MonasticMaroon
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onCreateTag,
                            enabled = state.newTagInput.isNotBlank() && !state.isCreatingTag,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                1.dp,
                                if (state.newTagInput.isNotBlank() && !state.isCreatingTag) MonasticMaroon else OutlineNeutral
                            ),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MonasticMaroon,
                                disabledContentColor = InkSecondary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.edit_track_add_tag_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = OutlineNeutral)

                    if (allTags.isEmpty()) {
                        Text(
                            text = stringResource(R.string.manage_tags_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            modifier = Modifier.padding(vertical = 18.dp)
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 280.dp),
                            contentPadding = PaddingValues(vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(
                                items = allTags,
                                key = { it.id }
                            ) { tag ->
                                val count = trackCountsByTagId[tag.id] ?: 0
                                val isEditing = state.editingTagId == tag.id
                                val isConfirmingDelete = state.pendingDeleteTagId == tag.id

                                ManageTagRow(
                                    tag = tag,
                                    trackCount = count,
                                    isEditing = isEditing,
                                    editingDraft = if (isEditing) state.editingTagDraft else "",
                                    editingError = if (isEditing) state.editingTagError else null,
                                    isConfirmingDelete = isConfirmingDelete,
                                    onStartRename = { onStartRenameTag(tag) },
                                    onRenameDraftChange = onRenameTagDraftChange,
                                    onConfirmRename = onConfirmRenameTag,
                                    onCancelRename = onCancelRenameTag,
                                    onRequestDelete = { onRequestDeleteTag(tag.id) },
                                    onCancelDelete = onCancelDeleteTag,
                                    onConfirmDelete = { onConfirmDeleteTag(tag.id) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onDismiss) {
                            Text(
                                text = stringResource(R.string.manage_tags_close_button),
                                style = MaterialTheme.typography.labelLarge,
                                color = MonasticMaroon
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManageTagRow(
    tag: TrackTagEntity,
    trackCount: Int,
    isEditing: Boolean,
    editingDraft: String,
    editingError: UiText?,
    isConfirmingDelete: Boolean,
    onStartRename: () -> Unit,
    onRenameDraftChange: (String) -> Unit,
    onConfirmRename: () -> Unit,
    onCancelRename: () -> Unit,
    onRequestDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        if (isEditing) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = editingDraft,
                    onValueChange = onRenameDraftChange,
                    singleLine = true,
                    isError = editingError != null,
                    supportingText = editingError?.let { error ->
                        {
                            Text(
                                text = error.asString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = AlertRed
                            )
                        }
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { onConfirmRename() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MonasticMaroon,
                        unfocusedBorderColor = OutlineNeutral,
                        errorBorderColor = AlertRed,
                        cursorColor = MonasticMaroon
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onConfirmRename) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = stringResource(R.string.common_save),
                        tint = MonasticMaroon,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onCancelRename) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.common_cancel),
                        tint = InkSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tag.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (trackCount == 1) {
                            stringResource(R.string.manage_tags_track_count_one)
                        } else {
                            stringResource(R.string.manage_tags_track_count_other, trackCount.toString())
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                IconButton(onClick = onStartRename) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.manage_tags_rename_cd, tag.name),
                        tint = InkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onRequestDelete) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.manage_tags_delete_cd, tag.name),
                        tint = InkSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (isConfirmingDelete) {
            Surface(
                color = AlertSurface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AlertRed),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.manage_tags_delete_warning, tag.name),
                        style = MaterialTheme.typography.bodySmall,
                        color = AlertRed
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = onCancelDelete) {
                            Text(
                                text = stringResource(R.string.common_cancel),
                                style = MaterialTheme.typography.labelMedium,
                                color = InkSecondary
                            )
                        }
                        TextButton(onClick = onConfirmDelete) {
                            Text(
                                text = stringResource(R.string.common_delete),
                                style = MaterialTheme.typography.labelMedium,
                                color = AlertRed
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackRenameDialog(
    title: String,
    durationMs: Long,
    draftTitle: String,
    showBlankError: Boolean,
    canSave: Boolean,
    confirmLabel: String,
    secondaryLabel: String,
    tertiaryLabel: String?,
    imeAction: ImeAction,
    onDraftTitleChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onSecondary: () -> Unit,
    onTertiary: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        ProvideLocalizedDialogContext {
            Surface(
                color = CardSurface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, OutlineNeutral),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = TimerValidation.formatDuration(durationMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = onDraftTitleChange,
                        label = { Text(text = stringResource(R.string.rename_field_label)) },
                        singleLine = true,
                        isError = showBlankError,
                        supportingText = if (showBlankError) {
                            {
                                Text(
                                    text = stringResource(R.string.rename_blank_error),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AlertRed
                                )
                            }
                        } else {
                            null
                        },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                        keyboardOptions = KeyboardOptions(imeAction = imeAction),
                        keyboardActions = KeyboardActions(
                            onDone = { onConfirm() },
                            onNext = { onConfirm() }
                        ),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MonasticMaroon,
                            unfocusedBorderColor = OutlineNeutral,
                            errorBorderColor = AlertRed,
                            focusedLabelColor = MonasticMaroon,
                            unfocusedLabelColor = InkSecondary,
                            errorLabelColor = AlertRed,
                            cursorColor = MonasticMaroon
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(onClick = onSecondary) {
                            Text(
                                text = secondaryLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = InkSecondary
                            )
                        }
                        TextButton(
                            onClick = onConfirm,
                            enabled = canSave
                        ) {
                            Text(
                                text = confirmLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (canSave) MonasticMaroon else InkSecondary.copy(alpha = 0.45f)
                            )
                        }
                    }
                    if (tertiaryLabel != null && onTertiary != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            TextButton(onClick = onTertiary) {
                                Text(
                                    text = tertiaryLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = InkSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackCard(
    item: TrackWithTags,
    isActiveTrack: Boolean,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val track = item.track
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (isActiveTrack) MonasticMaroon else OutlineNeutral),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Saffron),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.GraphicEq,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = TimerValidation.formatDuration(track.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                if (item.tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TrackTagPillRow(tags = item.tags)
                }
            }
            IconButton(onClick = onEditClick) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = stringResource(R.string.library_edit_track_cd, track.title),
                    tint = InkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.library_delete_cd, track.title),
                    tint = InkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = stringResource(R.string.library_open_cd, track.title),
                tint = InkSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
