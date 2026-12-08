package com.oa.recipesaver.feature.recipedetail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.oa.recipesaver.R
import com.oa.recipesaver.domain.model.RecipePhoto
import kotlin.math.abs

internal const val MIN_SCALE = 1f
internal const val MAX_SCALE = 5f

/**
 * Scale a double-tap jumps to. iOS toggles straight to its max (3×); this port's max is 5×,
 * which is too far to land on in one tap, so double-tap stops short and pinch covers the rest.
 */
internal const val DOUBLE_TAP_SCALE = 2.5f

private val BarHeight = 44.dp

/**
 * Full-screen, pinch-zoomable photo viewer (`04-screens.md` §S4).
 *
 * Opens at [initialPage] and pages across all of [photos]. There are no page dots here — the
 * `n / total` counter replaces them, and it only appears when there is more than one photo.
 */
@Composable
fun FullScreenPhotoViewer(
    photos: List<RecipePhoto>,
    initialPage: Int,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            // Lets the black background run under the status and navigation bars; the bars
            // themselves are inset back in below.
            decorFitsSystemWindows = false,
        ),
    ) {
        val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { photos.size })

        // Zoom belongs to the page being viewed, so it resets when the user swipes away.
        var scale by remember { mutableFloatStateOf(MIN_SCALE) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        LaunchedEffect(pagerState.currentPage) {
            scale = MIN_SCALE
            offset = Offset.Zero
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            HorizontalPager(
                state = pagerState,
                // A zoomed page owns horizontal drags for panning; re-enabling paging only at
                // 1× is what stops the two gestures fighting each other.
                userScrollEnabled = scale == MIN_SCALE,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                ZoomablePhoto(
                    photo = photos[page],
                    // Only the visible page is interactive, so off-screen pages stay unzoomed.
                    scale = if (page == pagerState.currentPage) scale else MIN_SCALE,
                    offset = if (page == pagerState.currentPage) offset else Offset.Zero,
                    onTransform = { newScale, newOffset ->
                        scale = newScale
                        offset = newOffset
                    },
                )
            }

            TopBar(onDismiss = onDismiss, modifier = Modifier.align(Alignment.TopCenter))

            if (photos.size > 1) {
                Counter(
                    current = pagerState.currentPage + 1,
                    total = photos.size,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

@Composable
private fun ZoomablePhoto(
    photo: RecipePhoto,
    scale: Float,
    offset: Offset,
    onTransform: (scale: Float, offset: Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    ZoomableSurface(
        key = photo.id,
        scale = scale,
        offset = offset,
        onTransform = onTransform,
        modifier = modifier.fillMaxSize(),
    ) {
        AsyncImage(
            model = photo.file,
            contentDescription = null,
            // Fit, never crop — these are pages of text.
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Applies pinch-to-zoom, pan and double-tap-to-zoom to [content].
 *
 * State is hoisted so the owner can reset it (the viewer clears zoom when the page changes) and
 * so the pager can tell whether a horizontal drag belongs to panning or to paging.
 */
@Composable
internal fun ZoomableSurface(
    key: Any,
    scale: Float,
    offset: Offset,
    onTransform: (scale: Float, offset: Offset) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    // The pointerInput coroutines below outlive individual recompositions (their key never
    // changes), so reading `scale`/`offset` directly would capture the values from the
    // composition that launched them and never see an update. The OCR selection box has the
    // same hazard and solves it the same way.
    val latestScale by rememberUpdatedState(scale)
    val latestOffset by rememberUpdatedState(offset)
    val latestOnTransform by rememberUpdatedState(onTransform)

    // Only the double-tap jump is animated; pinch and pan must track the finger exactly.
    var animateTransform by remember { mutableStateOf(false) }
    val duration = if (animateTransform) 150 else 0
    val animatedScale by animateFloatAsState(scale, tween(duration), label = "photoScale")
    val animatedOffsetX by animateFloatAsState(offset.x, tween(duration), label = "photoOffsetX")
    val animatedOffsetY by animateFloatAsState(offset.y, tween(duration), label = "photoOffsetY")

    Box(
        modifier = modifier
            .onSizeChanged { containerSize = it }
            // Tap detection is attached first so a quick double-tap is claimed here rather than
            // being swallowed by the transform detector below.
            .pointerInput(key) {
                detectTapGestures(
                    onDoubleTap = { tapPosition ->
                        animateTransform = true
                        if (latestScale > MIN_SCALE) {
                            latestOnTransform(MIN_SCALE, Offset.Zero)
                        } else {
                            latestOnTransform(
                                DOUBLE_TAP_SCALE,
                                latestOffset
                                    .zoomedAround(
                                        tapPosition,
                                        containerSize,
                                        fromScale = MIN_SCALE,
                                        toScale = DOUBLE_TAP_SCALE,
                                    )
                                    .clampedToBounds(containerSize, DOUBLE_TAP_SCALE),
                            )
                        }
                    },
                )
            }
            .pointerInput(key) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    animateTransform = false
                    val currentScale = latestScale
                    val newScale = (currentScale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                    latestOnTransform(
                        newScale,
                        latestOffset
                            .zoomedAround(centroid, containerSize, fromScale = currentScale, toScale = newScale)
                            .plus(pan)
                            .clampedToBounds(containerSize, newScale),
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = animatedScale
                    scaleY = animatedScale
                    translationX = animatedOffsetX
                    translationY = animatedOffsetY
                },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

/**
 * Re-anchors [this] offset so the content under [focus] stays put while the scale changes from
 * [fromScale] to [toScale].
 *
 * The layer scales about the container's centre, so with `v` the focus point relative to that
 * centre, the fixed-point condition works out to `v - (v - offset) * (toScale / fromScale)`.
 */
internal fun Offset.zoomedAround(
    focus: Offset,
    containerSize: IntSize,
    fromScale: Float,
    toScale: Float,
): Offset {
    if (containerSize == IntSize.Zero || fromScale == 0f) return this
    val center = Offset(containerSize.width / 2f, containerSize.height / 2f)
    val v = focus - center
    val ratio = toScale / fromScale
    return v - (v - this) * ratio
}

/** Keeps the scaled content covering the container, so panning can't drag in empty space. */
internal fun Offset.clampedToBounds(containerSize: IntSize, scale: Float): Offset {
    val maxX = abs(containerSize.width * (scale - 1f)) / 2f
    val maxY = abs(containerSize.height * (scale - 1f)) / 2f
    return Offset(x.coerceIn(-maxX, maxX), y.coerceIn(-maxY, maxY))
}

@Composable
private fun TopBar(onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .statusBarsPadding()
            .height(BarHeight),
        contentAlignment = Alignment.CenterEnd,
    ) {
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.cd_close_photo_viewer),
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun Counter(current: Int, total: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black)
            .navigationBarsPadding()
            .height(BarHeight),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.photo_viewer_counter, current, total),
            style = MaterialTheme.typography.bodyMedium.merge(
                TextStyle(fontFeatureSettings = "tnum"),
            ),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
