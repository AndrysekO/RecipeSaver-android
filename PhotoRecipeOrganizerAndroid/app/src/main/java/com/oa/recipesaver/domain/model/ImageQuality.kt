package com.oa.recipesaver.domain.model

/**
 * Resolution cap applied to newly saved **recipe** photos.
 *
 * The cover photo is always 512px regardless of this setting, and existing photos are never
 * re-encoded — the value is read at save time, not when the form opens
 * (`09-behavior-contracts.md` §B13).
 */
enum class ImageQuality(val maxPixelSize: Int) {
    REGULAR(1280),
    HIGH(2400),
    ;

    companion object {
        val DEFAULT = REGULAR

        /** Unknown or corrupt stored values fall back to [DEFAULT] rather than throwing. */
        fun fromStoredValue(value: String?): ImageQuality =
            entries.firstOrNull { it.storedValue == value } ?: DEFAULT
    }

    /** Lowercase name, matching the `"regular"` / `"high"` values iOS persists. */
    val storedValue: String get() = name.lowercase()
}
