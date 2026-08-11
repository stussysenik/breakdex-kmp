@file:OptIn(kotlin.time.ExperimentalTime::class)

package com.breakdex.shared

import kotlinx.datetime.Instant

/**
 * Injectable time source. Domain and machine code obtain time exclusively
 * through an instance of this class (constructor-injected), never by reading
 * the system clock directly.
 *
 * Production uses [system]; tests inject [fixed] so a review sequence
 * reproduces identical timestamps and FSRS due dates byte-for-byte.
 *
 * The real system-clock call lives behind [systemClock] (expect/actual): no
 * code in commonMain touches the clock. The grep gate in verify_kernel.sh
 * (task 4.3) proves it — it greps commonMain for `Clock.System.now()` /
 * `Instant.now()` and expects zero hits outside this file's expect
 * declaration.
 */
class AppClock internal constructor(private val provider: () -> Instant) {
    fun now(): Instant = provider()

    companion object {
        fun system(): AppClock = AppClock { systemClock() }
        fun fixed(instant: Instant): AppClock = AppClock { instant }
    }
}

/** The platform system clock. The ONLY place allowed to read the real clock. */
internal expect fun systemClock(): Instant
