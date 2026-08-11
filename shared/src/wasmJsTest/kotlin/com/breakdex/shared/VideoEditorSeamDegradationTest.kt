package com.breakdex.shared

import com.breakdex.shared.videoeditor.Composition
import com.breakdex.shared.videoeditor.Rotation
import com.breakdex.shared.videoeditor.TrimRange
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Video-editor task 4.2 — honest degradation (web/wasmJs).
 *
 * The web has no composition engine (the AVFoundation actual is iOS-only, task
 * 4.1), so the wasmJs actual must degrade *visibly* instead of throwing or
 * faking success — the closed-failure law at the boundary. [compose] returns
 * [Failure.Unsupported] and [export] yields an empty flow (so the button
 * re-enables, no crash, no fake asset).
 *
 * This test lives in the platform sourceset (not commonTest) because iOS gets a
 * real, non-degrading actual in 4.1 — a commonTest degradation assertion would
 * break there.
 */
class VideoEditorSeamDegradationTest {

    @Test
    fun composeDegradesToUnsupported() {
        val seam = VideoEditorSeam()
        val outcome = seam.compose(Composition(trim = TrimRange(0.1, 0.9), rotation = Rotation(0)))
        assertTrue(
            outcome is Outcome.Failed && outcome.error is Failure.Unsupported,
            "compose must degrade to Failure.Unsupported, got $outcome",
        )
    }

    @Test
    fun exportDegradesToEmptyFlow() = runTest {
        val seam = VideoEditorSeam()
        val progress = mutableListOf<com.breakdex.shared.videoeditor.ExportProgress>()
        // emptyFlow completes immediately — collecting it yields nothing and returns.
        seam.export(Composition(trim = TrimRange(0.1, 0.9), rotation = Rotation(0)))
            .collect { progress.add(it) }
        assertEquals(emptyList(), progress, "export must degrade to an empty flow — no fake progress")
    }
}
