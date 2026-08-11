package com.breakdex.shared.videoeditor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Video-editor task 3.1 — ExportProgress honest sealed machine (spec req 5).
 *
 * The shell renders [ExportProgress.displayText] and MUST never invent a phase
 * this type did not emit. A `when` over the sealed type is exhaustive (compile-
 * checked below), so a new phase cannot be silently added with a missing text.
 *
 * Invariants asserted:
 *  - every phase maps to a non-empty, phase-appropriate text (exhaustive).
 *  - [ExportProgress.progress] is normalized to 0..1 (construction rejects the
 *    rest — a progress bar can never show 1.02).
 *  - [ExportProgress.Done] is terminal: progress 1.0, [ExportProgress.isDone].
 */
class ExportProgressTest {

    // Exhaustive `when` — if a phase is added without a branch this won't compile.
    private fun textOf(p: ExportProgress): String = when (p) {
        is ExportProgress.Preparing -> p.displayText
        is ExportProgress.Composing -> p.displayText
        is ExportProgress.Initializing -> p.displayText
        is ExportProgress.Encoding -> p.displayText
        is ExportProgress.EncodingStalled -> p.displayText
        is ExportProgress.Done -> p.displayText
        is ExportProgress.Unknown -> p.displayText
    }

    @Test
    fun everyPhaseHasAppropriateText() {
        val phases = listOf(
            ExportProgress.Preparing(0.0),
            ExportProgress.Composing(0.25),
            ExportProgress.Initializing(0.5, waitSeconds = 1.0),
            ExportProgress.Encoding(0.75),
            ExportProgress.EncodingStalled(0.6, stallSeconds = 3.0),
            ExportProgress.Done(),
            ExportProgress.Unknown(),
        )
        val texts = phases.map(::textOf)
        assertTrue(texts.all { it.isNotEmpty() }, "no phase may render empty text")

        // The encoding text reports the percentage; the stalled one calls out the
        // slow device (req 5 "stall is surfaced, not hidden").
        assertTrue(texts[3].contains("75"), "Encoding(0.75) should show 75%, was '${texts[3]}'")
        assertEquals("Encoding (slow device)...", texts[4])
        assertEquals("Done", texts[5])
    }

    @Test
    fun progressIsNormalized_outOfRangeRejected() {
        assertFailsWith<IllegalArgumentException> { ExportProgress.Preparing(-0.01) }
        assertFailsWith<IllegalArgumentException> { ExportProgress.Encoding(1.01) }
        assertFailsWith<IllegalArgumentException> { ExportProgress.Done(2.0) }
        assertFailsWith<IllegalArgumentException> { ExportProgress.Unknown(-1.0) }
    }

    @Test
    fun progressBoundaryValuesAccepted() {
        // 0 and 1 are the inclusive bounds of the normalized range.
        assertEquals(0.0, ExportProgress.Composing(0.0).progress)
        assertEquals(1.0, ExportProgress.Encoding(1.0).progress)
    }

    @Test
    fun doneIsTerminal() {
        val done = ExportProgress.Done()
        assertTrue(done.isDone, "Done must be terminal")
        assertEquals(1.0, done.progress)
        assertEquals("Done", done.displayText)
    }

    @Test
    fun onlyDoneIsTerminal() {
        assertFalse(ExportProgress.Preparing(0.0).isDone)
        assertFalse(ExportProgress.Composing(0.1).isDone)
        assertFalse(ExportProgress.Initializing(0.2).isDone)
        assertFalse(ExportProgress.Encoding(0.3).isDone)
        assertFalse(ExportProgress.EncodingStalled(0.4, 1.0).isDone)
        assertFalse(ExportProgress.Unknown().isDone)
    }

    @Test
    fun onlyEncodingStalledIsStalled() {
        assertTrue(ExportProgress.EncodingStalled(0.5, stallSeconds = 2.0).isStalled)
        assertFalse(ExportProgress.Encoding(0.5).isStalled)
        assertFalse(ExportProgress.Done().isStalled)
    }
}
