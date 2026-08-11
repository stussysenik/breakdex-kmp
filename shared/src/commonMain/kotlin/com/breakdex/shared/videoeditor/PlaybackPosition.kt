package com.breakdex.shared.videoeditor

import kotlin.math.abs

/**
 * Preview playhead (video-editor spec req 7).
 *
 * The playhead is the normalized position (0..1 of the source) shown during
 * preview. It is the one piece of editor state that advances on a clock, so it
 * carries emission bookkeeping for two anti-thrash gates:
 *
 *  - **Trim clamp**: the playhead is always inside the active [trim]; when the
 *    trim changes (e.g. the start handle is dragged past the playhead) the
 *    position is re-clamped, so the playhead jumps to the new start and playback
 *    continues from there.
 *  - **Throttle + tolerance**: position updates are throttled to roughly one
 *    emission per [DEFAULT_THROTTLE_MS] (~48ms) and an update is *not* emitted
 *    when it moves the playhead by less than [DEFAULT_TOLERANCE], so per-frame
 *    ticks do not thrash the UI.
 *
 * The clock is *injected* as [nowMs] — never read from a global — so the whole
 * class is pure and unit-testable in commonTest. The shell feeds it candidate
 * positions and a timestamp; [update] returns a new [PlaybackPosition] when the
 * update is emitted and `null` when it is suppressed (the shell repaints only
 * on a non-null result).
 *
 * Immutable: every transition returns a fresh copy, never mutates.
 */
data class PlaybackPosition(
    /** Normalized playhead, always clamped to [trim]. */
    val normalized: Double,
    /** Active trim range — the clamp bounds. */
    val trim: TrimRange,
    /** Injected epoch ms of the last emission. */
    val lastEmittedAtMs: Long,
    /** Normalized position at the last emission. */
    val lastEmittedNormalized: Double,
) {
    companion object {
        /** One emission per ~48ms — the spec's throttle. */
        const val DEFAULT_THROTTLE_MS = 48L

        /** Sub-tolerance moves are not emitted; chosen well below per-throttle-window
         *  playback advance even on very long clips, so real playback always emits
         *  while a stationary (paused) playhead never does. */
        const val DEFAULT_TOLERANCE = 1e-5

        /** A playhead parked at the start of [trim], clock primed at [nowMs]. */
        fun initial(trim: TrimRange, nowMs: Long = 0L): PlaybackPosition {
            val start = trim.start
            return PlaybackPosition(start, trim, nowMs, start)
        }
    }

    /**
     * Advance the playhead to [candidate] (normalized, 0..1 of the source) at
     * injected time [nowMs]. Returns a new [PlaybackPosition] when the update is
     * emitted, or `null` when a gate suppresses it — the shell repaints only on
     * a non-null result.
     *
     * The candidate is clamped to [trim] *before* the emission decision, so a
     * candidate beyond the trim end emits the clamped (boundary) value.
     */
    fun update(
        candidate: Double,
        nowMs: Long,
        throttleMs: Long = DEFAULT_THROTTLE_MS,
        tolerance: Double = DEFAULT_TOLERANCE,
    ): PlaybackPosition? {
        val clamped = clampToTrim(candidate)
        if (!shouldEmit(clamped, nowMs, throttleMs, tolerance)) return null
        return copy(
            normalized = clamped,
            lastEmittedAtMs = nowMs,
            lastEmittedNormalized = clamped,
        )
    }

    /**
     * Re-clamp the current position to a changed trim (spec req 7). When the new
     * start is ahead of the playhead, the playhead jumps to it. The emission
     * baseline is re-clamped too, so the next [update] measures delta against the
     * new position and does not emit a spurious jump.
     */
    fun reClampTo(newTrim: TrimRange): PlaybackPosition = copy(
        normalized = newTrim.clamp(normalized),
        trim = newTrim,
        lastEmittedNormalized = newTrim.clamp(lastEmittedNormalized),
    )

    /** Clamp [value] to the active [trim]. */
    fun clampToTrim(value: Double): Double = trim.clamp(value)

    /**
     * The pure emission predicate — exposed for direct unit testing. An update
     * emits only when BOTH the throttle window has elapsed since the last
     * emission AND the move exceeds [tolerance].
     */
    fun shouldEmit(
        clampedCandidate: Double,
        nowMs: Long,
        throttleMs: Long = DEFAULT_THROTTLE_MS,
        tolerance: Double = DEFAULT_TOLERANCE,
    ): Boolean {
        if (nowMs - lastEmittedAtMs < throttleMs) return false
        if (abs(clampedCandidate - lastEmittedNormalized) < tolerance) return false
        return true
    }
}

/** Clamp [value] into this range's [start]..[end]. */
fun TrimRange.clamp(value: Double): Double = value.coerceIn(start, end)
