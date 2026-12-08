package com.oa.recipesaver.feature.common

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.core.util.PatternsCompat

/** iOS's link blue (`systemBlue`); the design tokens have no blue of their own. */
private val LinkBlue = Color(0xFF007AFF)

private val linkStyles = TextLinkStyles(
    style = SpanStyle(color = LinkBlue, textDecoration = TextDecoration.Underline),
)

/**
 * Renders [text] with any URLs in it turned into tappable links.
 *
 * Detection happens **at render time** — the stored note stays plain text with no markup, which
 * is what `09-behavior-contracts.md` §B9 requires. Android's [PatternsCompat.WEB_URL] stands in
 * for iOS's `NSDataDetector`.
 */
fun annotateUrls(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    val matcher = PatternsCompat.WEB_URL.matcher(text)
    while (matcher.find()) {
        val url = matcher.group()
        addLink(
            url = LinkAnnotation.Url(url = url.withScheme(), styles = linkStyles),
            start = matcher.start(),
            end = matcher.end(),
        )
    }
}

/**
 * A bare "example.com" has no scheme, and an intent built from it would not resolve, so assume
 * https. Existing schemes (including non-web ones like `mailto:`) are left alone.
 */
internal fun String.withScheme(): String =
    if (contains("://") || startsWith("mailto:", ignoreCase = true)) this else "https://$this"
