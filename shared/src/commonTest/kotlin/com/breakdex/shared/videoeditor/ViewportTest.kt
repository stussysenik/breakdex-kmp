package com.breakdex.shared.videoeditor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Video-editor task 2.1 — viewport cover-scale + transform clamp + normalized
 * crop rect (spec req 4 "Crop/zoom/pan stays in-bounds").
 *
 * The spec's hard guarantee: the video must NEVER reveal an empty edge. After
 * [VideoEditViewport.clampTransform], the scaled content covers the viewport on
 * both axes (content width/height >= viewport width/height, and the translation
 * is bounded so neither edge pulls past the viewport). The normalized crop rect
 * is derived from the clamped transform, so what you see is exactly what export
 * keeps.
 *
 * The ancestor's `video_edit_geometry.dart` is the parity baseline; these tests
 * assert the invariants its math guarantees.
 */

private const val EPS = 1e-9

class ViewportTest {

    // A 16:9 landscape clip in a square viewport — the crop must cover both axes.
    private val video = Size(width = 1920.0, height = 1080.0)
    private val viewport = computeVideoEditViewport(
        videoSize = video,
        rotation = 0,
        maxWidth = 300.0,
        maxHeight = 300.0,
        targetAspect = 1.0,
    )

    /** Assert the "no empty edge" invariant holds for a clamped transform. */
    private fun assertNoEmptyEdge(vp: VideoEditViewport, t: Transform) {
        val contentWidth = vp.orientedVideoSize.width * t.scale
        val contentHeight = vp.orientedVideoSize.height * t.scale
        // Content covers the viewport on both axes.
        assertTrue(contentWidth >= vp.size.width - EPS,
            "content width $contentWidth must cover viewport ${vp.size.width}")
        assertTrue(contentHeight >= vp.size.height - EPS,
            "content height $contentHeight must cover viewport ${vp.size.height}")
        // Translation bounded so neither edge reveals empty space.
        assertTrue(t.tx <= EPS, "tx ${t.tx} must be <= 0 (no left empty edge)")
        assertTrue(t.tx + contentWidth >= vp.size.width - EPS,
            "right edge ${t.tx + contentWidth} must cover viewport right ${vp.size.width}")
        assertTrue(t.ty <= EPS, "ty ${t.ty} must be <= 0 (no top empty edge)")
        assertTrue(t.ty + contentHeight >= vp.size.height - EPS,
            "bottom edge ${t.ty + contentHeight} must cover viewport bottom ${vp.size.height}")
    }

    @Test
    fun coverScaleFillsViewportOnBothAxes() {
        // The cover scale (max of the two axis ratios) guarantees the oriented
        // video covers the viewport on BOTH axes at rest — no empty edge.
        val t = viewport.initialTransform()
        assertEquals(viewport.minScale, t.scale)
        assertNoEmptyEdge(viewport, viewport.clampTransform(t))
    }

    @Test
    fun panIsClamped_rightEdgeNeverRevealsEmptySpace() {
        // Zoom in fully, then pan hard to the right (positive tx would reveal an
        // empty left edge). Clamp must pull it back so the content's left edge
        // stays flush with the viewport's left edge (tx == 0).
        val zoomed = Transform(scale = viewport.maxScale, tx = 5000.0, ty = 5000.0)
        val clamped = viewport.clampTransform(zoomed)
        assertNoEmptyEdge(viewport, clamped)
        assertEquals(0.0, clamped.tx, "panning right must clamp tx to 0 (flush left)")
        assertEquals(0.0, clamped.ty, "panning down must clamp ty to 0 (flush top)")
    }

    @Test
    fun panIsClamped_leftEdgeNeverRevealsEmptySpace() {
        // Pan hard to the left (large negative tx would reveal an empty right
        // edge). Clamp must stop at viewportExtent - contentExtent.
        val zoomed = Transform(scale = viewport.maxScale, tx = -5000.0, ty = -5000.0)
        val clamped = viewport.clampTransform(zoomed)
        assertNoEmptyEdge(viewport, clamped)
        val expectedMaxTx = viewport.size.width - viewport.orientedVideoSize.width * clamped.scale
        assertEquals(expectedMaxTx, clamped.tx, EPS,
            "panning left must clamp tx so the right edge stays flush")
    }

