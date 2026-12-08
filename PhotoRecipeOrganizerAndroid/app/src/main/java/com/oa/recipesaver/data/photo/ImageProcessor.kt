package com.oa.recipesaver.data.photo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** Encoded image bytes plus the file extension they should be stored under. */
data class EncodedImage(val bytes: ByteArray, val extension: String) {
    // Identity is the bytes; data class equals would compare the array reference.
    override fun equals(other: Any?) =
        other is EncodedImage && extension == other.extension && bytes.contentEquals(other.bytes)

    override fun hashCode() = 31 * bytes.contentHashCode() + extension.hashCode()
}

/**
 * Decodes a picked photo upright, downsamples it to a maximum edge length and re-encodes it.
 *
 * Mirrors the iOS `ImageProcessor` pipeline described in `02-data-model.md`: apply EXIF
 * orientation, cap the longest edge, encode at quality 0.4 preferring HEIC.
 */
@Singleton
class ImageProcessor @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {

    /**
     * Returns [uri]'s contents oriented, capped to [maxPixelSize] on its longest edge and
     * re-encoded, or null if the image could not be decoded.
     */
    suspend fun process(uri: Uri, maxPixelSize: Int): EncodedImage? = withContext(Dispatchers.Default) {
        val decoded = decodeOriented(uri, maxPixelSize) ?: return@withContext null
        val scaled = decoded.scaledTo(maxPixelSize)
        try {
            encode(scaled)
        } finally {
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
        }
    }

    /** Decodes at roughly the right size, then rotates/flips per EXIF so the bitmap is upright. */
    private suspend fun decodeOriented(uri: Uri, maxPixelSize: Int): Bitmap? = withContext(Dispatchers.IO) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

        val options = BitmapFactory.Options().apply {
            inSampleSize = inSampleSizeFor(bounds.outWidth, bounds.outHeight, maxPixelSize)
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return@withContext null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        decoded.oriented(orientation)
    }

    private fun Bitmap.oriented(orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return this
        }
        val rotated = Bitmap.createBitmap(this, 0, 0, width, height, matrix, true)
        if (rotated !== this) recycle()
        return rotated
    }

    /** Exact scale down to the cap. Returns `this` untouched when already small enough. */
    private fun Bitmap.scaledTo(maxPixelSize: Int): Bitmap {
        val (targetWidth, targetHeight) = scaledDimensions(width, height, maxPixelSize)
        if (targetWidth == width && targetHeight == height) return this
        return Bitmap.createScaledBitmap(this, targetWidth, targetHeight, true)
    }

    /**
     * Encodes as JPEG at [COMPRESSION_QUALITY].
     *
     * `02-data-model.md` calls for "HEIC where supported (API 28+ `Bitmap.CompressFormat.HEIC`),
     * otherwise JPEG", but that constant does not exist: `Bitmap.CompressFormat` only offers
     * JPEG, PNG and the WEBP variants. Encoding HEIC on Android needs `HeifWriter`/MediaCodec,
     * which writes via a Surface and depends on a device encoder being present — a different
     * pipeline altogether. JPEG is the spec's own stated fallback, so that is what we emit.
     *
     * If smaller files matter more than format parity with iOS, `WEBP_LOSSY` is a drop-in
     * alternative here — Coil reads it happily.
     */
    private fun encode(bitmap: Bitmap): EncodedImage? {
        val bytes = runCatching {
            ByteArrayOutputStream().use { out ->
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, COMPRESSION_QUALITY, out)) {
                    out.toByteArray()
                } else {
                    null
                }
            }
        }.getOrNull()
        return if (bytes != null && bytes.isNotEmpty()) EncodedImage(bytes, "jpg") else null
    }

    companion object {
        /** The cover thumbnail is always 512px, independent of the Image Quality setting (§B4). */
        const val COVER_PHOTO_MAX_PIXEL_SIZE = 512

        /** iOS encodes at 0.4; Android's scale is 0..100. */
        const val COMPRESSION_QUALITY = 40

        /**
         * Power-of-two subsample that gets the decode close to [maxPixelSize] cheaply, without
         * ever landing *below* it — the exact scale afterwards does the rest.
         */
        internal fun inSampleSizeFor(width: Int, height: Int, maxPixelSize: Int): Int {
            if (width <= 0 || height <= 0 || maxPixelSize <= 0) return 1
            var sampleSize = 1
            while (maxOf(width, height) / (sampleSize * 2) >= maxPixelSize) {
                sampleSize *= 2
            }
            return sampleSize
        }

        /**
         * Dimensions capped so the longest edge is at most [maxPixelSize], preserving aspect
         * ratio. **Never upscales** — an image already within the cap is returned unchanged (§B4).
         */
        internal fun scaledDimensions(width: Int, height: Int, maxPixelSize: Int): Pair<Int, Int> {
            val longestEdge = maxOf(width, height)
            if (longestEdge <= maxPixelSize || longestEdge == 0) return width to height
            val ratio = maxPixelSize.toFloat() / longestEdge
            // At least 1px, so an extreme aspect ratio can't collapse an edge to zero.
            return (width * ratio).roundToInt().coerceAtLeast(1) to
                (height * ratio).roundToInt().coerceAtLeast(1)
        }
    }
}
