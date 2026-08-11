package com.breakdex.shared.videoeditor

/**
 * Viewport cover-scale + transform clamp + normalized crop rect (video-editor
 * spec req 4 — "Crop/zoom/pan stays in-bounds").
 *
 * Ported from the ancestor's `video_edit_geometry.dart` `VideoEditViewport`,
 * which is the parity baseline. The ancestor only ever builds uniform-scale +
 * translation matrices, so [Transform] is modelled honestly as `(scale, tx, ty)`
 * — a full 4x4 matrix would be over-representation.
 *
 * The three invariants the spec requires, all enforced here:
 *  - **Cover**: [minScale] is the *cover* scale (max of the two axis ratios), so
 *    at rest the video fills the viewport with no empty edge on either axis.
 *  - **Clamp**: [clampTransform] bounds scale to [minScale, maxScale] and bounds
 *    each translation axis so the content edge never reveals an empty edge.
 *  - **Crop tracks transform**: [normalizedCropRect] derives the normalized crop
 *    rect from the clamped transform exactly — what you see is what is kept.
 *
 * Pure: no clock, no I/O, no shared state. Runs identically on every target.
 */

/** A 2D size in pixels. */
data class Size(val width: Double, val height: Double)

/**
 * A uniform-scale + translation transform. The ancestor's `Matrix4` is always
 * diagonal (scale) plus translation, so this is the faithful representation.
 */
data class Transform(val scale: Double, val tx: Double, val ty: Double)

/**
 * The editable viewport for a clip: its on-screen size, the video's oriented
 * size, and the scale bounds that keep the video covering the frame.
 *
 * [minScale] is the *cover* scale — the smallest scale at which the oriented
 * video fills the viewport on both axes (no empty edge). [maxScale] is
 * [minScale] × a multiplier, beyond which zooming reveals no more detail.
 */
data class VideoEditViewport(
    val size: Size,
    val orientedVideoSize: Size,
    val minScale: Double,
    val maxScale: Double,
) {
    init {
        require(minScale > 0.0) { "minScale must be positive, was $minScale" }
        require(maxScale >= minScale) { "maxScale ($maxScale) must be >= minScale ($minScale)" }
        require(size.width > 0.0 && size.height > 0.0) { "viewport size must be positive, was $size" }
        require(orientedVideoSize.width > 0.0 && orientedVideoSize.height > 0.0) {
            "oriented video size must be positive, was $orientedVideoSize"
        }
    }

    /**
     * The resting transform: cover-scale, centered. At this transform the video
     * fills the viewport with no empty edge and is centred on both axes.
     */
    fun initialTransform(): Transform {
        val dx = (size.width - orientedVideoSize.width * minScale) / 2.0
        val dy = (size.height - orientedVideoSize.height * minScale) / 2.0
        return Transform(scale = minScale, tx = dx, ty = dy)
    }

    /**
     * Clamp a live transform so the video never pans or zooms past its own
     * bounds. Scale is bounded to [minScale, maxScale]; each translation axis is
     * bounded so the content edge never reveals an empty edge. When the content
     * is smaller than the viewport on an axis it is centred instead.
     */
    fun clampTransform(transform: Transform): Transform {
        val scale = transform.scale.coerceIn(minScale, maxScale)
        val contentWidth = orientedVideoSize.width * scale
        val contentHeight = orientedVideoSize.height * scale
        val tx = clampAxis(transform.tx, viewportExtent = size.width, contentExtent = contentWidth)
        val ty = clampAxis(transform.ty, viewportExtent = size.height, contentExtent = contentHeight)
        return Transform(scale = scale, tx = tx, ty = ty)
    }

    /**
     * The normalized crop rect (0..1 of the source frame) that is currently
     * visible in the viewport, derived from [transform] *after clamping*. What
     * you see on screen is exactly what the export keeps.
     *
     * Returns a [CropRect], which enforces 0..1 bounds and non-emptiness.
     */
    fun normalizedCropRect(transform: Transform): CropRect {
        val clamped = clampTransform(transform)
        val scale = clamped.scale
        val leftPx = (-clamped.tx / scale).coerceIn(0.0, orientedVideoSize.width)
        val topPx = (-clamped.ty / scale).coerceIn(0.0, orientedVideoSize.height)
        val rightPx = ((size.width - clamped.tx) / scale).coerceIn(leftPx, orientedVideoSize.width)
        val bottomPx = ((size.height - clamped.ty) / scale).coerceIn(topPx, orientedVideoSize.height)
        return CropRect(
            left = leftPx / orientedVideoSize.width,
            top = topPx / orientedVideoSize.height,
            right = rightPx / orientedVideoSize.width,
            bottom = bottomPx / orientedVideoSize.height,
        )
    }

    companion object {
        /**
         * Clamp one translation axis. If the content is larger than the viewport
         * (the normal zoomed case), the translation is bounded to
         * `[viewportExtent - contentExtent, 0]` — the content edge is never
         * pulled past the viewport edge, so no empty edge is ever revealed. If
         * the content is smaller, it is centred.
         */
        internal fun clampAxis(
            translation: Double,
            viewportExtent: Double,
            contentExtent: Double,
        ): Double {
            if (contentExtent <= viewportExtent) {
                return (viewportExtent - contentExtent) / 2.0
            }
            // contentExtent > viewportExtent: bound so content covers viewport.
            // viewportExtent - contentExtent is negative; 0 means flush-left.
            return translation.coerceIn(viewportExtent - contentExtent, 0.0)
        }
    }
}

