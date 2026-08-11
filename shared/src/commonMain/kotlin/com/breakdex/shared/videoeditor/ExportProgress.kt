package com.breakdex.shared.videoeditor

import kotlin.math.roundToInt

/**
 * Honest export-progress state machine (video-editor spec req 5).
 *
 * A sealed type whose phases are the ordered states of the export pipeline:
 * `preparing → composing → initializing → encoding → encoding_stalled → done`,
 * plus `unknown` for any phase the seam reports that the shell does not model.
 * Every phase carries a normalized [progress] (0..1); [Initializing] and
 * [EncodingStalled] additionally carry the wait/stall seconds the seam reports,
 * so the shell can surface a "slow device" message instead of a frozen bar.
 *
 * The shell renders [displayText] and MUST never invent a phase this type did
 * not emit — a `when` over this sealed type is exhaustive, so a new phase
 * cannot be added silently. [Done] is the terminal phase (progress 1.0): once it
 * is emitted the export button re-enables and no further phase follows until a
 * new export begins.
 *
 * Pure data, no I/O. Runs identically on every target.
 */

sealed class ExportProgress {

    /** Normalized progress, always 0..1. */
    abstract val progress: Double

    /** Phase-appropriate text the shell renders verbatim. */
    abstract val displayText: String

    /** [Done] is the only terminal phase. */
    val isDone: Boolean get() = this is Done

    /** [EncodingStalled] is the only stalled phase. */
    val isStalled: Boolean get() = this is EncodingStalled

    data class Preparing(override val progress: Double) : ExportProgress() {
        init { require(progress in 0.0..1.0) { "progress must be 0..1, was $progress" } }
        override val displayText: String get() = "Loading video..."
    }

    data class Composing(override val progress: Double) : ExportProgress() {
        init { require(progress in 0.0..1.0) { "progress must be 0..1, was $progress" } }
        override val displayText: String get() = "Building composition..."
    }

    data class Initializing(
        override val progress: Double,
        val waitSeconds: Double? = null,
    ) : ExportProgress() {
        init { require(progress in 0.0..1.0) { "progress must be 0..1, was $progress" } }
        override val displayText: String get() = "Initializing encoder..."
    }

    data class Encoding(override val progress: Double) : ExportProgress() {
        init { require(progress in 0.0..1.0) { "progress must be 0..1, was $progress" } }
        override val displayText: String get() = "Encoding ${(progress * 100).roundToInt()}%"
    }

    data class EncodingStalled(
        override val progress: Double,
        val stallSeconds: Double,
    ) : ExportProgress() {
        init {
            require(progress in 0.0..1.0) { "progress must be 0..1, was $progress" }
            require(stallSeconds >= 0.0) { "stallSeconds must be >= 0, was $stallSeconds" }
        }
        override val displayText: String get() = "Encoding (slow device)..."
    }

    data class Done(override val progress: Double = 1.0) : ExportProgress() {
        init { require(progress in 0.0..1.0) { "progress must be 0..1, was $progress" } }
        override val displayText: String get() = "Done"
    }

    data class Unknown(override val progress: Double = 0.0) : ExportProgress() {
        init { require(progress in 0.0..1.0) { "progress must be 0..1, was $progress" } }
        override val displayText: String get() = "Processing..."
    }
}
