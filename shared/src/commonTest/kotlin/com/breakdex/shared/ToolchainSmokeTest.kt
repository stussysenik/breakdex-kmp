package com.breakdex.shared

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Proves the test toolchain actually EXECUTES on every target, rather than
 * reporting NO-SOURCE. Without this, `:shared:allTests` is green on an empty
 * source set and tells us nothing about iOS or Wasm.
 *
 * Delete once real kernel tests cover all targets (kernel task 2.x).
 */
class ToolchainSmokeTest {
    @Test
    fun testsRunOnThisTarget() {
        assertEquals(4, 2 + 2)
    }
}
