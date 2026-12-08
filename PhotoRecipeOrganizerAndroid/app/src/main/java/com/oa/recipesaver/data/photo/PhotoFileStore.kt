package com.oa.recipesaver.data.photo

import android.content.Context
import android.net.Uri
import com.oa.recipesaver.domain.photo.PhotoStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

private const val PHOTOS_DIR = "photos"

/**
 * Owns the app's photo directory: processes picked images and writes them to internal storage
 * as `photos/<uuid>.<ext>`, which is the relative path Room stores.
 */
@Singleton
class PhotoFileStore @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val imageProcessor: ImageProcessor,
) : PhotoStore {

    /**
     * Processes [uri] — upright, capped to [maxPixelSize], re-encoded — and stores the result.
     *
     * Returns null if the image could not be decoded or written, which the caller treats as
     * "this photo didn't make it" rather than failing the whole save.
     */
    override suspend fun savePhoto(uri: Uri, maxPixelSize: Int): File? {
        val encoded = imageProcessor.process(uri, maxPixelSize) ?: return null
        return withContext(Dispatchers.IO) {
            val file = File(photosDir(), "${UUID.randomUUID()}.${encoded.extension}")
            runCatching {
                file.writeBytes(encoded.bytes)
                file
            }.getOrNull()
        }
    }

    private fun photosDir(): File = File(context.filesDir, PHOTOS_DIR).apply { mkdirs() }
}
