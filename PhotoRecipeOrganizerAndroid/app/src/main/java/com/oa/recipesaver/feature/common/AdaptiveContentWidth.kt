package com.oa.recipesaver.feature.common

import android.app.Activity
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Widest the content is allowed to get before it starts looking like stretched phone UI. */
private val MaxContentWidth = 560.dp

/** Breathing room either side of the capped content. */
private val HorizontalPadding = 32.dp

/**
 * Caps content width and centres it on tablets and other large windows, leaving phones untouched.
 *
 * The Android reading of iOS's `adaptiveContentWidth()`, which keys off the *regular* horizontal
 * size class; [WindowWidthSizeClass.Compact] is the equivalent pass-through case. Using the
 * window size class rather than the physical screen means split-screen and foldables get the
 * phone layout when the window is actually narrow.
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun Modifier.adaptiveContentWidth(): Modifier {
    val activity = LocalActivity.current as? Activity ?: return this
    val widthSizeClass = calculateWindowSizeClass(activity).widthSizeClass
    if (widthSizeClass == WindowWidthSizeClass.Compact) return this

    // Order matters: padding sits *outside* the cap, so the content itself reaches the full
    // MaxContentWidth and the padding is extra — matching the iOS modifier's
    // `.frame(maxWidth:)` then `.padding(.horizontal:)` then `.frame(maxWidth: .infinity)`.
    return this
        .fillMaxWidth()
        .wrapContentWidth()
        .padding(horizontal = HorizontalPadding)
        .widthIn(max = MaxContentWidth)
}
