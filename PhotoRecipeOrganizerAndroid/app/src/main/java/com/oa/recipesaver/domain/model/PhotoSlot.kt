package com.oa.recipesaver.domain.model

import android.net.Uri
import java.io.File

/**
 * A photo occupying a slot in the recipe form.
 *
 * Edit mode pre-fills with [Existing] slots pointing at files already on disk; anything the user
 * picks afterwards is [New]. Keeping the two apart lets the save path copy only what is actually
 * new — iOS re-encodes every photo on edit, which is slow and lossy (`09-behavior-contracts.md`
 * defect #4).
 */
sealed interface PhotoSlot {

    /** What Coil should load — both `File` and `Uri` are valid `AsyncImage` models. */
    val model: Any

    data class Existing(val file: File) : PhotoSlot {
        override val model: Any get() = file
    }

    data class New(val uri: Uri) : PhotoSlot {
        override val model: Any get() = uri
    }
}
