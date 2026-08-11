package com.breakdex.shared.videoeditor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Video-editor task 3.3 — trim-clamped, throttled playback position (spec req 7).
 *
 * The playhead is the one clock-driven editor state, so it carries two
 * anti-thrash gates. The guarantees:
 *  - **Trim clamp**: the playhead is always inside the active trim; a candidate
 *    beyond the boundary emits the clamped boundary value.
 *  - **Re-clamp on trim change**: when the start handle moves past the playhead,
 *    the playhead jumps to the new start.
 *  - **Throttle**: at most one emission per ~48ms; faster ticks are suppressed.
 *  - **Tolerance**: a move below a small tolerance is not emitted, so a
 *    near-stationary playhead does not thrash the UI.
 *
 * Time is injected (never a global), so the tests drive the clock by hand.
 */
class PlaybackPositionTest {

    private val trim = TrimRange(0.2, 0.8)

    // ── Trim clamp ─────────────────────────────────────────────────────────

    @Test
    fun candidateBeyondEndClampsToEndOfTrim() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        // First update past the throttle window, candidate way past trim end.
        val emitted = start.update(candidate = 0.99, nowMs = 100)
        assertNotNull(emitted, "a large move past the throttle window emits")
        assertEquals(trim.end, emitted.normalized, "candidate beyond end clamps to trim end")
    }

    @Test
    fun candidateBeforeStartClampsToStartOfTrim() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        // First advance the playhead into the trim (baseline above the start).
        val advanced = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(advanced)
        // Now a candidate before the start handle clamps up to trim.start.
        val emitted = advanced.update(candidate = 0.0, nowMs = 200)
        assertNotNull(emitted, "a candidate that clamps to a *new* boundary emits")
        assertEquals(trim.start, emitted.normalized, "candidate before start clamps to trim start")
    }

    @Test
    fun playheadIsAlwaysWithinTrim() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        // Drive a sequence of out-of-trim candidates; every emission is clamped.
        var pos = start
        for (t in 100..500 step 50) {
            val next = pos.update(candidate = 0.99, nowMs = t.toLong())
            if (next != null) {
                pos = next
                assertTrue(pos.normalized in trim.start..trim.end,
                    "playhead ${pos.normalized} must stay inside [$trim.start,$trim.end]")
            }
        }
    }

    // ── Re-clamp on trim change ────────────────────────────────────────────

    @Test
    fun trimStartMovingPastPlayheadJumpsToNewStart() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        // Advance the playhead to 0.5 (inside the original trim).
        val advanced = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(advanced)
        assertEquals(0.5, advanced.normalized)

        // Now the user drags the start handle to 0.6 — past the playhead.
        val reClamped = advanced.reClampTo(TrimRange(0.6, 0.9))
        assertEquals(0.6, reClamped.normalized,
            "playhead must jump to the new start when the start moves past it")
    }

    @Test
    fun trimChangeBehindPlayheadLeavesItUntouched() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        val advanced = start.update(candidate = 0.7, nowMs = 100)
        assertNotNull(advanced)
        // Move the start handle to 0.3 — still behind the playhead at 0.7.
        val reClamped = advanced.reClampTo(TrimRange(0.3, 0.9))
        assertEquals(0.7, reClamped.normalized,
            "playhead stays put when the new trim still contains it")
    }

    @Test
    fun reClampDoesNotSpuriouslyEmitOnNextUpdate() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        val advanced = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(advanced)
        val reClamped = advanced.reClampTo(TrimRange(0.6, 0.9))
        // The re-clamp jumped the playhead to 0.6. The next update at the same
        // position must NOT emit a spurious jump — delta is measured against the
        // re-clamped baseline.
        val suppressed = reClamped.update(candidate = 0.6, nowMs = 200)
        assertNull(suppressed, "re-clamping the baseline must not cause a spurious emit")
    }

    // ── Throttle ───────────────────────────────────────────────────────────

    @Test
    fun fasterThanThrottleIsSuppressed() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        // First emission at t=100.
        val first = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(first)
        // A large move only 16ms later (one frame) is suppressed by the throttle.
        val tooSoon = first.update(candidate = 0.7, nowMs = 116)
        assertNull(tooSoon, "an update within the throttle window is suppressed")
    }

    @Test
    fun afterThrottleWindowTheMoveEmits() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        val first = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(first)
        // 48ms later — the window has elapsed, so a large move emits.
        val later = first.update(candidate = 0.7, nowMs = 148)
        assertNotNull(later, "an update after the throttle window emits")
        assertEquals(0.7, later.normalized)
    }

    // ── Tolerance ──────────────────────────────────────────────────────────

    @Test
    fun subToleranceMoveIsNotEmitted() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        val first = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(first)
        // Past the throttle window but the move is below tolerance → suppressed.
        val jitter = first.update(candidate = 0.5000001, nowMs = 200)
        assertNull(jitter, "a sub-tolerance move must not emit")
    }

    @Test
    fun supraToleranceMoveEmits() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        val first = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(first)
        val moved = first.update(candidate = 0.55, nowMs = 200)
        assertNotNull(moved, "a move above tolerance emits after the throttle window")
        assertEquals(0.55, moved.normalized)
    }

    @Test
    fun throttleDominatesEvenForLargeMoves() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        val first = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(first)
        // Huge move, but inside the throttle window → still suppressed.
        val hugeButSoon = first.update(candidate = 0.8, nowMs = 101)
        assertNull(hugeButSoon, "the throttle suppresses even a large move within the window")
    }

    // ── emission bookkeeping ──────────────────────────────────────────────

    @Test
    fun emittedStateTracksBaseline() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        val emitted = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(emitted)
        assertEquals(100, emitted.lastEmittedAtMs, "emission time advances to the emit timestamp")
        assertEquals(0.5, emitted.lastEmittedNormalized, "emission baseline advances to the emitted value")
    }

    @Test
    fun suppressedUpdateLeavesBaselineUntouched() {
        val start = PlaybackPosition.initial(trim, nowMs = 0)
        val first = start.update(candidate = 0.5, nowMs = 100)
        assertNotNull(first)
        // Suppressed tick — baseline stays at the last emission.
        first.update(candidate = 0.7, nowMs = 116)
        assertEquals(100, first.lastEmittedAtMs)
        assertEquals(0.5, first.lastEmittedNormalized)
    }
}
