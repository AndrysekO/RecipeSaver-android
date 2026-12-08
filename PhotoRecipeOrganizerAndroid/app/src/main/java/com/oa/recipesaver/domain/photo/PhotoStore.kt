package com.oa.recipesaver.domain.photo

import android.net.Uri
import java.io.File

/**
 * Stores picked or captured photos into the app's own storage.
 *
 * An interface so the recipe form can be unit-tested without decoding real bitmaps, and so the
 * ViewModels depend on the domain rather than on the data layer — the same seam the repositories
 * already use.
 */
interface PhotoStore {

    /**
     * Processes [uri] — upright, capped to [maxPixelSize] on its longest edge, re-encoded — and
     * stores the result, returning the stored file or null if it could not be read or written.
     */
    suspend fun savePhoto(uri: Uri, maxPixelSize: Int): File?
}
