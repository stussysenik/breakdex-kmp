package com.breakdex.shared

/**
 * A typed result carrying either a success value or a [Failure].
 *
 * This is the return type for every fallible kernel/module API. We do **not** use
 * kotlin.Result because it wraps Throwable — which would smuggle exceptions across
 * module boundaries, violating the failure law. The failure half is the closed
 * [Failure] algebra, so callers handle it exhaustively.
 *
 * SKIE maps this sealed class to a Swift enum, so the iOS shell switches over
 * `.success`/`.failed` with no `default:` arm.
 */
sealed class Outcome<out T> {

    data class Success<out T>(val value: T) : Outcome<T>()

    data class Failed(val error: Failure) : Outcome<Nothing>()

    /** Transform the success value; pass through failure. */
    inline fun <R> map(transform: (T) -> R): Outcome<R> = when (this) {
        is Success -> Success(transform(value))
        is Failed -> this
    }

    /** Chain a fallible step; pass through failure. */
    inline fun <R> flatMap(transform: (T) -> Outcome<R>): Outcome<R> = when (this) {
        is Success -> transform(value)
        is Failed -> this
    }

    /** Collapse to a single value by handling both branches. */
    inline fun <R> fold(
        onSuccess: (T) -> R,
        onFailure: (Failure) -> R,
    ): R = when (this) {
        is Success -> onSuccess(value)
        is Failed -> onFailure(error)
    }

    val isSuccess: Boolean get() = this is Success
    val isFailure: Boolean get() = this is Failed

    companion object {
        fun <T> success(value: T): Outcome<T> = Success(value)
        fun failure(error: Failure): Outcome<Nothing> = Failed(error)
    }
}

/**
 * Return the success value, or [default] on failure.
 *
 * Declared as an extension (redeclaring [T]) so the variance check mirrors
 * stdlib's `Result.getOrElse` — a member `getOrElse` would place `T` in `in`
 * position via the function-parameter return and fail to compile under `out T`.
 */
inline fun <T> Outcome<T>.getOrElse(default: (Failure) -> T): T = when (this) {
    is Outcome.Success -> value
    is Outcome.Failed -> default(error)
}
