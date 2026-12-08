package com.oa.recipesaver.ocr

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.oa.recipesaver.data.ocr.OcrTextRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Crop mapping for the OCR selection box (`09-behavior-contracts.md` G7–G8).
 *
 * ML Kit has no region-of-interest parameter, so the selection is turned into a crop of the
 * source bitmap. These tests pin the mapping — above all that there is **no Y-axis flip**.
 */
class OcrCropTest {

    // A 4000x3000 photo displayed at 800x600: a 5x scale factor in both axes.
    private val sourceWidth = 4000
    private val sourceHeight = 3000
    private val frame = Size(800f, 600f)

    private fun crop(selection: Rect) =
        OcrTextRecognizer.cropRectFor(sourceWidth, sourceHeight, selection, frame)

    // --- G8: the one to get right ---

    @Test
    fun `a box on the TOP half of the display crops the TOP half of the bitmap`() {
        val topHalf = crop(Rect(0f, 0f, 800f, 300f))

        assertEquals(0, topHalf.top)
        assertEquals(1500, topHalf.bottom)
        // If the iOS `1 - maxY/height` flip were copied, this would be the BOTTOM half.
        assertTrue("crop must stay in the upper half", topHalf.bottom <= sourceHeight / 2)
    }

    @Test
    fun `a box on the BOTTOM half of the display crops the BOTTOM half of the bitmap`() {
        val bottomHalf = crop(Rect(0f, 300f, 800f, 600f))

        assertEquals(1500, bottomHalf.top)
        assertEquals(3000, bottomHalf.bottom)
        assertTrue("crop must stay in the lower half", bottomHalf.top >= sourceHeight / 2)
    }

    @Test
    fun `top and bottom selections do not produce the same crop`() {
        // A Y-flip is vertically symmetric, so a centred box would hide it. These two would
        // swap places under a flip.
        val top = crop(Rect(0f, 0f, 800f, 200f))
        val bottom = crop(Rect(0f, 400f, 800f, 600f))
        assertTrue("a flip would make these identical", top.top != bottom.top)
        assertEquals(0, top.top)
        assertEquals(2000, bottom.top)
    }

    // --- G7 ---

    @Test
    fun `a box at the image origin crops from pixel zero`() {
        val atOrigin = crop(Rect(0f, 0f, 100f, 100f))
        assertEquals(0, atOrigin.left)
        assertEquals(0, atOrigin.top)
    }

    @Test
    fun `the full frame maps to the whole bitmap`() {
        val whole = crop(Rect(0f, 0f, 800f, 600f))
        assertEquals(0, whole.left)
        assertEquals(0, whole.top)
        assertEquals(sourceWidth, whole.right)
        assertEquals(sourceHeight, whole.bottom)
    }

    @Test
    fun `coordinates scale by the display-to-source ratio`() {
        val quarter = crop(Rect(200f, 150f, 400f, 300f))
        assertEquals(1000, quarter.left)
        assertEquals(750, quarter.top)
        assertEquals(2000, quarter.right)
        assertEquals(1500, quarter.bottom)
    }

    @Test
    fun `x and y are scaled independently when the axes differ`() {
        // 1000x100 source shown at 500x50 is 2x on both axes; make them differ instead.
        val rect = OcrTextRecognizer.cropRectFor(1000, 200, Rect(50f, 25f, 100f, 50f), Size(100f, 50f))
        assertEquals(500, rect.left)   // x: 10x
        assertEquals(100, rect.top)    // y: 4x
        assertEquals(1000, rect.right)
        assertEquals(200, rect.bottom)
    }

    // --- degenerate input must not produce a crop Bitmap.createBitmap would reject ---

    @Test
    fun `a selection past the right edge stays inside the bitmap`() {
        val past = crop(Rect(900f, 700f, 1200f, 900f))
        assertTrue("left must be addressable", past.left in 0 until sourceWidth)
        assertTrue("top must be addressable", past.top in 0 until sourceHeight)
        assertTrue("right must not overrun", past.right <= sourceWidth)
        assertTrue("bottom must not overrun", past.bottom <= sourceHeight)
        assertTrue("width must be positive", past.width >= 1)
        assertTrue("height must be positive", past.height >= 1)
    }

    @Test
    fun `a zero-area selection still yields a usable one-pixel crop`() {
        val empty = crop(Rect(400f, 300f, 400f, 300f))
        assertTrue(empty.width >= 1)
        assertTrue(empty.height >= 1)
        assertTrue(empty.right <= sourceWidth)
        assertTrue(empty.bottom <= sourceHeight)
    }

    @Test
    fun `a negative selection is clamped rather than inverted`() {
        val negative = crop(Rect(-100f, -50f, 200f, 100f))
        assertEquals(0, negative.left)
        assertEquals(0, negative.top)
        assertTrue(negative.right > negative.left)
        assertTrue(negative.bottom > negative.top)
    }

    @Test
    fun `a zero-sized frame does not divide by zero`() {
        val degenerate = OcrTextRecognizer.cropRectFor(100, 100, Rect(0f, 0f, 10f, 10f), Size.Zero)
        assertTrue(degenerate.width >= 1)
        assertTrue(degenerate.height >= 1)
    }
}
