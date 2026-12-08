package com.oa.recipesaver.recipedetail

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import com.oa.recipesaver.feature.recipedetail.clampedToBounds
import com.oa.recipesaver.feature.recipedetail.zoomedAround
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The pure geometry behind the full-screen viewer's pinch-zoom (`04-screens.md` §S4).
 *
 * The transform is `screen = center + (content - center) * scale + offset`, so these tests
 * assert the fixed-point property: whatever is under the focus point stays under it.
 */
class ZoomGeometryTest {

    private val container = IntSize(1000, 2000)
    private val center = Offset(500f, 1000f)

    /** Where a content point ends up on screen under a given scale/offset. */
    private fun project(content: Offset, scale: Float, offset: Offset): Offset =
        center + (content - center) * scale + offset

    /** The content point currently displayed at [screen]. */
    private fun unproject(screen: Offset, scale: Float, offset: Offset): Offset =
        center + (screen - center - offset) / scale

    @Test
    fun `zooming about the centre needs no offset`() {
        val result = Offset.Zero.zoomedAround(center, container, fromScale = 1f, toScale = 2f)
        assertEquals(0f, result.x, 0.01f)
        assertEquals(0f, result.y, 0.01f)
    }

    @Test
    fun `the point under the focus stays put`() {
        val focus = Offset(800f, 1500f)
        val content = unproject(focus, scale = 1f, offset = Offset.Zero)

        val newOffset = Offset.Zero.zoomedAround(focus, container, fromScale = 1f, toScale = 3f)

        val after = project(content, scale = 3f, offset = newOffset)
        assertEquals(focus.x, after.x, 0.01f)
        assertEquals(focus.y, after.y, 0.01f)
    }

    @Test
    fun `the focus point stays put when zooming further from an already-panned state`() {
        val startOffset = Offset(-120f, 260f)
        val focus = Offset(300f, 700f)
        val content = unproject(focus, scale = 2f, offset = startOffset)

        val newOffset = startOffset.zoomedAround(focus, container, fromScale = 2f, toScale = 4.5f)

        val after = project(content, scale = 4.5f, offset = newOffset)
        assertEquals(focus.x, after.x, 0.01f)
        assertEquals(focus.y, after.y, 0.01f)
    }

    @Test
    fun `zooming back out to 1x recentres the content`() {
        val focus = Offset(900f, 100f)
        val panned = Offset(-200f, 400f)

        val result = panned
            .zoomedAround(focus, container, fromScale = 3f, toScale = 1f)
            .clampedToBounds(container, 1f)

        // At 1x the image exactly fills its box, so no pan is possible.
        assertEquals(0f, result.x, 0.01f)
        assertEquals(0f, result.y, 0.01f)
    }

    @Test
    fun `no panning is allowed at 1x`() {
        val result = Offset(500f, -300f).clampedToBounds(container, scale = 1f)
        assertEquals(0f, result.x, 0.01f)
        assertEquals(0f, result.y, 0.01f)
    }

    @Test
    fun `panning is clamped to the scaled overhang`() {
        // At 2x the content is twice the container, so it can shift by half the container each way.
        val maxX = container.width * (2f - 1f) / 2f
        val maxY = container.height * (2f - 1f) / 2f

        val overshoot = Offset(9999f, -9999f).clampedToBounds(container, scale = 2f)
        assertEquals(maxX, overshoot.x, 0.01f)
        assertEquals(-maxY, overshoot.y, 0.01f)

        // Within range it is left untouched.
        val inside = Offset(100f, -50f).clampedToBounds(container, scale = 2f)
        assertEquals(100f, inside.x, 0.01f)
        assertEquals(-50f, inside.y, 0.01f)
    }

    @Test
    fun `a zero-sized container is a no-op rather than a divide by zero`() {
        val offset = Offset(10f, 20f)
        val result = offset.zoomedAround(Offset(5f, 5f), IntSize.Zero, fromScale = 1f, toScale = 2f)
        assertEquals(offset, result)
    }
}
