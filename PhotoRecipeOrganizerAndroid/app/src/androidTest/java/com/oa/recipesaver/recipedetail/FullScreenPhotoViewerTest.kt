package com.oa.recipesaver.recipedetail

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.pinch
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.oa.recipesaver.feature.recipedetail.DOUBLE_TAP_SCALE
import com.oa.recipesaver.feature.recipedetail.MIN_SCALE
import com.oa.recipesaver.feature.recipedetail.ZoomableSurface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Gesture wiring for the full-screen viewer. Pinch and double-tap can't be driven from a plain
 * unit test, so these run on-device; the underlying math is covered by `ZoomGeometryTest`.
 */
class FullScreenPhotoViewerTest {

    @get:Rule val composeRule = createComposeRule()

    private fun setContent(onScale: (Float) -> Unit = {}) {
        composeRule.setContent {
            var scale by remember { mutableFloatStateOf(MIN_SCALE) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            Box(modifier = Modifier.fillMaxSize()) {
                ZoomableSurface(
                    key = "photo",
                    scale = scale,
                    offset = offset,
                    onTransform = { s, o ->
                        scale = s
                        offset = o
                        onScale(s)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("surface"),
                ) {}
            }
        }
    }

    @Test
    fun doubleTapZoomsIn() {
        var latestScale = MIN_SCALE
        setContent { latestScale = it }

        composeRule.onNodeWithTag("surface").performTouchInput { doubleClick() }
        composeRule.waitForIdle()

        assertEquals(DOUBLE_TAP_SCALE, latestScale, 0.001f)
    }

    @Test
    fun doubleTapTwiceReturnsToFit() {
        var latestScale = MIN_SCALE
        setContent { latestScale = it }

        composeRule.onNodeWithTag("surface").performTouchInput { doubleClick() }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("surface").performTouchInput { doubleClick() }
        composeRule.waitForIdle()

        assertEquals(MIN_SCALE, latestScale, 0.001f)
    }

    @Test
    fun pinchOutZoomsIn() {
        var latestScale = MIN_SCALE
        setContent { latestScale = it }

        composeRule.onNodeWithTag("surface").performTouchInput {
            pinch(
                start0 = center + Offset(-50f, 0f),
                end0 = center + Offset(-250f, 0f),
                start1 = center + Offset(50f, 0f),
                end1 = center + Offset(250f, 0f),
            )
        }
        composeRule.waitForIdle()

        assertTrue("expected scale > 1 after pinching out, was $latestScale", latestScale > MIN_SCALE)
    }
}
