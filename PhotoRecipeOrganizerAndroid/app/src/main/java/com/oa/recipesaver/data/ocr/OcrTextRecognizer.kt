package com.oa.recipesaver.data.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.oa.recipesaver.domain.model.RecognizedTextItem
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Crops the selection area out of the full-resolution source photo and runs on-device OCR on
 * just that crop. Unlike Vision on iOS, ML Kit has no region-of-interest parameter — cropping
 * the bitmap is the Android equivalent, and it needs no Y-axis flip since both [Rect] and
 * [Bitmap] use a top-left origin (Vision's ROI is normalized with a bottom-left origin).
 */
class OcrTextRecognizer @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /** The photo's pixel size, EXIF-orientation corrected so it agrees with [recognizeIngredients]. */
    suspend fun decodeImageSize(uri: Uri): Size? = withContext(Dispatchers.IO) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
        if (options.outWidth <= 0 || options.outHeight <= 0) return@withContext null

        val width = options.outWidth.toFloat()
        val height = options.outHeight.toFloat()
        if (isSidewaysOrientation(readExifOrientation(uri))) Size(height, width) else Size(width, height)
    }

    /**
     * [selectionRect] and [imageFrame] are both in the fitted image's own coordinate space
     * (top-left origin) — the same space the selection box UI operates in.
     */
    suspend fun recognizeIngredients(
        uri: Uri,
        selectionRect: Rect,
        imageFrame: Rect,
    ): List<RecognizedTextItem> = withContext(Dispatchers.Default) {
        val source = loadOrientedBitmap(uri) ?: return@withContext emptyList()
        try {
            val crop = cropForRecognition(source, selectionRect, imageFrame.size)
            try {
                cleanRecognizedText(recognizeRaw(crop))
            } finally {
                crop.recycle()
            }
        } finally {
            source.recycle()
        }
    }

    private suspend fun recognizeRaw(bitmap: Bitmap): String =
        suspendCancellableCoroutine { continuation ->
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { text ->
                    val joined = text.textBlocks.flatMap { it.lines }.joinToString("\n") { it.text }
                    continuation.resume(joined)
                }
                .addOnFailureListener { continuation.resume("") }
        }

    private suspend fun loadOrientedBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        val source = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return@withContext null
        applyExifOrientation(source, readExifOrientation(uri))
    }

    private fun readExifOrientation(uri: Uri): Int =
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

    private fun isSidewaysOrientation(orientation: Int): Boolean =
        orientation == ExifInterface.ORIENTATION_ROTATE_90 || orientation == ExifInterface.ORIENTATION_ROTATE_270

    /** Normalizes EXIF rotation *before* cropping, so the selection rect and the bitmap agree. */
    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    /** Maps the on-screen selection rect to source-bitmap pixels and returns that crop. */
    private fun cropForRecognition(source: Bitmap, selectionRect: Rect, imageFrame: Size): Bitmap {
        val crop = cropRectFor(source.width, source.height, selectionRect, imageFrame)
        return Bitmap.createBitmap(source, crop.left, crop.top, crop.width, crop.height)
    }

    companion object {
        /**
         * Ports the iOS cleanup exactly: trim, drop blanks, then strip everything before the first
         * letter/digit — cookbook ingredient lists are full of leading bullets, dashes, and dots.
         * A line with no letter or digit at all is dropped entirely.
         */
        internal fun cleanRecognizedText(raw: String): List<RecognizedTextItem> =
            raw.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .mapNotNull { line ->
                    val index = line.indexOfFirst { it.isLetterOrDigit() }
                    if (index < 0) null else line.substring(index)
                }
                .map { RecognizedTextItem(text = it) }
                .toList()

        /**
         * The region of the **source bitmap** that the on-screen [selectionRect] covers.
         *
         * [selectionRect] is in the fitted image's own coordinate space (origin at the image's
         * top-left, not the container's) and [imageFrame] is that fitted image's size, so the
         * two only differ by a scale factor.
         *
         * ⚠️ There is deliberately **no Y-axis flip here.** iOS must flip, because Vision's
         * `regionOfInterest` is normalized with a bottom-left origin
         * (`y: 1 - (maxY / height)`). Android's `Rect` and `Bitmap` both use a top-left origin,
         * so copying that line would crop the mirror image of what the user selected — a bug
         * that compiles, never crashes, and returns confident-looking text from the wrong part
         * of the page. `05-ocr-ingredient-scanning.md` calls this the single biggest porting
         * gotcha in the app.
         */
        internal fun cropRectFor(
            sourceWidth: Int,
            sourceHeight: Int,
            selectionRect: Rect,
            imageFrame: Size,
        ): IntRect {
            if (sourceWidth <= 0 || sourceHeight <= 0 ||
                imageFrame.width <= 0f || imageFrame.height <= 0f
            ) {
                return IntRect(0, 0, maxOf(sourceWidth, 1), maxOf(sourceHeight, 1))
            }

            val scaleX = sourceWidth / imageFrame.width
            val scaleY = sourceHeight / imageFrame.height

            // Each edge is clamped so the result always satisfies
            // `0 <= left < right <= sourceWidth` (and the same vertically). Bitmap.createBitmap
            // throws if the crop runs past the source, which a fully out-of-bounds selection
            // would otherwise produce.
            val left = (selectionRect.left * scaleX).roundToInt().coerceIn(0, sourceWidth - 1)
            val top = (selectionRect.top * scaleY).roundToInt().coerceIn(0, sourceHeight - 1)
            val right = (selectionRect.right * scaleX).roundToInt().coerceIn(left + 1, sourceWidth)
            val bottom = (selectionRect.bottom * scaleY).roundToInt().coerceIn(top + 1, sourceHeight)

            return IntRect(left = left, top = top, right = right, bottom = bottom)
        }
    }
}
