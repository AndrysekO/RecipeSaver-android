package com.oa.recipesaver.ocr

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.oa.recipesaver.feature.shoppingtextrecognition.Corner
import com.oa.recipesaver.feature.shoppingtextrecognition.clampedTo
import com.oa.recipesaver.feature.shoppingtextrecognition.fittedImageRect
import com.oa.recipesaver.feature.shoppingtextrecognition.translated
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Selection-box geometry (`09-behavior-contracts.md` G1–G6). */
class SelectionGeometryTest {

    private val container = Size(400f, 400f)
    private val minSize = 40f

    // --- G1 / G2: aspect-fit ---

    @Test
    fun `a wide image is letterboxed top and bottom and centred`() {
        val fitted = fittedImageRect(imageSize = Size(800f, 400f), containerSize = container)

        assertEquals(0f, fitted.left, 0.01f)
        assertEquals(400f, fitted.width, 0.01f)
        assertEquals(200f, fitted.height, 0.01f)
        // Equal letterbox above and below.
        assertEquals(100f, fitted.top, 0.01f)
        assertEquals(container.height - fitted.bottom, fitted.top, 0.01f)
    }

    @Test
    fun `a tall image is letterboxed left and right and centred`() {
        val fitted = fittedImageRect(imageSize = Size(400f, 800f), containerSize = container)

        assertEquals(0f, fitted.top, 0.01f)
        assertEquals(400f, fitted.height, 0.01f)
        assertEquals(200f, fitted.width, 0.01f)
        assertEquals(100f, fitted.left, 0.01f)
        assertEquals(container.width - fitted.right, fitted.left, 0.01f)
    }

    @Test
    fun `a square image in a square container fills it exactly`() {
        val fitted = fittedImageRect(imageSize = Size(1000f, 1000f), containerSize = container)
        assertEquals(Rect(0f, 0f, 400f, 400f), fitted)
    }

    @Test
    fun `aspect ratio is preserved when fitting`() {
        val fitted = fittedImageRect(imageSize = Size(4000f, 3000f), containerSize = container)
        assertEquals(4000f / 3000f, fitted.width / fitted.height, 0.001f)
    }

    // --- G3 / G4: move clamping ---

    @Test
    fun `dragging past the left edge pins x to zero and keeps the size`() {
        val rect = Rect(50f, 50f, 150f, 120f)
        val moved = rect.translated(-500f, 0f).clampedTo(container)

        assertEquals(0f, moved.left, 0.01f)
        assertEquals(rect.width, moved.width, 0.01f)
        assertEquals(rect.height, moved.height, 0.01f)
    }

    @Test
    fun `dragging past the right edge pins x to the remaining space`() {
        val rect = Rect(50f, 50f, 150f, 120f)
        val moved = rect.translated(500f, 0f).clampedTo(container)

        assertEquals(container.width - rect.width, moved.left, 0.01f)
        assertEquals(container.width, moved.right, 0.01f)
        assertEquals(rect.width, moved.width, 0.01f)
    }

    @Test
    fun `dragging past the top and bottom clamps vertically too`() {
        val rect = Rect(50f, 50f, 150f, 120f)
        assertEquals(0f, rect.translated(0f, -500f).clampedTo(container).top, 0.01f)
        assertEquals(
            container.height - rect.height,
            rect.translated(0f, 500f).clampedTo(container).top,
            0.01f,
        )
    }

    @Test
    fun `a drag within bounds moves the rect untouched`() {
        val moved = Rect(50f, 50f, 150f, 120f).translated(20f, 30f).clampedTo(container)
        assertEquals(Rect(70f, 80f, 170f, 150f), moved)
    }

    // --- G5: resize never inverts or goes below the minimum ---

    @Test
    fun `dragging the top-left past the bottom-right stops at the minimum size`() {
        val start = Rect(50f, 50f, 200f, 200f)
        val resized = Corner.TOP_LEFT.resize(start, Offset(500f, 500f), container, minSize)

        assertTrue("must not invert horizontally", resized.right > resized.left)
        assertTrue("must not invert vertically", resized.bottom > resized.top)
        assertEquals(minSize, resized.width, 0.01f)
        assertEquals(minSize, resized.height, 0.01f)
        // The opposite corner stays put.
        assertEquals(start.right, resized.right, 0.01f)
        assertEquals(start.bottom, resized.bottom, 0.01f)
    }

    @Test
    fun `dragging the bottom-right past the top-left stops at the minimum size`() {
        val start = Rect(50f, 50f, 200f, 200f)
        val resized = Corner.BOTTOM_RIGHT.resize(start, Offset(-500f, -500f), container, minSize)

        assertEquals(minSize, resized.width, 0.01f)
        assertEquals(minSize, resized.height, 0.01f)
        assertEquals(start.left, resized.left, 0.01f)
        assertEquals(start.top, resized.top, 0.01f)
    }

    @Test
    fun `every corner keeps its opposite corner fixed`() {
        val start = Rect(100f, 100f, 250f, 250f)
        val nudge = Offset(20f, 20f)

        Corner.TOP_LEFT.resize(start, nudge, container, minSize).let {
            assertEquals(start.right, it.right, 0.01f)
            assertEquals(start.bottom, it.bottom, 0.01f)
        }
        Corner.TOP_RIGHT.resize(start, nudge, container, minSize).let {
            assertEquals(start.left, it.left, 0.01f)
            assertEquals(start.bottom, it.bottom, 0.01f)
        }
        Corner.BOTTOM_LEFT.resize(start, nudge, container, minSize).let {
            assertEquals(start.right, it.right, 0.01f)
            assertEquals(start.top, it.top, 0.01f)
        }
        Corner.BOTTOM_RIGHT.resize(start, nudge, container, minSize).let {
            assertEquals(start.left, it.left, 0.01f)
            assertEquals(start.top, it.top, 0.01f)
        }
    }

    // --- G6: resize stays inside the bounds ---

    @Test
    fun `resizing outwards is clamped to the bounds on every corner`() {
        val start = Rect(100f, 100f, 250f, 250f)
        val far = 9_999f

        Corner.TOP_LEFT.resize(start, Offset(-far, -far), container, minSize).let {
            assertEquals(0f, it.left, 0.01f)
            assertEquals(0f, it.top, 0.01f)
        }
        Corner.BOTTOM_RIGHT.resize(start, Offset(far, far), container, minSize).let {
            assertEquals(container.width, it.right, 0.01f)
            assertEquals(container.height, it.bottom, 0.01f)
        }
        Corner.TOP_RIGHT.resize(start, Offset(far, -far), container, minSize).let {
            assertEquals(container.width, it.right, 0.01f)
            assertEquals(0f, it.top, 0.01f)
        }
        Corner.BOTTOM_LEFT.resize(start, Offset(-far, far), container, minSize).let {
            assertEquals(0f, it.left, 0.01f)
            assertEquals(container.height, it.bottom, 0.01f)
        }
    }
}
