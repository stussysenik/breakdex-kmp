package com.breakdex.shared

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Kernel task 2.1 — Failure sealed hierarchy + typed result helpers.
 *
 * The `classify` switch below has NO `else` arm. It compiles only because
 * [Failure] is sealed and every case is covered — that is the closed-algebra
 * guarantee: a new failure mode cannot be added without this test refusing to
 * compile until it is handled. If you add a case to Failure and forget to handle
 * it here, the build breaks. That is the point.
 */
class FailureOutcomeTest {

    /** Exhaustive — no else. Proves the hierarchy is closed. */
    private fun classify(failure: Failure): String = when (failure) {
        is Failure.Unsupported -> "unsupported"
        is Failure.Network -> "network"
        is Failure.Storage -> "storage"
        is Failure.Media -> "media"
        is Failure.Auth -> "auth"
        is Failure.Validation -> "validation:${failure.field ?: "?"}"
        is Failure.NotFound -> "not-found"
    }

    @Test
    fun failureClassifiedExhaustively() {
        assertEquals("unsupported", classify(Failure.Unsupported))
        assertEquals("network", classify(Failure.Network("offline")))
        assertEquals("storage", classify(Failure.Storage("locked")))
        assertEquals("media", classify(Failure.Media("corrupt")))
        assertEquals("auth", classify(Failure.Auth("expired")))
        assertEquals("validation:name", classify(Failure.Validation("empty", field = "name")))
        assertEquals("validation:?", classify(Failure.Validation("empty")))
        assertEquals("not-found", classify(Failure.NotFound("move 42")))
    }

    @Test
    fun failureCarriesMessage() {
        val f = Failure.Network("sync timed out")
        assertEquals("sync timed out", f.message)
    }

    @Test
    fun outcomeSuccessHelpers() {
        val ok = Outcome.success(7)
        assertTrue(ok.isSuccess)
        assertFalse(ok.isFailure)
        assertEquals(14, ok.map { it * 2 }.getOrElse { 0 })
        assertEquals(7, ok.getOrElse { 0 })
        assertEquals(7, ok.fold(onSuccess = { it }, onFailure = { 0 }))
    }

    @Test
    fun outcomeFailureHelpers() {
        val gone = Failure.NotFound("gone")
        val bad: Outcome<Int> = Outcome.failure(gone)
        assertFalse(bad.isSuccess)
        assertTrue(bad.isFailure)
        assertEquals(0, bad.map { it * 2 }.getOrElse { 0 })
        assertEquals(99, bad.getOrElse { 99 })
        assertEquals("gone", bad.fold(onSuccess = { "" }, onFailure = { it.message }))
    }

    @Test
    fun outcomeFlatMapShortCircuits() {
        val ok = Outcome.success(5)
        var calls = 0
        val chained = ok.flatMap { calls++; Outcome.success(it + 1) }
        assertEquals(6, chained.getOrElse { 0 })
        assertEquals(1, calls)

        val bad: Outcome<Int> = Outcome.failure(Failure.Storage("full"))
        var calls2 = 0
        val chained2 = bad.flatMap { calls2++; Outcome.success(it) }
        assertEquals("full", chained2.fold(onSuccess = { "" }, onFailure = { it.message }))
        assertEquals(0, calls2) // failure short-circuits; step never runs
    }
}
