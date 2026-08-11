package com.breakdex.shared.videoeditor

import com.breakdex.shared.Outcome
import com.breakdex.shared.VideoEditorSeam
import com.breakdex.shared.sha256
import com.breakdex.shared.toHex
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Fake composer/exporter for tests (video-editor task 3.2).
 *
 * Stands in for the platform seam in commonTest. It holds a small content store
 * (`assets`, keyed by content hash) and a designated [sourceHash]. [compose]
 * returns the requested [Composition] unchanged (a real seam would resolve the
 * media and could fail). [export] renders that composition to a *new* asset:
 * it reads the source bytes, applies a deterministic transform derived from the
 * composition, writes the result under a fresh content hash, and emits the honest
 * phase flow — ending in [ExportProgress.Done].
 *
 * Export is therefore *additive*: a new hash appears and the source hash still
 * resolves to the original bytes. The transform is deterministic but distinct
 * per composition, so two different compositions yield two different hashes.
 */
class FakeVideoEditorSeam(
    /** Simulated wall-clock delay between phase emissions (ms). 0 in tests. */
    private val phaseDelayMs: Long = 0L,
) : VideoEditorSeam() {

    /** content hash -> bytes. */
    val assets: MutableMap<String, ByteArray> = mutableMapOf()

    /** The source clip export reads from. */
    var sourceHash: String? = null

    /** Register a source asset and point [sourceHash] at it. */
    fun seedSource(bytes: ByteArray): String {
        val hash = sha256(bytes).toHex()
        assets[hash] = bytes
        sourceHash = hash
        return hash
    }

    override fun compose(config: Composition): Outcome<Composition> =
        Outcome.success(config)

    override fun export(composition: Composition): Flow<ExportProgress> = flow {
        val source = sourceHash?.let { assets[it] } ?: ByteArray(0)

        emit(ExportProgress.Preparing(0.0))
        if (phaseDelayMs > 0) delay(phaseDelayMs)

        emit(ExportProgress.Composing(0.25))
        if (phaseDelayMs > 0) delay(phaseDelayMs)

        emit(ExportProgress.Initializing(0.5, waitSeconds = 1.0))
        if (phaseDelayMs > 0) delay(phaseDelayMs)

        emit(ExportProgress.Encoding(0.75))
        if (phaseDelayMs > 0) delay(phaseDelayMs)

        // Additive: render new bytes from the composition, never touch source.
        val rendered = render(source, composition)
        val newHash = sha256(rendered).toHex()
        assets[newHash] = rendered

        emit(ExportProgress.Done(1.0))
    }

    /** Deterministic, composition-distinct transform of the source bytes. */
    private fun render(source: ByteArray, composition: Composition): ByteArray {
        // A real exporter would apply trim/rotation/speed/crop. Here we derive a
        // stable, distinct output by salting the source with the composition's
        // fingerprint — different composition → different hash, same source.
        val fingerprint = composition.fingerprint().encodeToByteArray()
        return source + fingerprint
    }
}

/** A stable per-composition string used to make each export's output distinct. */
private fun Composition.fingerprint(): String =
    "t=${trim.start},${trim.end};r=${rotation.degrees};s=${speed.factor};" +
        "c=${crop?.let { "${it.left},${it.top},${it.right},${it.bottom}" } ?: "-"}"
