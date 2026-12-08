package com.oa.recipesaver.common

import androidx.core.util.PatternsCompat
import com.oa.recipesaver.feature.common.withScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * URL detection for recipe notes (`09-behavior-contracts.md` §B9).
 *
 * The matching itself is exercised through [PatternsCompat.WEB_URL] — the same pattern
 * `annotateUrls` uses — since building an `AnnotatedString` needs a Compose runtime.
 */
class NotesTextTest {

    private fun urlsIn(text: String): List<String> {
        val matcher = PatternsCompat.WEB_URL.matcher(text)
        return buildList { while (matcher.find()) add(matcher.group()) }
    }

    @Test
    fun `a full url is detected`() {
        assertEquals(listOf("https://example.com/recipes"), urlsIn("See https://example.com/recipes"))
    }

    @Test
    fun `a bare domain is detected`() {
        assertEquals(listOf("example.com"), urlsIn("See example.com for more"))
    }

    @Test
    fun `several urls in one note are all detected`() {
        val found = urlsIn("First https://a.com then http://b.org/page")
        assertEquals(listOf("https://a.com", "http://b.org/page"), found)
    }

    @Test
    fun `plain prose yields no links`() {
        assertTrue(urlsIn("Bake for 20 minutes at 180 degrees.").isEmpty())
    }

    @Test
    fun `a note with no url at all is untouched`() {
        assertTrue(urlsIn("Serve immediately").isEmpty())
    }

    // --- scheme normalisation ---

    @Test
    fun `a bare domain gains https`() {
        assertEquals("https://example.com", "example.com".withScheme())
    }

    @Test
    fun `an existing scheme is preserved`() {
        assertEquals("https://example.com", "https://example.com".withScheme())
        assertEquals("http://example.com", "http://example.com".withScheme())
    }

    @Test
    fun `mailto is left alone rather than being prefixed`() {
        assertEquals("mailto:cook@example.com", "mailto:cook@example.com".withScheme())
    }

    @Test
    fun `scheme detection does not fire on a path that merely contains slashes`() {
        assertFalse("example.com/a/b".withScheme().startsWith("https://https://"))
        assertEquals("https://example.com/a/b", "example.com/a/b".withScheme())
    }
}
