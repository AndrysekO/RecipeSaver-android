package com.oa.recipesaver.data.photo

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

private const val CAPTURES_DIR = "captures"

/**
 * Creates the file a camera capture will be written into and returns a shareable `content://`
 * URI for it.
 *
 * Captures go to the **cache** directory: they are a staging area, not storage. The form later
 * runs them through [ImageProcessor] and writes the processed result into `filesDir/photos`, so
 * the original is disposable and the OS may evict it whenever it likes.
 */
fun createImageCaptureUri(context: Context): Uri {
    val dir = File(context.cacheDir, CAPTURES_DIR).apply { mkdirs() }
    val file = File(dir, "${UUID.randomUUID()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
}
