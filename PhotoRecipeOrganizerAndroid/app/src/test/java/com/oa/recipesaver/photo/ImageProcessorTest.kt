package com.oa.recipesaver.photo

import com.oa.recipesaver.data.photo.ImageProcessor
import com.oa.recipesaver.domain.model.ImageQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sizing rules from `09-behavior-contracts.md` §B4. */
class ImageProcessorTest {

    private fun scaled(width: Int, height: Int, max: Int) =
        ImageProcessor.scaledDimensions(width, height, max)

    // --- never upscale ---

    @Test
    fun `an image already within the cap is left untouched`() {
        assertEquals(800 to 600, scaled(800, 600, 1280))
    }

    @Test
    fun `an image exactly at the cap is left untouched`() {
        assertEquals(1280 to 960, scaled(1280, 960, 1280))
    }

    @Test
    fun `a tiny image is never blown up`() {
        assertEquals(64 to 48, scaled(64, 48, 2400))
    }

    // --- capping the longest edge ---

    @Test
    fun `a landscape image is capped on its width`() {
        assertEquals(1280 to 960, scaled(4000, 3000, 1280))
    }

    @Test
    fun `a portrait image is capped on its height`() {
        assertEquals(960 to 1280, scaled(3000, 4000, 1280))
    }

    @Test
    fun `aspect ratio is preserved`() {
        val (w, h) = scaled(4032, 3024, 512)
        assertEquals(512, w)
        assertEquals(4032f / 3024f, w.toFloat() / h, 0.01f)
    }

    @Test
    fun `an extreme aspect ratio never collapses an edge to zero`() {
        val (w, h) = scaled(10_000, 3, 512)
        assertEquals(512, w)
        assertTrue("height must stay at least 1px, was $h", h >= 1)
    }

    // --- the three caps in play ---

    @Test
    fun `cover photos are capped at 512 regardless of the quality setting`() {
        assertEquals(512, ImageProcessor.COVER_PHOTO_MAX_PIXEL_SIZE)
        assertEquals(512 to 384, scaled(4000, 3000, ImageProcessor.COVER_PHOTO_MAX_PIXEL_SIZE))
    }

    @Test
    fun `recipe photos follow the quality setting`() {
        assertEquals(1280 to 960, scaled(4000, 3000, ImageQuality.REGULAR.maxPixelSize))
        assertEquals(2400 to 1800, scaled(4000, 3000, ImageQuality.HIGH.maxPixelSize))
    }

    @Test
    fun `compression quality matches the iOS 0_4`() {
        assertEquals(40, ImageProcessor.COMPRESSION_QUALITY)
    }

    // --- decode subsampling ---

    @Test
    fun `sample size never overshoots below the cap`() {
        // 4000px capped at 1280: /2 -> 2000 (still >= 1280), /4 -> 1000 (too small), so 2.
        assertEquals(2, ImageProcessor.inSampleSizeFor(4000, 3000, 1280))
        // 4000 capped at 512: /8 -> 500 is below, so stop at 4 (1000px) for the exact scale.
        assertEquals(4, ImageProcessor.inSampleSizeFor(4000, 3000, 512))
    }

    @Test
    fun `sample size is 1 when no subsampling is needed`() {
        assertEquals(1, ImageProcessor.inSampleSizeFor(800, 600, 1280))
        assertEquals(1, ImageProcessor.inSampleSizeFor(1500, 1000, 1280))
    }

    @Test
    fun `degenerate inputs are handled`() {
        assertEquals(1, ImageProcessor.inSampleSizeFor(0, 0, 1280))
        assertEquals(0 to 0, scaled(0, 0, 1280))
    }

    @Test
    fun `subsampled dimensions still exceed the cap so the exact scale can finish the job`() {
        val sample = ImageProcessor.inSampleSizeFor(4032, 3024, 1280)
        assertTrue("decode must not land below the cap", 4032 / sample >= 1280)
    }
}
