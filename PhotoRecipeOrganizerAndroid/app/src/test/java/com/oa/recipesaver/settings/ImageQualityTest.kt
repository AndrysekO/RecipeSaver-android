package com.oa.recipesaver.settings

import com.oa.recipesaver.domain.model.ImageQuality
import org.junit.Assert.assertEquals
import org.junit.Test

/** `09-behavior-contracts.md` §B13. */
class ImageQualityTest {

    @Test
    fun `stored values round-trip`() {
        assertEquals(ImageQuality.REGULAR, ImageQuality.fromStoredValue("regular"))
        assertEquals(ImageQuality.HIGH, ImageQuality.fromStoredValue("high"))
        assertEquals("regular", ImageQuality.REGULAR.storedValue)
        assertEquals("high", ImageQuality.HIGH.storedValue)
    }

    @Test
    fun `unknown or missing values fall back to regular`() {
        assertEquals(ImageQuality.REGULAR, ImageQuality.fromStoredValue(null))
        assertEquals(ImageQuality.REGULAR, ImageQuality.fromStoredValue(""))
        assertEquals(ImageQuality.REGULAR, ImageQuality.fromStoredValue("ultra"))
        // Case matters: iOS persists lowercase, so an enum-name spelling is not a valid value.
        assertEquals(ImageQuality.REGULAR, ImageQuality.fromStoredValue("HIGH"))
    }

    @Test
    fun `max pixel sizes match the spec`() {
        assertEquals(1280, ImageQuality.REGULAR.maxPixelSize)
        assertEquals(2400, ImageQuality.HIGH.maxPixelSize)
    }

    @Test
    fun `default is regular`() {
        assertEquals(ImageQuality.REGULAR, ImageQuality.DEFAULT)
    }
}
