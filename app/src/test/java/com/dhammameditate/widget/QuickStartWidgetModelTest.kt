package com.dhammameditate.widget

import com.dhammameditate.data.local.QueueZone
import com.dhammameditate.data.local.SessionEntity
import com.dhammameditate.data.local.TrackEntity
import com.dhammameditate.data.repository.QueueTrackItem
import com.dhammameditate.data.repository.SessionWithQueues
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class QuickStartWidgetModelTest {

    private fun sampleTrack(durationMs: Long = 60 * 60_000L): TrackEntity = TrackEntity(
        id = "track-1",
        title = "Morning Talk",
        localFileName = "track-1.mp3",
        mimeType = "audio/mpeg",
        durationMs = durationMs,
        createdAtEpochMs = 1L
    )

    private fun sampleSession(
        id: String = "session-1",
        name: String = "Morning Sit",
        targetDurationMs: Long = 45 * 60_000L,
        mainTrackDurationMs: Long = 60 * 60_000L,
        includeMainTrack: Boolean = true
    ): SessionWithQueues {
        val mainItems = if (includeMainTrack) {
            listOf(
                QueueTrackItem(
                    entryId = "entry-1",
                    zone = QueueZone.MAIN,
                    position = 0,
                    track = sampleTrack(mainTrackDurationMs)
                )
            )
        } else {
            emptyList()
        }
        return SessionWithQueues(
            session = SessionEntity(
                id = id,
                name = name,
                targetDurationMs = targetDurationMs,
                createdAtEpochMs = 1L,
                updatedAtEpochMs = 2L
            ),
            introItems = emptyList(),
            mainItems = mainItems
        )
    }

    @Test
    fun resolveReturnsUnconfiguredWhenNoSessionIdStored() {
        assertEquals(
            QuickStartWidgetState.Unconfigured,
            QuickStartWidgetModel.resolve(storedSessionId = null, session = null)
        )
        assertEquals(
            QuickStartWidgetState.Unconfigured,
            QuickStartWidgetModel.resolve(storedSessionId = "   ", session = sampleSession())
        )
    }

    @Test
    fun resolveReturnsSessionRemovedWhenSessionMissingOrUnplayable() {
        assertEquals(
            QuickStartWidgetState.SessionRemoved,
            QuickStartWidgetModel.resolve(storedSessionId = "session-1", session = null)
        )
        assertEquals(
            QuickStartWidgetState.SessionRemoved,
            QuickStartWidgetModel.resolve(
                storedSessionId = "session-1",
                session = sampleSession(includeMainTrack = false)
            )
        )
        assertEquals(
            QuickStartWidgetState.SessionRemoved,
            QuickStartWidgetModel.resolve(
                storedSessionId = "session-1",
                session = sampleSession(targetDurationMs = 0L)
            )
        )
        assertEquals(
            QuickStartWidgetState.SessionRemoved,
            QuickStartWidgetModel.resolve(
                storedSessionId = "session-1",
                session = sampleSession(
                    targetDurationMs = 90 * 60_000L,
                    mainTrackDurationMs = 60 * 60_000L
                )
            )
        )
    }

    @Test
    fun resolveReturnsConfiguredForPlayableSession() {
        val session = sampleSession(
            id = "session-morning",
            name = "Morning Metta",
            targetDurationMs = 30 * 60_000L
        )
        assertEquals(
            QuickStartWidgetState.Configured(
                sessionId = "session-morning",
                title = "Morning Metta",
                targetDurationMs = 30 * 60_000L
            ),
            QuickStartWidgetModel.resolve(storedSessionId = "session-morning", session = session)
        )
    }

    @Test
    fun formatCompactDurationUsesWesternDigitsAcrossRanges() {
        assertEquals("0s", QuickStartWidgetModel.formatCompactDurationMs(-500L))
        assertEquals("0s", QuickStartWidgetModel.formatCompactDurationMs(0L))
        assertEquals("30s", QuickStartWidgetModel.formatCompactDurationMs(30_000L))
        assertEquals("1 min", QuickStartWidgetModel.formatCompactDurationMs(60_000L))
        assertEquals("45 min", QuickStartWidgetModel.formatCompactDurationMs(45 * 60_000L))
        assertEquals("5m 30s", QuickStartWidgetModel.formatCompactDurationMs(5 * 60_000L + 30_000L))
        assertEquals("1h", QuickStartWidgetModel.formatCompactDurationMs(60 * 60_000L))
        assertEquals("1h 15m", QuickStartWidgetModel.formatCompactDurationMs(75 * 60_000L))
    }

    @Test
    fun formatCompactDurationPreservesWesternDigitsUnderBurmeseLocale() {
        val previous = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("my"))
            assertEquals("45 min", QuickStartWidgetModel.formatCompactDurationMs(45 * 60_000L))
            assertEquals("1h 15m", QuickStartWidgetModel.formatCompactDurationMs(75 * 60_000L))
            assertEquals("30s", QuickStartWidgetModel.formatCompactDurationMs(30_000L))
        } finally {
            Locale.setDefault(previous)
        }
    }
}
