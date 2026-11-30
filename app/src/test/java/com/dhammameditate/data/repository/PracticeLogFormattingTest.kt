package com.dhammameditate.data.repository

import com.dhammameditate.data.local.PracticeLogEntity
import com.dhammameditate.data.local.PracticeLogSource
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class PracticeLogFormattingTest {

    @Test
    fun formatCompletedAt_formatsCompactDateAnd24HourTimeInWesternDigits() {
        val zone = ZoneId.of("Asia/Yangon")
        val epochMs = ZonedDateTime.of(2026, 11, 30, 7, 15, 0, 0, zone)
            .toInstant()
            .toEpochMilli()

        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale("my", "MM"))
            assertEquals(
                "Nov 30, 2026 · 07:15",
                PracticeLogFormatting.formatCompletedAt(epochMs, zone)
            )
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun formatCompletedAt_handlesSingleDigitDayAndMidnight() {
        val zone = ZoneId.of("UTC")
        val epochMs = ZonedDateTime.of(2026, 1, 5, 0, 4, 30, 0, zone)
            .toInstant()
            .toEpochMilli()

        assertEquals(
            "Jan 5, 2026 · 00:04",
            PracticeLogFormatting.formatCompletedAt(epochMs, zone)
        )
    }

    @Test
    fun resolveDisplayName_usesLocalizedQuickMeditateLabelForQuickMeditateSource() {
        val entry = PracticeLogEntity(
            id = "log-1",
            sessionName = "",
            sourceType = PracticeLogSource.QUICK_MEDITATE,
            durationMs = 1_200_000L,
            completedAtEpochMs = 1_700_000_000_000L
        )

        assertEquals(
            "Quick Meditate",
            PracticeLogFormatting.resolveDisplayName(entry, "Quick Meditate")
        )
        assertEquals(
            "အမြန်တရားထိုင်ရန်",
            PracticeLogFormatting.resolveDisplayName(entry, "အမြန်တရားထိုင်ရန်")
        )
    }

    @Test
    fun resolveDisplayName_usesSnapshotNameForSavedSessionAndSingleTrack() {
        val savedSession = PracticeLogEntity(
            id = "log-2",
            sessionName = "Morning Metta",
            sourceType = PracticeLogSource.SAVED_SESSION,
            durationMs = 1_800_000L,
            completedAtEpochMs = 1_700_000_000_000L
        )
        val singleTrack = PracticeLogEntity(
            id = "log-3",
            sessionName = "Anapanasati Talk",
            sourceType = PracticeLogSource.SINGLE_TRACK,
            durationMs = 900_000L,
            completedAtEpochMs = 1_700_000_000_000L
        )

        assertEquals(
            "Morning Metta",
            PracticeLogFormatting.resolveDisplayName(savedSession, "Quick Meditate")
        )
        assertEquals(
            "Anapanasati Talk",
            PracticeLogFormatting.resolveDisplayName(singleTrack, "Quick Meditate")
        )
    }

    @Test
    fun resolveDisplayName_fallsBackGracefullyWhenSnapshotNameIsBlank() {
        val blankEntry = PracticeLogEntity(
            id = "log-4",
            sessionName = "   ",
            sourceType = PracticeLogSource.SAVED_SESSION,
            durationMs = 600_000L,
            completedAtEpochMs = 1_700_000_000_000L
        )

        assertEquals(
            "Quick Meditate",
            PracticeLogFormatting.resolveDisplayName(blankEntry, "Quick Meditate")
        )
    }
}