    @Test
    fun zoomClampedAtMin_scaleBelowCoverIsRejected() {
        // Zooming OUT below the cover scale would reveal empty edges — clamp
        // must hold the cover scale.
        val tooSmall = Transform(scale = viewport.minScale / 2.0, tx = 0.0, ty = 0.0)
        val clamped = viewport.clampTransform(tooSmall)
        assertEquals(viewport.minScale, clamped.scale)
        assertNoEmptyEdge(viewport, clamped)
    }

    @Test
    fun zoomClampedAtMax() {
        val tooBig = Transform(scale = viewport.maxScale * 2.0, tx = 0.0, ty = 0.0)
        val clamped = viewport.clampTransform(tooBig)
        assertEquals(viewport.maxScale, clamped.scale)
    }

    @Test
    fun cropRectIsValidAtRest() {
        // At the resting (cover, centered) transform the crop rect is a valid,
        // non-empty normalized rect — what you see initially is what you keep.
        val crop = viewport.normalizedCropRect(viewport.initialTransform())
        assertTrue(crop.left in 0.0..1.0)
        assertTrue(crop.right in 0.0..1.0)
        assertTrue(crop.top in 0.0..1.0)
        assertTrue(crop.bottom in 0.0..1.0)
        assertTrue(crop.left < crop.right)
        assertTrue(crop.top < crop.bottom)
    }

    @Test
    fun cropRectTracksPannedTransform() {
        // Zoom in 4x and pan right. The crop rect's left edge must move right
        // (we see a sub-region further into the frame) and the visible width
        // must shrink to viewport/(scale*videoWidth) — exact tracking, no drift.
        val scale = viewport.minScale * 4.0
        val tx = -viewport.orientedVideoSize.width * scale * 0.25 // pan 25% in
        val t = Transform(scale = scale, tx = tx, ty = 0.0)
        val crop = viewport.normalizedCropRect(t)

        val expectedVisibleWidth = viewport.size.width / (scale * viewport.orientedVideoSize.width)
        assertEquals(expectedVisibleWidth, crop.right - crop.left, EPS,
            "visible width must equal viewport/(scale*videoWidth)")
        // Panning right (negative tx) moves the left edge right of 0.
        assertTrue(crop.left > EPS, "panning right must move crop.left into the frame")
    }

    @Test
    fun cropRectCenteredAtRest_landscapeInSquare() {
        // 16:9 video in a square viewport at cover: centered horizontally, so
        // the crop is symmetric left/right and full-height.
        val crop = viewport.normalizedCropRect(viewport.initialTransform())
        assertEquals(1.0, crop.bottom, EPS)
        assertEquals(0.0, crop.top, EPS)
        // Symmetric: left margin equals right margin.
        assertEquals(crop.left, 1.0 - crop.right, EPS, "crop must be horizontally centered")
    }

    @Test
    fun rotationSwapsOrientedSize() {
        val rotated = computeVideoEditViewport(
            videoSize = video,
            rotation = 90,
            maxWidth = 300.0,
            maxHeight = 300.0,
        )
        assertEquals(video.height, rotated.orientedVideoSize.width)
        assertEquals(video.width, rotated.orientedVideoSize.height)
    }

    @Test
    fun cropRectClampIsIdempotent() {
        // A crop rect derived from an already-clamped transform is unchanged by
        // re-clamping — clamping is idempotent, so the crop never drifts.
        val t = Transform(scale = viewport.maxScale, tx = 1234.0, ty = -987.0)
        val once = viewport.normalizedCropRect(t)
        val clamped = viewport.clampTransform(t)
        val twice = viewport.normalizedCropRect(clamped)
        assertEquals(once.left, twice.left, EPS)
        assertEquals(once.right, twice.right, EPS)
        assertEquals(once.top, twice.top, EPS)
        assertEquals(once.bottom, twice.bottom, EPS)
    }
}