/**
 * Compute the editable viewport for a clip given the layout constraints and the
 * target aspect ratio. [videoSize] is the source frame; [rotation] rotates it
 * for display (90/270 swap width/height). [targetAspect] of null uses the
 * video's own aspect; a value letterboxes/crops to that aspect (e.g. 9/16 for
 * a vertical reel).
 *
 * [minScale] is the cover scale (see [VideoEditViewport]); [maxScale] is
 * [minScale] × [maxScaleMultiplier].
 */
fun computeVideoEditViewport(
    videoSize: Size,
    rotation: Int,
    maxWidth: Double,
    maxHeight: Double = 300.0,
    targetAspect: Double? = null,
    maxScaleMultiplier: Double = 8.0,
): VideoEditViewport {
    val normalizedRotation = ((rotation % 360) + 360) % 360
    val isRotated = normalizedRotation == 90 || normalizedRotation == 270
    val orientedVideoSize = Size(
        width = if (isRotated) videoSize.height else videoSize.width,
        height = if (isRotated) videoSize.width else videoSize.height,
    )
    val videoAspect = orientedVideoSize.width / orientedVideoSize.height
    val viewportSize = computeViewportSize(
        maxWidth = maxWidth,
        maxHeight = maxHeight,
        targetAspect = targetAspect,
        videoAspect = videoAspect,
    )
    val minScale = maxOf(
        viewportSize.width / orientedVideoSize.width,
        viewportSize.height / orientedVideoSize.height,
    )
    return VideoEditViewport(
        size = viewportSize,
        orientedVideoSize = orientedVideoSize,
        minScale = minScale,
        maxScale = minScale * maxScaleMultiplier,
    )
}

/** Fit a viewport of [targetAspect] (or [videoAspect]) into the constraints. */
internal fun computeViewportSize(
    maxWidth: Double,
    maxHeight: Double,
    targetAspect: Double?,
    videoAspect: Double,
): Size {
    val aspect = targetAspect ?: videoAspect
    return if (maxWidth / maxHeight > aspect) {
        // Container is wider than the target aspect → height is the constraint.
        val height = maxHeight
        Size(width = height * aspect, height = height)
    } else {
        val width = maxWidth
        Size(width = width, height = width / aspect)
    }
}
