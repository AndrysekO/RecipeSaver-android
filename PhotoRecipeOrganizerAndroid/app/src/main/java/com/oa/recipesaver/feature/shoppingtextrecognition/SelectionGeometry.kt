package com.oa.recipesaver.feature.shoppingtextrecognition

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import kotlin.math.max
import kotlin.math.min

/*
 * Pure geometry for the OCR selection box, kept out of the screen so it can be unit-tested.
 *
 * Everything here works in the **fitted image's** coordinate space — origin at the image's
 * top-left corner, not the 480dp container's. Mixing the two offsets every crop by the
 * letterbox margin.
 */

internal enum class Corner {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    ;

    fun handleOffset(rect: Rect, handleSizePx: Float): Offset {
        val h = handleSizePx / 2f
        return when (this) {
            TOP_LEFT -> Offset(rect.left - h, rect.top - h)
            TOP_RIGHT -> Offset(rect.right - h, rect.top - h)
            BOTTOM_LEFT -> Offset(rect.left - h, rect.bottom - h)
            BOTTOM_RIGHT -> Offset(rect.right - h, rect.bottom - h)
        }
    }

    /** Resizes [startRect] from this corner by [translation], keeping the opposite corner fixed. */
    fun resize(startRect: Rect, translation: Offset, bounds: Size, minSizePx: Float): Rect {
        var left = startRect.left
        var right = startRect.right
        var top = startRect.top
        var bottom = startRect.bottom

        when (this) {
            TOP_LEFT -> {
                left += translation.x
                top += translation.y
                left = min(left, right - minSizePx)
                top = min(top, bottom - minSizePx)
                left = max(0f, left)
                top = max(0f, top)
            }
            TOP_RIGHT -> {
                right += translation.x
                top += translation.y
                right = max(right, left + minSizePx)
                top = min(top, bottom - minSizePx)
                right = min(bounds.width, right)
                top = max(0f, top)
            }
            BOTTOM_LEFT -> {
                left += translation.x
                bottom += translation.y
                left = min(left, right - minSizePx)
                bottom = max(bottom, top + minSizePx)
                left = max(0f, left)
                bottom = min(bounds.height, bottom)
            }
            BOTTOM_RIGHT -> {
                right += translation.x
                bottom += translation.y
                right = max(right, left + minSizePx)
                bottom = max(bottom, top + minSizePx)
                right = min(bounds.width, right)
                bottom = min(bounds.height, bottom)
            }
        }

        return Rect(left, top, right, bottom)
    }
}

/** The fitted (aspect-fit, centered) rect of [imageSize] inside [containerSize]. */
internal fun fittedImageRect(imageSize: Size, containerSize: Size): Rect {
    val imageAspect = imageSize.width / imageSize.height
    val containerAspect = containerSize.width / containerSize.height
    return if (imageAspect > containerAspect) {
        val w = containerSize.width
        val h = w / imageAspect
        Rect(0f, (containerSize.height - h) / 2f, w, (containerSize.height + h) / 2f)
    } else {
        val h = containerSize.height
        val w = h * imageAspect
        Rect((containerSize.width - w) / 2f, 0f, (containerSize.width + w) / 2f, h)
    }
}

internal fun Rect.translated(dx: Float, dy: Float): Rect = Rect(left + dx, top + dy, right + dx, bottom + dy)

internal fun Rect.clampedTo(bounds: Size): Rect {
    val maxLeft = (bounds.width - width).coerceAtLeast(0f)
    val maxTop = (bounds.height - height).coerceAtLeast(0f)
    val x = left.coerceIn(0f, maxLeft)
    val y = top.coerceIn(0f, maxTop)
    return Rect(x, y, x + width, y + height)
}
