package com.dhammameditate.widget

import com.dhammameditate.data.repository.SessionWithQueues
import java.util.Locale

sealed interface QuickStartWidgetState {
    data class Configured(
        val sessionId: String,
        val title: String,
        val targetDurationMs: Long
    ) : QuickStartWidgetState

    data object SessionRemoved : QuickStartWidgetState

    data object Unconfigured : QuickStartWidgetState
}

object QuickStartWidgetModel {
    fun resolve(
        storedSessionId: String?,
        session: SessionWithQueues?
    ): QuickStartWidgetState {
        if (storedSessionId.isNullOrBlank()) {
            return QuickStartWidgetState.Unconfigured
        }
        if (session == null || !session.isPlayable) {
            return QuickStartWidgetState.SessionRemoved
        }
        return QuickStartWidgetState.Configured(
            sessionId = session.id,
            title = session.name,
            targetDurationMs = session.targetDurationMs
        )
    }

    /**
     * Formats target duration compactly using Western digits (0-9) for the 2x1 widget.
     * Examples: "30s", "5m 30s", "45 min", "1h", "1h 15m".
     */
    fun formatCompactDurationMs(durationMs: Long): String {
        val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
        if (totalSeconds < 60L) {
            return String.format(Locale.US, "%ds", totalSeconds)
        }
        val totalMinutes = totalSeconds / 60L
        val remainingSeconds = totalSeconds % 60L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours > 0L && minutes == 0L -> String.format(Locale.US, "%dh", hours)
            hours > 0L -> String.format(Locale.US, "%dh %dm", hours, minutes)
            remainingSeconds == 0L -> String.format(Locale.US, "%d min", minutes)
            else -> String.format(Locale.US, "%dm %ds", minutes, remainingSeconds)
        }
    }
}
