package com.oa.recipesaver.fakes

import android.net.Uri
import com.oa.recipesaver.domain.photo.PhotoStore
import kotlinx.coroutines.CompletableDeferred
import java.io.File

/**
 * In-memory [PhotoStore] that records what it was asked to save instead of touching bitmaps.
 *
 * Recording the `maxPixelSize` is the point: it is how a test can tell that covers were capped
 * at 512 while recipe photos followed the Image Quality setting.
 */
class FakePhotoStore : PhotoStore {

    data class SaveRequest(val uri: Uri, val maxPixelSize: Int)

    val requests = mutableListOf<SaveRequest>()

    /** Set to a pending deferred to hold [savePhoto] open and exercise the re-entrancy guard. */
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun savePhoto(uri: Uri, maxPixelSize: Int): File? {
        requests += SaveRequest(uri, maxPixelSize)
        gate?.await()
        return File("photos/${uri.lastPathSegment ?: "photo"}.jpg")
    }
}
