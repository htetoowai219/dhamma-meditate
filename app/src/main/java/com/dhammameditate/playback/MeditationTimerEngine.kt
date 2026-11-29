package com.dhammameditate.playback

enum class PlaybackStatus {
    IDLE,
    SETTLING,
    INTRO_PLAYING,
    INTRO_PAUSED,
    PLAYING,
    PAUSED,
    FADING,
    COMPLETED
}

data class TimerTick(
    val status: PlaybackStatus,
    val targetDurationMs: Long,
    val elapsedMs: Long,
    val remainingMs: Long,
    val volume: Float,
    val settleRemainingMs: Long = 0L
)

/**
 * Pure monotonic meditation timer state machine.
 * Elapsed, remaining, and settle-in times are derived solely from monotonic clock deltas,
 * never from coroutine delay() tick counts.
 *
 * When `settleInDelayMs > 0L`, playback begins in `SETTLING` with audio silent until the
 * settle-in countdown reaches zero (or `skipSettleIn()` is invoked).
 *
 * When a session includes an Intro Queue (`hasIntro = true`), the countdown stays
 * frozen in INTRO_PLAYING / INTRO_PAUSED until `onIntroComplete()` fires once at
 * the Intro -> Main boundary.
 */
class MeditationTimerEngine(
    private val clockMs: () -> Long
) {
    private var status: PlaybackStatus = PlaybackStatus.IDLE
    private var targetDurationMs: Long = 0L
    private var fadeDurationMs: Long = FadeCurve.DEFAULT_FADE_DURATION_MS
    private var hasIntro: Boolean = false
    private var settleDurationMs: Long = 0L
    private var settleStartedAtMs: Long? = null
    private var accumulatedElapsedMs: Long = 0L
    private var segmentStartedAtMs: Long? = null

    fun currentStatus(): PlaybackStatus = status

    fun start(
        targetDurationMs: Long,
        hasIntro: Boolean = false,
        settleInDelayMs: Long = 0L,
        fadeDurationMs: Long = FadeCurve.DEFAULT_FADE_DURATION_MS,
        nowMs: Long = clockMs()
    ): TimerTick {
        require(targetDurationMs > 0L) { "targetDurationMs must be positive" }
        this.targetDurationMs = targetDurationMs
        this.hasIntro = hasIntro
        this.fadeDurationMs = fadeDurationMs.coerceAtLeast(0L)
        this.accumulatedElapsedMs = 0L

        val safeSettleMs = settleInDelayMs.coerceAtLeast(0L)
        if (safeSettleMs > 0L) {
            this.settleDurationMs = safeSettleMs
            this.settleStartedAtMs = nowMs
            this.segmentStartedAtMs = null
            this.status = PlaybackStatus.SETTLING
        } else {
            enterPostSettleState(nowMs)
        }
        return tick(nowMs)
    }

    /**
     * Immediately ends the settle-in countdown and enters Intro or Main playback.
     * Calling this outside SETTLING is a safe no-op.
     */
    fun skipSettleIn(nowMs: Long = clockMs()): TimerTick {
        if (status != PlaybackStatus.SETTLING) {
            return tick(nowMs)
        }
        enterPostSettleState(nowMs)
        return tick(nowMs)
    }

    /**
     * One-shot transition from Intro Queue into Main Queue playback.
     * Calling this outside INTRO_PLAYING / INTRO_PAUSED is a safe no-op so
     * subsequent Main -> Main track transitions never re-anchor the timer.
     */
    fun onIntroComplete(nowMs: Long = clockMs()): TimerTick {
        return when (status) {
            PlaybackStatus.INTRO_PLAYING -> {
                accumulatedElapsedMs = 0L
                segmentStartedAtMs = nowMs
                status = mainActiveStatus(targetDurationMs)
                tick(nowMs)
            }

            PlaybackStatus.INTRO_PAUSED -> {
                accumulatedElapsedMs = 0L
                segmentStartedAtMs = null
                status = PlaybackStatus.PAUSED
                tick(nowMs)
            }

            else -> tick(nowMs)
        }
    }

    /**
     * Explicit in-app skip past all remaining Intro tracks directly into Main Queue playback.
     * Unlike [onIntroComplete], this immediately starts Main playback and countdown from both
     * INTRO_PLAYING and INTRO_PAUSED. Calling this in any non-Intro state is a safe no-op.
     */
    fun skipIntroToMain(nowMs: Long = clockMs()): TimerTick {
        if (status != PlaybackStatus.INTRO_PLAYING && status != PlaybackStatus.INTRO_PAUSED) {
            return tick(nowMs)
        }
        accumulatedElapsedMs = 0L
        segmentStartedAtMs = nowMs
        status = mainActiveStatus(targetDurationMs)
        return tick(nowMs)
    }

    fun tick(nowMs: Long = clockMs()): TimerTick {
        return when (status) {
            PlaybackStatus.IDLE -> TimerTick(
                status = PlaybackStatus.IDLE,
                targetDurationMs = targetDurationMs,
                elapsedMs = 0L,
                remainingMs = targetDurationMs,
                volume = 1.0f
            )

            PlaybackStatus.SETTLING -> {
                val startedAt = settleStartedAtMs ?: nowMs
                val settleElapsed = (nowMs - startedAt).coerceAtLeast(0L)
                val settleRemaining = (settleDurationMs - settleElapsed).coerceAtLeast(0L)
                if (settleRemaining == 0L) {
                    enterPostSettleState(nowMs)
                    return tick(nowMs)
                }
                TimerTick(
                    status = PlaybackStatus.SETTLING,
                    targetDurationMs = targetDurationMs,
                    elapsedMs = 0L,
                    remainingMs = targetDurationMs,
                    volume = 1.0f,
                    settleRemainingMs = settleRemaining
                )
            }

            PlaybackStatus.INTRO_PLAYING -> TimerTick(
                status = PlaybackStatus.INTRO_PLAYING,
                targetDurationMs = targetDurationMs,
                elapsedMs = 0L,
                remainingMs = targetDurationMs,
                volume = 1.0f
            )

            PlaybackStatus.INTRO_PAUSED -> TimerTick(
                status = PlaybackStatus.INTRO_PAUSED,
                targetDurationMs = targetDurationMs,
                elapsedMs = 0L,
                remainingMs = targetDurationMs,
                volume = 1.0f
            )

            PlaybackStatus.COMPLETED -> TimerTick(
                status = PlaybackStatus.COMPLETED,
                targetDurationMs = targetDurationMs,
                elapsedMs = targetDurationMs,
                remainingMs = 0L,
                volume = 0.0f
            )

            PlaybackStatus.PAUSED -> {
                val elapsed = accumulatedElapsedMs.coerceIn(0L, targetDurationMs)
                val remaining = (targetDurationMs - elapsed).coerceAtLeast(0L)
                val volume = FadeCurve.gain(remaining, targetDurationMs, fadeDurationMs)
                TimerTick(
                    status = PlaybackStatus.PAUSED,
                    targetDurationMs = targetDurationMs,
                    elapsedMs = elapsed,
                    remainingMs = remaining,
                    volume = volume
                )
            }

            PlaybackStatus.PLAYING, PlaybackStatus.FADING -> {
                val startedAt = segmentStartedAtMs ?: nowMs
                val segmentDelta = (nowMs - startedAt).coerceAtLeast(0L)
                val elapsed = (accumulatedElapsedMs + segmentDelta).coerceAtMost(targetDurationMs)
                val remaining = (targetDurationMs - elapsed).coerceAtLeast(0L)

                if (remaining == 0L) {
                    accumulatedElapsedMs = targetDurationMs
                    segmentStartedAtMs = null
                    status = PlaybackStatus.COMPLETED
                    return TimerTick(
                        status = PlaybackStatus.COMPLETED,
                        targetDurationMs = targetDurationMs,
                        elapsedMs = targetDurationMs,
                        remainingMs = 0L,
                        volume = 0.0f
                    )
                }

                status = mainActiveStatus(remaining)
                val volume = if (status == PlaybackStatus.FADING) {
                    FadeCurve.gain(remaining, targetDurationMs, fadeDurationMs)
                } else {
                    1.0f
                }

                TimerTick(
                    status = status,
                    targetDurationMs = targetDurationMs,
                    elapsedMs = elapsed,
                    remainingMs = remaining,
                    volume = volume
                )
            }
        }
    }

    fun pause(nowMs: Long = clockMs()): TimerTick {
        if (status == PlaybackStatus.INTRO_PLAYING) {
            segmentStartedAtMs = null
            status = PlaybackStatus.INTRO_PAUSED
            return tick(nowMs)
        }
        if (status != PlaybackStatus.PLAYING && status != PlaybackStatus.FADING) {
            return tick(nowMs)
        }
        val current = tick(nowMs)
        if (current.status == PlaybackStatus.COMPLETED) {
            return current
        }
        accumulatedElapsedMs = current.elapsedMs
        segmentStartedAtMs = null
        status = PlaybackStatus.PAUSED
        return tick(nowMs)
    }

    fun resume(nowMs: Long = clockMs()): TimerTick {
        if (status == PlaybackStatus.INTRO_PAUSED) {
            segmentStartedAtMs = null
            status = PlaybackStatus.INTRO_PLAYING
            return tick(nowMs)
        }
        if (status != PlaybackStatus.PAUSED) {
            return tick(nowMs)
        }
        val remaining = (targetDurationMs - accumulatedElapsedMs).coerceAtLeast(0L)
        if (remaining <= 0L) {
            accumulatedElapsedMs = targetDurationMs
            segmentStartedAtMs = null
            status = PlaybackStatus.COMPLETED
            return tick(nowMs)
        }
        segmentStartedAtMs = nowMs
        status = mainActiveStatus(remaining)
        return tick(nowMs)
    }

    fun stopAndReset(): TimerTick {
        settleDurationMs = 0L
        settleStartedAtMs = null
        accumulatedElapsedMs = 0L
        segmentStartedAtMs = null
        status = PlaybackStatus.IDLE
        return TimerTick(
            status = PlaybackStatus.IDLE,
            targetDurationMs = targetDurationMs,
            elapsedMs = 0L,
            remainingMs = targetDurationMs,
            volume = 1.0f
        )
    }

    fun completeEarly(): TimerTick {
        settleDurationMs = 0L
        settleStartedAtMs = null
        accumulatedElapsedMs = targetDurationMs
        segmentStartedAtMs = null
        status = PlaybackStatus.COMPLETED
        return TimerTick(
            status = PlaybackStatus.COMPLETED,
            targetDurationMs = targetDurationMs,
            elapsedMs = targetDurationMs,
            remainingMs = 0L,
            volume = 0.0f
        )
    }

    private fun enterPostSettleState(nowMs: Long) {
        this.settleDurationMs = 0L
        this.settleStartedAtMs = null
        this.accumulatedElapsedMs = 0L
        if (hasIntro) {
            this.segmentStartedAtMs = null
            this.status = PlaybackStatus.INTRO_PLAYING
        } else {
            this.segmentStartedAtMs = nowMs
            this.status = mainActiveStatus(targetDurationMs)
        }
    }

    private fun mainActiveStatus(remainingMs: Long): PlaybackStatus {
        val effectiveFade = FadeCurve.effectiveFadeMs(targetDurationMs, fadeDurationMs)
        return if (effectiveFade > 0L && remainingMs <= effectiveFade) {
            PlaybackStatus.FADING
        } else {
            PlaybackStatus.PLAYING
        }
    }
}
