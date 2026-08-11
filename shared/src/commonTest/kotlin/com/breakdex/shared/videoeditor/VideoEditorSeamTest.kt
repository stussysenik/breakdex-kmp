package com.breakdex.shared.videoeditor

import com.breakdex.shared.Outcome
import com.breakdex.shared.sha256
import com.breakdex.shared.toHex
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Video-editor task 3.2 — VideoEditorSeam + fake composer/exporter (spec req 1,
 * req 6).
 *
 * Uses [FakeVideoEditorSeam] (a real seam would resolve media and could fail;
 * the fake renders a deterministic, composition-distinct output). The hard
 * guarantees:
 *  - **Additive export** (req 1 "Export is additive"): export writes a new
 *    content-addressed asset (new hash) and the source bytes are never modified
 *    — the original hash still resolves to the original bytes.
 *  - **Button guard** (req 6): the control is disabled while in flight and
 *    re-enables only on a terminal state (Done/Error) — never a timer.
 *  - **Double-tap impossible** (req 6): a second tap while one is in flight is
 *    ignored and exactly one export runs.
 */
class VideoEditorSeamTest {

    private val sourceBytes = "source-clip-bytes".encodeToByteArray()

    private fun seamWithSource(): FakeVideoEditorSeam {
        val seam = FakeVideoEditorSeam()
        seam.seedSource(sourceBytes)
        return seam
    }

    private fun newComposition() = Composition(
        trim = TrimRange(0.1, 0.9),
        rotation = Rotation(90),
        speed = Speed.OneAndHalf,
    )

    @Test
    fun composeReturnsRequestedComposition() = runTest {
        val seam = seamWithSource()
        val comp = newComposition()
        when (val outcome = seam.compose(comp)) {
            is Outcome.Success -> assertEquals(comp, outcome.value)
            is Outcome.Failed -> error("compose must succeed in the fake")
        }
    }

    @Test
    fun exportIsAdditive_newHashSourcePreserved() = runTest {
        val seam = seamWithSource()
        val originalHash = seam.sourceHash!!
        val originalAssets = seam.assets.toMap()

        val progress = mutableListOf<ExportProgress>()
        seam.export(newComposition()).collect { progress.add(it) }

        // A new asset exists that is NOT the source.
        assertTrue(seam.assets.size == originalAssets.size + 1,
            "export must add exactly one asset")
        val newHash = seam.assets.keys.first { it !in originalAssets }
        assertNotEquals(originalHash, newHash, "export must yield a fresh hash")

        // Source bytes are untouched — the original hash still resolves to them.
        assertEquals(originalHash, sha256(sourceBytes).toHex())
        assertTrue(seam.assets[originalHash]!!.contentEquals(sourceBytes),
            "source bytes must be preserved")

        // The flow ends in the terminal Done phase.
        assertTrue(progress.last() is ExportProgress.Done)
    }

    @Test
    fun differentCompositionsYieldDifferentHashes() = runTest {
        val seam = seamWithSource()
        val a = Composition(trim = TrimRange(0.0, 0.5), rotation = Rotation(0))
        val b = Composition(trim = TrimRange(0.5, 1.0), rotation = Rotation(0))

        seam.export(a).collect { }
        val hashA = seam.assets.keys.first { it != seam.sourceHash }
        seam.export(b).collect { }
        val hashB = seam.assets.keys.first { it != seam.sourceHash && it != hashA }

        assertNotEquals(hashA, hashB, "distinct compositions → distinct hashes")
    }

    @Test
    fun buttonGuard_disabledInFlight_reenablesOnTerminal() = runTest {
        val seam = FakeVideoEditorSeam(phaseDelayMs = 50)
        seam.seedSource(sourceBytes)
        val session = ExportSession(seam, this)

        // Starts enabled.
        assertTrue(session.isEnabled)

        session.export(newComposition())
        // Let the launched export coroutine run to its first emission.
        yield()
        // In flight → disabled.
        assertTrue(session.state.value is ExportSession.State.Exporting)
        assertTrue(!session.isEnabled, "button must be disabled while exporting")

        // Let the export run to completion.
        kotlinx.coroutines.delay(400)
        assertTrue(session.state.value is ExportSession.State.Done,
            "expected Done, was ${session.state.value}")
        assertTrue(session.isEnabled, "button must re-enable only on terminal state")
    }

    @Test
    fun doubleTap_runsExactlyOneExport() = runTest {
        val seam = FakeVideoEditorSeam(phaseDelayMs = 50)
        seam.seedSource(sourceBytes)
        val session = ExportSession(seam, this)

        val comp = newComposition()
        session.export(comp)
        session.export(comp) // second tap ignored
        session.export(comp) // third tap ignored

        kotlinx.coroutines.delay(400)

        // Exactly one new asset beyond the source.
        assertEquals(1, seam.assets.size - 1, "double-tap must run exactly one export")
        assertTrue(session.state.value is ExportSession.State.Done)
    }
}
