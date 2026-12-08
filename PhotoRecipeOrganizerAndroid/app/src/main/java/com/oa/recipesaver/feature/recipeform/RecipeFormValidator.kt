package com.oa.recipesaver.feature.recipeform

import com.oa.recipesaver.domain.model.PhotoSlot

/** Outcome of validating the form. Both flags are independent (`09-behavior-contracts.md` §B1). */
data class ValidationResult(
    val titleError: Boolean = false,
    val photosError: Boolean = false,
) {
    val isValid: Boolean get() = !titleError && !photosError
}

/**
 * Pure form validation, kept separate from the ViewModel so it can be unit-tested directly —
 * the same seam iOS gets from `RecipeFormValidator`.
 *
 * Notes, meal type and ingredients are never validated, and the **cover photo is not required**.
 */
class RecipeFormValidator {

    fun validate(title: String, recipePhotos: List<PhotoSlot>) = ValidationResult(
        // Whitespace-only titles are invalid, so trim before checking.
        titleError = title.trim().isEmpty(),
        photosError = recipePhotos.isEmpty(),
    )
}
