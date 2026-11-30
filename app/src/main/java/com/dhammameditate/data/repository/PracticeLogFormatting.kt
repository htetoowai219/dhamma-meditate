package com.dhammameditate.data.repository

import com.dhammameditate.data.local.PracticeLogEntity
import com.dhammameditate.data.local.PracticeLogSource
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object PracticeLogFormatting {
    private val completedAtFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm", Locale.US)

    fun formatCompletedAt(
        epochMs: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return Instant.ofEpochMilli(epochMs)
            .atZone(zoneId)
            .format(completedAtFormatter)
    }

    fun resolveDisplayName(
        entry: PracticeLogEntity,
        quickMeditateLabel: String
    ): String {
        if (entry.sourceType == PracticeLogSource.QUICK_MEDITATE) {
            return quickMeditateLabel
        }
        return entry.sessionName.trim().ifEmpty { quickMeditateLabel }
    }
}
