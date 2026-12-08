package com.oa.recipesaver.domain.model

import java.io.File

data class NewRecipe(
    val id: String,
    val title: String,
    val mealType: MealType,
    val notes: String?,
    val createdAt: Long,
    val coverPhotoFile: File?,
    val recipePhotoFiles: List<File>,
    val ingredients: List<NewIngredient> = emptyList(),
)
