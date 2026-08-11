package com.breakdex.shared.videoeditor

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Drift-free trim-handle math (video-editor spec req 3).
 *
 * The ancestor's `applyTrimHandleDrag` snapped to a frame quantum on *every* drag
 * update. Because the snapped value became the *input* to the next update, each
 * step's rounding loss compounded — over dozens of updates per second the handle
 * crept leftward. The Lean model (`Formal/Trim.lean`, `snapDrag_le_rawDrag`) proves
 * this bias exists; the tests in `VideoEditorTrimTest` are the execution oracle that
 * the Kotlin code matches the model.
 *
 * The fix: keep a pristine floating-point accumulator ([applyRawDrag]) that adds
 * exact deltas and clamps *only* at the bounds. Snapping ([snapNormalizedToDuration])
 * is applied once at drag resolution for display, never per delta. The two
 * functions below are pure — no clock, no I/O, no shared state — so they run
 * identically on every target and are unit-testable in commonTest.
 */

/** Linear interpolation. `t`=0 → `a`, `t`=1 → `b`. */
fun lerp(a: Double, b: Double, t: Double): Double = a + (b - a) * t

/**
 * Vertical-lift sensitivity: as the finger lifts off the screen, the same finger
 * motion maps to a smaller handle motion, enabling frame-accurate scrubbing without
 * releasing and re-grabbing.
 *
 * [verticalLiftPx] is clamped to [fullLiftPx]; at full lift the sensitivity is
 * [fineSensitivity] (default 0.25x), at zero lift it is [coarseSensitivity]
 * (default 1.0x), interpolated linearly in between.
 */
fun trimHandleSensitivity(
    verticalLiftPx: Double,
    coarseSensitivity: Double = 1.0,
    fineSensitivity: Double = 0.25,
    fullLiftPx: Double = 72.0,
): Double {
    val t = (verticalLiftPx / fullLiftPx).coerceIn(0.0, 1.0)
    return lerp(coarseSensitivity, fineSensitivity, t)
}

/**
 * Snap a normalized position to the nearest frame quantum of [durationMs], once.
 * This is the *only* snapping in the drift-free path, applied at drag resolution —
 * not per delta. Returns a normalized value in 0..1.
 *
 * [quantumMs] defaults to 1ms (effectively no snapping) so callers must opt in to a
 * real quantum (e.g. 33ms ≈ 30fps). With [durationMs] ≤ 0 or [quantumMs] < 1 the
 * input is returned clamped, never divided by zero.
 */
fun snapNormalizedToDuration(
    normalized: Double,
    durationMs: Int,
    quantumMs: Int = 1,
): Double {
    val clamped = normalized.coerceIn(0.0, 1.0)
    if (durationMs <= 0 || quantumMs < 1) return clamped
    val ms = (clamped * durationMs).roundToInt()
    val snappedMs = ((ms.toDouble() / quantumMs).roundToInt() * quantumMs).coerceIn(0, durationMs)
    return snappedMs.toDouble() / durationMs
}

/**
 * The drift-free accumulator. Adds the exact (sensitivity-scaled) delta to the raw
 * position and clamps only at [minValue]/[maxValue] — no per-delta quantum snapping,
 * so repeated small drifts sum to the analytic value within floating-point epsilon.
 *
 * [currentRaw] is the pristine accumulator (kept by the caller, never a snapped
 * value). [deltaDx] is the finger movement in pixels; [timelineWidth] the on-screen
 * width, so `deltaDx / timelineWidth` is the normalized displacement. Returns the
 * new raw position, clamped to [minValue, maxValue].
 */
fun applyRawDrag(
    currentRaw: Double,
    deltaDx: Double,
    timelineWidth: Double,
    verticalLiftPx: Double = 0.0,
    minValue: Double = 0.0,
    maxValue: Double = 1.0,
): Double {
    if (timelineWidth <= 0.0) return currentRaw.coerceIn(minValue, maxValue)
    val sensitivity = trimHandleSensitivity(verticalLiftPx = verticalLiftPx)
    val raw = currentRaw + (deltaDx / timelineWidth) * sensitivity
    return raw.coerceIn(minValue, maxValue)
}

/**
 * The OLD, drift-prone accumulator — kept only as the regression baseline. It snaps
 * to a frame quantum on *every* update, so rounding loss compounds and the handle
 * creeps leftward. The regression test in `VideoEditorTrimTest` drives both this and
 * [applyRawDrag] through the same 200 sub-pixel drifts and asserts this one lands
 * strictly left of the analytic value while [applyRawDrag] lands on it.
 *
 * **Do not call this in production.** It exists so the regression has a concrete,
 * executable "before" to prove the new path improves on.
 */
fun applyTrimHandleDrag(
    currentValue: Double,
    deltaDx: Double,
    timelineWidth: Double,
    verticalLiftPx: Double = 0.0,
    minValue: Double = 0.0,
    maxValue: Double = 1.0,
    durationMs: Int,
    quantumMs: Int = 1,
): Double {
    val clampedCurrent = currentValue.coerceIn(minValue, maxValue)
    if (timelineWidth <= 0.0) return clampedCurrent
    val sensitivity = trimHandleSensitivity(verticalLiftPx = verticalLiftPx)
    val raw = clampedCurrent + (deltaDx / timelineWidth) * sensitivity
    val snapped = snapNormalizedToDuration(raw, durationMs, quantumMs = quantumMs)
    return snapped.coerceIn(minValue, maxValue)
}

/** Floating-point equality within [epsilon]. */
fun near(a: Double, b: Double, epsilon: Double = 1e-9): Boolean = abs(a - b) <= epsilon
