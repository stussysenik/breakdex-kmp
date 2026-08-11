package com.breakdex.shared.settings

import com.breakdex.shared.Outcome
import com.breakdex.shared.Prefs
import com.breakdex.shared.getOrElse

/**
 * Typed settings objects backed by the [Prefs] seam (store task 2.3).
 *
 * Each object is the KMP mirror of a Flutter settings model
 * (`breakdex-flutter/lib/core/models/`, `settings_service.dart`). The two
 * invariants that make a fresh install safe:
 *  - **Total load.** `load(prefs)` never throws and never returns a partial
 *    object — every field falls back to the ancestor default when its key is
 *    absent *or* corrupt *or* out of range. That is the fresh-install path.
 *  - **Defaults == prior hardcoded constants.** The default values are byte-for-
 *    byte the constants the Flutter app shipped with, so a learner who never
 *    opens settings experiences identical behavior. Documented per object.
 *
 * All timestamps/durations are whole minutes (Long) at this boundary, matching
 * the Flutter encoding (`Duration.inMinutes` → string list).
 */

/**
 * The app's top-level mode (Anki-style SRS vs. Party practice).
 *
 * Mirrors Flutter `AppMode`. Fresh installs (absent key) default to [PARTY]; a
 * persisted `'anki'` is honoured explicitly so an existing user's stored choice
 * is never overridden.
 */
enum class AppMode {
    ANKI,
    PARTY;

    companion object {
        /** Absent key or any unrecognized value -> the party baseline. */
        fun load(prefs: Prefs): AppMode {
            val stored = prefs.getString("app_mode").fold(onSuccess = { it }, onFailure = { null })
            return when (stored) {
                "anki" -> AppMode.ANKI
                else -> AppMode.PARTY
            }
        }
    }
}

fun AppMode.writeTo(prefs: Prefs): Outcome<Unit> =
    prefs.putString("app_mode", name.lowercase())

/**
 * User-tunable FSRS scheduling parameters.
 *
 * Mirrors Flutter `FsrsSettings`. [defaults] equals the constants that were
 * previously hardcoded in `FsrsService`, so a learner who never opens the
 * controls schedules identically. Every value is clamped/validated on read, so
 * an out-of-range or corrupt stored value falls back to the safe default
 * instead of ever reaching the scheduler.
 *
 * - desiredRetention: fraction of memory targeted to survive to each review's
 *   due date. 0.85 for motor skills (see `FsrsService` doc) — lower than an
 *   academic 0.9 because a windmill, once the body knows it, decays slowly.
 * - learningSteps / relearningSteps: the within-session graduation cadence,
 *   encoded as whole-minute marks (e.g. [10] == "review again in 10 min").
 * - maximumInterval: hard cap on spacing, in days (36500 ≈ 100y).
 * - enableFuzzing: small random jitter on computed intervals so a deck's cards
 *   don't all collapse onto the same future date.
 */
data class FsrsSettings(
    val desiredRetention: Double = 0.85,
    val learningSteps: List<Long> = listOf(10L),
    val relearningSteps: List<Long> = listOf(10L),
    val maximumInterval: Int = 36500,
    val enableFuzzing: Boolean = true,
) {
    companion object {
        // Safe ranges — values are validated on read so a stored out-of-range
        // value falls back to the default instead of reaching the scheduler.
        const val minRetention = 0.70
        const val maxRetention = 0.97
        const val minMaximumInterval = 1

        private const val kRetention = "fsrs.desiredRetention"
        private const val kMaxInterval = "fsrs.maximumInterval"
        private const val kFuzzing = "fsrs.enableFuzzing"
        private const val kLearningSteps = "fsrs.learningSteps"
        private const val kRelearningSteps = "fsrs.relearningSteps"

        /** The prior hardcoded scheduler constants — the behavior-preserving baseline. */
        val defaults = FsrsSettings()

        /** Read settings from prefs. Any missing/corrupt/out-of-range value falls back to its default. */
        fun load(prefs: Prefs): FsrsSettings = FsrsSettings(
            desiredRetention = prefs.getDouble(kRetention).getOrElse { _ -> defaults.desiredRetention }
                .takeIf { it in minRetention..maxRetention }
                ?: defaults.desiredRetention,
            learningSteps = readSteps(prefs, kLearningSteps, defaults.learningSteps),
            relearningSteps = readSteps(prefs, kRelearningSteps, defaults.relearningSteps),
            maximumInterval = prefs.getInt(kMaxInterval).getOrElse { _ -> defaults.maximumInterval }
                .takeIf { it >= minMaximumInterval }
                ?: defaults.maximumInterval,
            enableFuzzing = prefs.getBool(kFuzzing).getOrElse { _ -> defaults.enableFuzzing },
        )

        /**
         * Decode a step list from a string list of whole-minute marks. Matches
         * Flutter: a missing key falls back to [fallback]; any corrupt entry
         * falls back to the whole [fallback]; an empty list is valid (skip steps).
         */
        private fun readSteps(prefs: Prefs, key: String, fallback: List<Long>): List<Long> {
            val raw = when (val r = prefs.getStringList(key)) {
                is Outcome.Success -> r.value
                is Outcome.Failed -> return fallback
            }
            val mins = mutableListOf<Long>()
            for (s in raw) {
                val m = s.toLongOrNull() ?: return fallback // corrupt entry -> whole list falls back
                if (m >= 0) mins.add(m)
            }
            return mins
        }
    }

    /** Persist every parameter to prefs. Steps encode as whole-minute strings. */
    fun writeTo(prefs: Prefs): Outcome<Unit> =
        prefs.putDouble(kRetention, desiredRetention)
            .flatMap { prefs.putInt(kMaxInterval, maximumInterval) }
            .flatMap { prefs.putBool(kFuzzing, enableFuzzing) }
            .flatMap { prefs.putStringList(kLearningSteps, learningSteps.map { it.toString() }) }
            .flatMap { prefs.putStringList(kRelearningSteps, relearningSteps.map { it.toString() }) }
}
