package com.breakdex.shared.videoeditor

/**
 * The closed algebraic type of an editor composition (video-editor spec req 2).
 *
 * A composition captures the four editable dimensions of a clip — trim range,
 * rotation, speed, crop — and makes every illegal combination **unrepresentable**:
 * not a runtime clamp that silently hides a logic bug, but an init-time error.
 * The ancestor's `VideoEditState` held raw doubles and trusted callers; this type
 * trusts nothing.
 *
 * How the invariants are enforced:
 *  - **trim start ≥ end** → [TrimRange] rejects it in its `init`.
 *  - **rotation outside 0..360** → [Rotation] rejects it in its `init`.
 *  - **speed outside the closed set** → impossible by construction: [Speed] is an
 *    enum with exactly the five spec values, so a `0.75` speed cannot be written.
 *  - **crop rect outside 0..1** → [CropRect] rejects it in its `init`.
 *
 * [speed] defaults to [Speed.Normal] (1.0x); [crop] is null until the user reframes.
 */

/** The closed set of playback speeds — spec: {0.25, 0.5, 1.0, 1.5, 2.0}. An enum,
 *  so a speed outside this set is a compile-time error, not a runtime one. */
enum class Speed(val factor: Double) {
    Quarter(0.25),
    Half(0.5),
    Normal(1.0),
    OneAndHalf(1.5),
    Double(2.0),
}

/** A normalized trim range, 0..1 of the source duration. [start] < [end] is enforced
 *  at construction — a reversed range cannot exist. */
data class TrimRange(val start: Double, val end: Double) {
    init {
        require(start in 0.0..1.0) { "trim start must be in 0..1, was $start" }
        require(end in 0.0..1.0) { "trim end must be in 0..1, was $end" }
        require(start < end) { "trim start ($start) must be < end ($end)" }
    }
}

/** A rotation in degrees, 0..360. Out-of-range values are rejected, never silently
 *  wrapped — wrapping would hide a caller's unit mistake (radians vs degrees). */
data class Rotation(val degrees: Int) {
    init {
        require(degrees in 0..360) { "rotation must be in 0..360, was $degrees" }
    }
}

/** A normalized crop rect (each coordinate 0..1 of the source frame). [left] < [right]
 *  and [top] < [bottom] are enforced so an inverted rect cannot exist. */
data class CropRect(
    val left: Double,
    val top: Double,
    val right: Double,
    val bottom: Double,
) {
    init {
        require(left in 0.0..1.0 && top in 0.0..1.0 && right in 0.0..1.0 && bottom in 0.0..1.0) {
            "crop rect coordinates must be in 0..1, was left=$left top=$top right=$right bottom=$bottom"
        }
        require(left < right && top < bottom) {
            "crop rect must be non-empty, was left=$left right=$right top=$top bottom=$bottom"
        }
    }
}

/** The full, validated composition. Illegal combinations are unrepresentable because
 *  each field's constructor rejects them. */
data class Composition(
    val trim: TrimRange,
    val rotation: Rotation,
    val speed: Speed = Speed.Normal,
    val crop: CropRect? = null,
)
