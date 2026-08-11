package com.breakdex.shared

/**
 * The closed failure algebra for the whole product.
 *
 * Every fallible kernel and module API returns a typed [Outcome] carrying one of
 * these. The hierarchy is **sealed** — exhaustive `when` coverage is checked at
 * compile time (see FailureOutcomeTest), so a new failure mode cannot be added
 * silently. A seam actual that lacks platform support returns [Unsupported]
 * instead of throwing or faking success.
 *
 * Law: exceptions never cross module boundaries. These cases carry a human
 * message only — never a Throwable. A seam that catches a platform exception
 * maps it to the appropriate case; the original throwable stays behind the seam.
 */
sealed class Failure {
    abstract val message: String

    /** A seam has no backing on this platform (e.g. a native-only sensor on web). */
    data object Unsupported : Failure() {
        override val message = "This action isn't available here."
    }

    /** Transport or connectivity failure (sync, Ktor). */
    data class Network(override val message: String) : Failure()

    /** Local persistence failure (SQLDelight store, media durability). */
    data class Storage(override val message: String) : Failure()

    /** Capture, playback, or export failure. */
    data class Media(override val message: String) : Failure()

    /** Auth/session failure (Appwrite Account, Google OAuth). */
    data class Auth(override val message: String) : Failure()

    /** Input did not pass validation. [field] names the offending field, if known. */
    data class Validation(override val message: String, val field: String? = null) : Failure()

    /** A requested entity does not exist. */
    data class NotFound(override val message: String) : Failure()
}
