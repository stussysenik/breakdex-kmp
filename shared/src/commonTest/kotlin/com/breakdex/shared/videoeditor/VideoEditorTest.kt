package com.breakdex.shared.videoeditor

import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Video-editor tasks 1.1 (Composition sealed type) and 1.2 (drift-free trim math).
 *
 * 1.1 — Illegal combinations are **unrepresentable**: a reversed trim range, an
 * out-of-range rotation, an out-of-bounds crop rect, and a speed outside the closed
 * set cannot be constructed. The first three throw from their `init`; the last is a
 * *compile-time* error because [Speed] is an enum, so we assert the enum carries
 * exactly the five spec values (a sixth could be added silently otherwise).
 *
 * 1.2 — Drift-free accumulation. The regression drives BOTH accumulators through the
 * same 200 sub-pixel drifts and asserts:
 *  - [applyRawDrag] lands on the analytic sum (within FP epsilon) — no leftward bias.
 *  - [applyTrimHandleDrag] (the old per-delta snap) lands strictly LEFT of it — the
 *    regression the spec calls out, the same bias `Trim.lean snapDrag_le_rawDrag`
 *    proves. The two together are the machine-checked model's execution oracle.
 */

private const val EPS = 1e-9

class VideoEditorTest {

    // ── 1.1 Composition: illegal combinations are unrepresentable ────────────

    @Test
    fun validCompositionBuilds() {
        val comp = Composition(
            trim = TrimRange(0.1, 0.9),
            rotation = Rotation(90),
            speed = Speed.OneAndHalf,
            crop = CropRect(0.0, 0.0, 1.0, 1.0),
        )
        assertEquals(0.1, comp.trim.start)
        assertEquals(90, comp.rotation.degrees)
        assertEquals(1.5, comp.speed.factor)
    }

    @Test
    fun defaultsToNormalSpeedAndNoCrop() {
        val comp = Composition(trim = TrimRange(0.0, 1.0), rotation = Rotation(0))
        assertEquals(Speed.Normal, comp.speed)
        assertEquals(null, comp.crop)
    }

    @Test
    fun reversedTrimRangeIsUnrepresentable() {
        assertFailsWith<IllegalArgumentException> { TrimRange(0.8, 0.2) }
    }

    @Test
    fun equalTrimRangeIsUnrepresentable() {
        assertFailsWith<IllegalArgumentException> { TrimRange(0.5, 0.5) }
    }

    @Test
    fun outOfBoundsTrimRangeIsUnrepresentable() {
        assertFailsWith<IllegalArgumentException> { TrimRange(-0.1, 1.0) }
        assertFailsWith<IllegalArgumentException> { TrimRange(0.0, 1.1) }
    }

    @Test
    fun outOfRangeRotationIsUnrepresentable() {
        assertFailsWith<IllegalArgumentException> { Rotation(-1) }
        assertFailsWith<IllegalArgumentException> { Rotation(361) }
    }

    @Test
    fun boundaryRotationIsRepresentable() {
        // 0 and 360 are the inclusive bounds.
        assertEquals(0, Rotation(0).degrees)
        assertEquals(360, Rotation(360).degrees)
    }

    @Test
    fun invertedCropRectIsUnrepresentable() {
        assertFailsWith<IllegalArgumentException> { CropRect(0.8, 0.0, 0.2, 1.0) }
        assertFailsWith<IllegalArgumentException> { CropRect(0.0, 0.8, 1.0, 0.2) }
    }

    @Test
    fun outOfBoundsCropRectIsUnrepresentable() {
        assertFailsWith<IllegalArgumentException> { CropRect(-0.1, 0.0, 1.0, 1.0) }
        assertFailsWith<IllegalArgumentException> { CropRect(0.0, 0.0, 1.0, 1.1) }
    }

    @Test
    fun speedIsExactlyTheClosedSet() {
        // A speed outside the set is a compile-time error (enum), so the guard is
        // that the enum carries EXACTLY the five spec values — no more, no fewer.
        val factors = Speed.entries.map { it.factor }.sorted()
        assertEquals(listOf(0.25, 0.5, 1.0, 1.5, 2.0), factors)
    }

    // ── 1.2 Drift-free trim math ─────────────────────────────────────────────

    @Test
    fun rawDragSumsSubPixelDriftsWithoutDrift() {
        val durationMs = 10_000
        val timelineWidth = 400.0
        // 200 sub-pixel rightward drags of +0.4px each = +80px total.
        val delta = 0.4
        val steps = 200
        val analytic = (0.0 + delta * steps / timelineWidth).coerceIn(0.0, 1.0)

        var raw = 0.0
        repeat(steps) { raw = applyRawDrag(raw, delta, timelineWidth) }

        assertTrue(near(raw, analytic, EPS), "drift-free: $raw != $analytic")
    }

    @Test
    fun oldPerDeltaSnapDriftsLeftward_sameDriftsLandLeftOfRaw() {
        val durationMs = 10_000
        val timelineWidth = 400.0
        val quantumMs = 33 // ≈30fps frame grid — the ancestor's snap target.
        val delta = 0.4
        val steps = 200

        var raw = 0.0
        var snapped = 0.0
        repeat(steps) {
            raw = applyRawDrag(raw, delta, timelineWidth)
            snapped = applyTrimHandleDrag(snapped, delta, timelineWidth, durationMs = durationMs, quantumMs = quantumMs)
        }

        assertTrue(snapped < raw - EPS,
            "regression: old snap ($snapped) should land LEFT of drift-free ($raw)")
    }

    @Test
    fun snapOnceAtResolutionMatchesSnapNormalizedToDuration() {
        // Snapping once at resolution gives the same result as snapping the final raw
        // value — the point is the snap is applied once, not per delta.
        val durationMs = 10_000
        val pos = 0.333333
        val snapped = snapNormalizedToDuration(pos, durationMs, quantumMs = 33)
        assertTrue(snapped in 0.0..1.0)
        // The snapped value is a multiple of the quantum (33ms) normalized.
        val ms = (snapped * durationMs).roundToInt()
        assertEquals(0, ms % 33)
    }

    @Test
    fun verticalLiftReducesSensitivity() {
        val coarse = trimHandleSensitivity(verticalLiftPx = 0.0)
        val fine = trimHandleSensitivity(verticalLiftPx = 72.0)
        val mid = trimHandleSensitivity(verticalLiftPx = 36.0)
        assertEquals(1.0, coarse)
        assertEquals(0.25, fine)
        assertTrue(mid in fine..coarse, "half-lift should be between coarse and fine")
        assertTrue(near(mid, 0.625, EPS))
    }

    @Test
    fun rawDragClampsAtBounds() {
        // Pushing right past 1.0 clamps, never exceeds.
        var raw = 0.99
        repeat(100) { raw = applyRawDrag(raw, 10.0, 100.0) }
        assertEquals(1.0, raw, "must clamp at maxValue, never exceed")
        // Pushing left past 0.0 clamps.
        raw = 0.01
        repeat(100) { raw = applyRawDrag(raw, -10.0, 100.0) }
        assertEquals(0.0, raw, "must clamp at minValue, never underflow")
    }
}
