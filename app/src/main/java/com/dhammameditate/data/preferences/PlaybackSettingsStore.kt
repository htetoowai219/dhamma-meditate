package com.dhammameditate.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackSettings(
    val settleInDelaySeconds: Int = DEFAULT_SETTLE_IN_DELAY_SECONDS,
    val fadeOutSeconds: Int = DEFAULT_FADE_OUT_SECONDS
) {
    val settleInDelayMs: Long
        get() = settleInDelaySeconds * 1_000L

    val fadeOutMs: Long
        get() = fadeOutSeconds * 1_000L

    companion object {
        const val DEFAULT_SETTLE_IN_DELAY_SECONDS: Int = 0
        const val DEFAULT_FADE_OUT_SECONDS: Int = 10

        val SETTLE_IN_PRESETS_SECONDS: List<Int> = listOf(0, 10, 15, 30, 60)
        val FADE_OUT_PRESETS_SECONDS: List<Int> = listOf(0, 5, 10, 15, 30)

        fun sanitizeSettleInDelaySeconds(value: Int): Int =
            if (value in SETTLE_IN_PRESETS_SECONDS) value else DEFAULT_SETTLE_IN_DELAY_SECONDS

        fun sanitizeFadeOutSeconds(value: Int): Int =
            if (value in FADE_OUT_PRESETS_SECONDS) value else DEFAULT_FADE_OUT_SECONDS

        fun sanitized(
            settleInDelaySeconds: Int,
            fadeOutSeconds: Int
        ): PlaybackSettings = PlaybackSettings(
            settleInDelaySeconds = sanitizeSettleInDelaySeconds(settleInDelaySeconds),
            fadeOutSeconds = sanitizeFadeOutSeconds(fadeOutSeconds)
        )
    }
}

class PlaybackSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<PlaybackSettings> = _settings.asStateFlow()

    fun setSettleInDelaySeconds(seconds: Int) {
        val sanitized = PlaybackSettings.sanitizeSettleInDelaySeconds(seconds)
        if (_settings.value.settleInDelaySeconds == sanitized) return
        prefs.edit().putInt(KEY_SETTLE_IN_DELAY_SECONDS, sanitized).apply()
        _settings.value = _settings.value.copy(settleInDelaySeconds = sanitized)
    }

    fun setFadeOutSeconds(seconds: Int) {
        val sanitized = PlaybackSettings.sanitizeFadeOutSeconds(seconds)
        if (_settings.value.fadeOutSeconds == sanitized) return
        prefs.edit().putInt(KEY_FADE_OUT_SECONDS, sanitized).apply()
        _settings.value = _settings.value.copy(fadeOutSeconds = sanitized)
    }

    private fun readSettings(): PlaybackSettings = PlaybackSettings.sanitized(
        settleInDelaySeconds = prefs.getInt(
            KEY_SETTLE_IN_DELAY_SECONDS,
            PlaybackSettings.DEFAULT_SETTLE_IN_DELAY_SECONDS
        ),
        fadeOutSeconds = prefs.getInt(
            KEY_FADE_OUT_SECONDS,
            PlaybackSettings.DEFAULT_FADE_OUT_SECONDS
        )
    )

    companion object {
        private const val PREFS_NAME = "dhamma_meditate_prefs"
        private const val KEY_SETTLE_IN_DELAY_SECONDS = "playback_settle_in_delay_seconds"
        private const val KEY_FADE_OUT_SECONDS = "playback_fade_out_seconds"
    }
}
