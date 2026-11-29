package com.dhammameditate.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackSettingsTest {

    @Test
    fun `defaults are 0s settle-in and 10s fade-out`() {
        val defaults = PlaybackSettings()
        assertEquals(0, defaults.settleInDelaySeconds)
        assertEquals(0L, defaults.settleInDelayMs)
        assertEquals(10, defaults.fadeOutSeconds)
        assertEquals(10_000L, defaults.fadeOutMs)
    }

    @Test
    fun `allowed settle-in presets pass through unchanged`() {
        for (preset in PlaybackSettings.SETTLE_IN_PRESETS_SECONDS) {
            assertEquals(preset, PlaybackSettings.sanitizeSettleInDelaySeconds(preset))
        }
    }

    @Test
    fun `allowed fade-out presets pass through unchanged`() {
        for (preset in PlaybackSettings.FADE_OUT_PRESETS_SECONDS) {
            assertEquals(preset, PlaybackSettings.sanitizeFadeOutSeconds(preset))
        }
    }

    @Test
    fun `unexpected or corrupted values fall back to defaults`() {
        assertEquals(0, PlaybackSettings.sanitizeSettleInDelaySeconds(-5))
        assertEquals(0, PlaybackSettings.sanitizeSettleInDelaySeconds(7))
        assertEquals(0, PlaybackSettings.sanitizeSettleInDelaySeconds(120))

        assertEquals(10, PlaybackSettings.sanitizeFadeOutSeconds(-1))
        assertEquals(10, PlaybackSettings.sanitizeFadeOutSeconds(8))
        assertEquals(10, PlaybackSettings.sanitizeFadeOutSeconds(60))

        val sanitized = PlaybackSettings.sanitized(
            settleInDelaySeconds = 999,
            fadeOutSeconds = -42
        )
        assertEquals(0, sanitized.settleInDelaySeconds)
        assertEquals(10, sanitized.fadeOutSeconds)
    }

    @Test
    fun `millisecond properties reflect configured seconds`() {
        val custom = PlaybackSettings.sanitized(
            settleInDelaySeconds = 60,
            fadeOutSeconds = 30
        )
        assertEquals(60_000L, custom.settleInDelayMs)
        assertEquals(30_000L, custom.fadeOutMs)
    }
}
