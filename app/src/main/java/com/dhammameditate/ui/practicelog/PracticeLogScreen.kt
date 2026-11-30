package com.dhammameditate.ui.practicelog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.time.ZoneId
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhammameditate.R
import com.dhammameditate.data.preferences.AppLanguage
import com.dhammameditate.data.repository.PracticeLogFormatting
import com.dhammameditate.playback.TimerValidation
import com.dhammameditate.ui.common.ActiveSessionBanner
import com.dhammameditate.ui.common.LanguageTogglePill
import com.dhammameditate.ui.common.ProvideLocalizedDialogContext
import com.dhammameditate.ui.theme.AlertRed
import com.dhammameditate.ui.theme.CardSurface
import com.dhammameditate.ui.theme.InkPrimary
import com.dhammameditate.ui.theme.InkSecondary
import com.dhammameditate.ui.theme.LightNeutral
import com.dhammameditate.ui.theme.MonasticMaroon
import com.dhammameditate.ui.theme.OutlineNeutral
import com.dhammameditate.ui.theme.PureWhite
import com.dhammameditate.ui.theme.Saffron
import com.dhammameditate.ui.theme.WhiteMuted

@Composable
fun PracticeLogScreen(
    viewModel: PracticeLogViewModel,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenActivePlayback: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val quickMeditateLabel = stringResource(R.string.quick_meditate_title)
    val zoneId = ZoneId.systemDefault()
    var pendingDeleteEntryId by rememberSaveable { mutableStateOf<String?>(null) }
    var showClearAllDialog by rememberSaveable { mutableStateOf(false) }
    val pendingDeleteEntry = pendingDeleteEntryId?.let { id ->
        uiState.entries.firstOrNull { it.id == id }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LightNeutral)
    ) {
        PracticeLogHeader(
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

            if (uiState.entries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyPracticeLogCard()
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showClearAllDialog = true }) {
                        Text(
                            text = stringResource(R.string.practice_log_clear_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = uiState.entries,
                        key = { it.id }
                    ) { entry ->
                        val displayName = PracticeLogFormatting.resolveDisplayName(
                            entry = entry,
                            quickMeditateLabel = quickMeditateLabel
                        )
                        val completedAtText = remember(entry.completedAtEpochMs, zoneId) {
                            PracticeLogFormatting.formatCompletedAt(entry.completedAtEpochMs, zoneId)
                        }
                        val durationText = remember(entry.durationMs) {
                            TimerValidation.formatDuration(entry.durationMs)
                        }
                        PracticeLogEntryCard(
                            displayName = displayName,
                            completedAtText = completedAtText,
                            durationText = durationText,
                            onDeleteClick = { pendingDeleteEntryId = entry.id }
                        )
                    }
                }
            }
        }
    }

    pendingDeleteEntry?.let { entry ->
        val displayName = PracticeLogFormatting.resolveDisplayName(
            entry = entry,
            quickMeditateLabel = quickMeditateLabel
        )
        val completedAtText = remember(entry.completedAtEpochMs, zoneId) {
            PracticeLogFormatting.formatCompletedAt(entry.completedAtEpochMs, zoneId)
        }
        AlertDialog(
            onDismissRequest = { pendingDeleteEntryId = null },
            modifier = Modifier.border(1.dp, OutlineNeutral, RoundedCornerShape(16.dp)),
            containerColor = CardSurface,
            titleContentColor = InkPrimary,
            textContentColor = InkSecondary,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(16.dp),
            title = {
                ProvideLocalizedDialogContext {
                    Text(
                        text = stringResource(R.string.practice_log_delete_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                }
            },
            text = {
                ProvideLocalizedDialogContext {
                    Text(
                        text = stringResource(
                            R.string.practice_log_delete_message,
                            displayName,
                            completedAtText
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            },
            confirmButton = {
                ProvideLocalizedDialogContext {
                    TextButton(
                        onClick = {
                            viewModel.deleteEntry(entry.id)
                            pendingDeleteEntryId = null
                        }
                    ) {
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
                    TextButton(onClick = { pendingDeleteEntryId = null }) {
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

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            modifier = Modifier.border(1.dp, OutlineNeutral, RoundedCornerShape(16.dp)),
            containerColor = CardSurface,
            titleContentColor = InkPrimary,
            textContentColor = InkSecondary,
            tonalElevation = 0.dp,
            shape = RoundedCornerShape(16.dp),
            title = {
                ProvideLocalizedDialogContext {
                    Text(
                        text = stringResource(R.string.practice_log_clear_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = InkPrimary
                    )
                }
            },
            text = {
                ProvideLocalizedDialogContext {
                    Text(
                        text = stringResource(R.string.practice_log_clear_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary
                    )
                }
            },
            confirmButton = {
                ProvideLocalizedDialogContext {
                    TextButton(
                        onClick = {
                            viewModel.clearAll()
                            showClearAllDialog = false
                        }
                    ) {
                        Text(
                            text = stringResource(R.string.practice_log_clear_confirm),
                            style = MaterialTheme.typography.labelLarge,
                            color = AlertRed
                        )
                    }
                }
            },
            dismissButton = {
                ProvideLocalizedDialogContext {
                    TextButton(onClick = { showClearAllDialog = false }) {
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
}

@Composable
private fun PracticeLogHeader(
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
                text = stringResource(R.string.practice_log_title),
                style = MaterialTheme.typography.headlineMedium,
                color = PureWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.practice_log_subtitle),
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
private fun EmptyPracticeLogCard() {
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, OutlineNeutral),
        tonalElevation = 0.dp,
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
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = PureWhite,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.practice_log_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.practice_log_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun PracticeLogEntryCard(
    displayName: String,
    completedAtText: String,
    durationText: String,
    onDeleteClick: () -> Unit
) {
    Surface(
        color = CardSurface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, OutlineNeutral),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = completedAtText,
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = durationText,
                style = MaterialTheme.typography.titleSmall,
                color = MonasticMaroon,
                maxLines = 1
            )
            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.practice_log_delete_cd, displayName),
                    tint = InkSecondary
                )
            }
        }
    }
}
