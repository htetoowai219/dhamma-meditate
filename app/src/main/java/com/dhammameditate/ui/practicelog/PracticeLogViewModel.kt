package com.dhammameditate.ui.practicelog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dhammameditate.data.local.PracticeLogEntity
import com.dhammameditate.data.repository.PracticeLogRepository
import com.dhammameditate.playback.PlaybackClient
import com.dhammameditate.playback.PlaybackSnapshot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PracticeLogUiState(
    val entries: List<PracticeLogEntity> = emptyList(),
    val playback: PlaybackSnapshot = PlaybackSnapshot()
)

class PracticeLogViewModel(
    private val practiceLogRepository: PracticeLogRepository,
    private val playbackClient: PlaybackClient
) : ViewModel() {

    val uiState: StateFlow<PracticeLogUiState> = combine(
        practiceLogRepository.observeEntries(),
        playbackClient.state
    ) { entries, playback ->
        PracticeLogUiState(
            entries = entries,
            playback = playback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PracticeLogUiState()
    )

    fun deleteEntry(id: String) {
        viewModelScope.launch {
            practiceLogRepository.deleteEntry(id)
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            practiceLogRepository.clearAll()
        }
    }

    companion object {
        fun factory(
            practiceLogRepository: PracticeLogRepository,
            playbackClient: PlaybackClient
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return PracticeLogViewModel(
                    practiceLogRepository = practiceLogRepository,
                    playbackClient = playbackClient
                ) as T
            }
        }
    }
}
