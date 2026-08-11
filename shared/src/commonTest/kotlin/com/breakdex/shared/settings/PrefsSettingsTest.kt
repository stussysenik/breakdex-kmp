package com.breakdex.shared.settings

import com.breakdex.shared.Outcome
import com.breakdex.shared.Prefs
import com.breakdex.shared.settings.AppMode.Companion.load as loadAppMode
import com.breakdex.shared.settings.FsrsSettings.Companion.load as loadFsrsSettings
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Store 2.3 — typed settings objects + fresh-install defaults scenario.
 *
 * The contract: a fresh install has no stored keys, so every read misses and the
 * typed object must fall back to the *ancestor* default — never throw, never
 * return a partial object. We drive [AppMode.load] and [FsrsSettings.load]
 * against a fake [Prefs] that simulates each miss condition and assert the
 * returned object equals the documented baseline.
 *
 * The fake is an anonymous [Prefs] override (expect classes are open to
 * subclassing in test), so the exercise is pure commonMain logic — no platform
 * backing needed. This proves the *defaulting contract*; a real SharedPreferences
 * round-trip is NOT PROVEN until a shell backs [Prefs] (see NOT PROVEN below).
 */
class PrefsSettingsTest {

    /** A fake [Prefs] whose every read returns the given [miss] outcome. */
    private fun prefsThatMisses(
        miss: Outcome.Failed,
    ): Prefs = object : Prefs() {
        override fun getString(key: String): Outcome<String> = miss
        override fun putString(key: String, value: String): Outcome<Unit> = miss
        override fun getInt(key: String): Outcome<Int> = miss
        override fun putInt(key: String, value: Int): Outcome<Unit> = miss
        override fun getBool(key: String): Outcome<Boolean> = miss
        override fun putBool(key: String, value: Boolean): Outcome<Unit> = miss
        override fun getDouble(key: String): Outcome<Double> = miss
        override fun putDouble(key: String, value: Double): Outcome<Unit> = miss
        override fun getStringList(key: String): Outcome<List<String>> = miss
        override fun putStringList(key: String, value: List<String>): Outcome<Unit> = miss
        override fun remove(key: String): Outcome<Unit> = miss
    }

    private val notFound: Outcome.Failed
        get() = Outcome.Failed(com.breakdex.shared.Failure.NotFound("absent"))

    // ── fresh-install defaults ────────────────────────────────────────────────

    @Test
    fun freshInstallFallsBackToFsrsDefaults() {
        val settings = loadFsrsSettings(prefsThatMisses(notFound))
        assertEquals(FsrsSettings.defaults, settings, "fresh install must equal the ancestor baseline")
        // Spell the baseline out so a regression has to change the assertion.
        assertEquals(0.85, settings.desiredRetention)
        assertEquals(listOf(10L), settings.learningSteps)
        assertEquals(listOf(10L), settings.relearningSteps)
        assertEquals(36500, settings.maximumInterval)
        assertEquals(true, settings.enableFuzzing)
    }

    @Test
    fun freshInstallFallsBackToPartyMode() {
        assertEquals(
            AppMode.PARTY,
            loadAppMode(prefsThatMisses(notFound)),
            "fresh install defaults to party; only an explicit 'anki' overrides it",
        )
    }

    // ── explicit stored values are honoured ─────────────────────────────────────

    @Test
    fun storedAnkiModeIsHonoured() {
        val prefs = object : Prefs() {
            override fun getString(key: String): Outcome<String> =
                if (key == "app_mode") Outcome.success("anki") else notFound
            override fun putString(key: String, value: String): Outcome<Unit> = notFound
            override fun getInt(key: String): Outcome<Int> = notFound
            override fun putInt(key: String, value: Int): Outcome<Unit> = notFound
            override fun getBool(key: String): Outcome<Boolean> = notFound
            override fun putBool(key: String, value: Boolean): Outcome<Unit> = notFound
            override fun getDouble(key: String): Outcome<Double> = notFound
            override fun putDouble(key: String, value: Double): Outcome<Unit> = notFound
            override fun getStringList(key: String): Outcome<List<String>> = notFound
            override fun putStringList(key: String, value: List<String>): Outcome<Unit> = notFound
            override fun remove(key: String): Outcome<Unit> = notFound
        }
        assertEquals(AppMode.ANKI, loadAppMode(prefs))
    }

    // ── corrupt / out-of-range stored values fall back safely ───────────────────

    @Test
    fun corruptRetentionFallsBackToDefault() {
        val prefs = object : Prefs() {
            override fun getDouble(key: String): Outcome<Double> =
                if (key == "fsrs.desiredRetention") Outcome.success(0.999) else notFound
            override fun getString(key: String): Outcome<String> = notFound
            override fun putString(key: String, value: String): Outcome<Unit> = notFound
            override fun getInt(key: String): Outcome<Int> = notFound
            override fun putInt(key: String, value: Int): Outcome<Unit> = notFound
            override fun getBool(key: String): Outcome<Boolean> = notFound
            override fun putBool(key: String, value: Boolean): Outcome<Unit> = notFound
            override fun putDouble(key: String, value: Double): Outcome<Unit> = notFound
            override fun getStringList(key: String): Outcome<List<String>> = notFound
            override fun putStringList(key: String, value: List<String>): Outcome<Unit> = notFound
            override fun remove(key: String): Outcome<Unit> = notFound
        }
        assertEquals(0.85, loadFsrsSettings(prefs).desiredRetention, "out-of-range retention must fall back")
    }

    @Test
    fun corruptStepEntryFallsBackToWholeDefaultList() {
        // A non-numeric entry in the step list must fall back to the whole
        // default list, matching Flutter's `_readSteps` (corrupt -> fallback).
        val prefs = object : Prefs() {
            override fun getStringList(key: String): Outcome<List<String>> =
                if (key == "fsrs.learningSteps") Outcome.success(listOf("10", "oops")) else notFound
            override fun getString(key: String): Outcome<String> = notFound
            override fun putString(key: String, value: String): Outcome<Unit> = notFound
            override fun getInt(key: String): Outcome<Int> = notFound
            override fun putInt(key: String, value: Int): Outcome<Unit> = notFound
            override fun getBool(key: String): Outcome<Boolean> = notFound
            override fun putBool(key: String, value: Boolean): Outcome<Unit> = notFound
            override fun getDouble(key: String): Outcome<Double> = notFound
            override fun putDouble(key: String, value: Double): Outcome<Unit> = notFound
            override fun putStringList(key: String, value: List<String>): Outcome<Unit> = notFound
            override fun remove(key: String): Outcome<Unit> = notFound
        }
        assertEquals(listOf(10L), loadFsrsSettings(prefs).learningSteps, "corrupt step -> whole-list fallback")
    }
}
