package com.oa.recipesaver.domain.model

import java.io.File

/**
 * A full replacement of an existing recipe's editable content.
 *
 * `createdAt` is deliberately absent: an edit preserves it, so the repository reads the stored
 * value rather than letting a caller overwrite it (`02-data-model.md` — "Update a recipe").
 * Photo and ingredient sets are replaced wholesale, never merged.
 */
data class UpdatedRecipe(
    val id: String,
    val title: String,
    val mealType: MealType,
    val notes: String?,
    val coverPhotoFile: File?,
    val recipePhotoFiles: List<File>,
    val ingredients: List<NewIngredient> = emptyList(),
)
