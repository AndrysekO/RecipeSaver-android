package com.oa.recipesaver.ocr

import com.oa.recipesaver.data.ocr.OcrTextRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cleanup of raw recognized text (`09-behavior-contracts.md` §B5).
 *
 * Cookbook ingredient lists are full of leading bullets, dashes and dots, so everything before
 * the first letter-or-digit is stripped and lines with neither are dropped entirely.
 */
class TextCleanupTest {

    // Called on the companion: OcrTextRecognizer builds an ML Kit client in a field
    // initializer, so an instance cannot be constructed in a plain unit test.
    private fun items(raw: String) = OcrTextRecognizer.cleanRecognizedText(raw)

    private fun clean(raw: String) = items(raw).map { it.text }

    @Test
    fun `plain lines pass through`() {
        assertEquals(listOf("400g spaghetti"), clean("400g spaghetti"))
    }

    @Test
    fun `surrounding whitespace is trimmed`() {
        assertEquals(listOf("400g spaghetti"), clean("  400g spaghetti  "))
    }

    @Test
    fun `leading bullets, dashes and dots are stripped`() {
        assertEquals(
            listOf("400g spaghetti", "salt", "2 eggs"),
            clean("• 400g spaghetti\n- salt\n·  2 eggs"),
        )
    }

    @Test
    fun `lines with no letter or digit are dropped`() {
        assertEquals(listOf("salt"), clean("—\nsalt\n•"))
    }

    @Test
    fun `blank and whitespace-only lines are dropped`() {
        assertEquals(listOf("salt"), clean("\n   \nsalt\n\n"))
    }

    @Test
    fun `only leading junk is stripped, interior punctuation survives`() {
        assertEquals(
            listOf("200g pancetta — diced"),
            clean("• 200g pancetta — diced"),
        )
    }

    @Test
    fun `a line starting with a digit is kept whole`() {
        assertEquals(listOf("1.5 l vody"), clean("1.5 l vody"))
    }

    @Test
    fun `czech diacritics are treated as letters and preserved`() {
        assertEquals(
            listOf("čerstvá bazalka", "400g špagety", "sůl"),
            clean("čerstvá bazalka\n• 400g špagety\n- sůl"),
        )
    }

    @Test
    fun `every item starts out selected`() {
        val parsed = items("400g spaghetti\nsalt")
        assertTrue("isSelected defaults to true", parsed.all { it.isSelected })
    }

    @Test
    fun `recognizer order is preserved, never sorted`() {
        assertEquals(
            listOf("zucchini", "apples", "mint"),
            clean("zucchini\napples\nmint"),
        )
    }

    @Test
    fun `empty input yields no items`() {
        assertTrue(clean("").isEmpty())
        assertTrue(clean("\n\n").isEmpty())
    }

    @Test
    fun `the whole B5 worked example round-trips`() {
        val out = items("• 400g špagety\n—\n\n- sůl")
        assertEquals(listOf("400g špagety", "sůl"), out.map { it.text })
        assertTrue(out.all { it.isSelected })
    }
}
