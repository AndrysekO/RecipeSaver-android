package com.oa.recipesaver.domain.model

data class Recipe(
    val id: String,
    val title: String,
    val mealType: MealType,
    val notes: String?,
    val createdAt: Long,
    val coverPhoto: RecipePhoto?,
    val photos: List<RecipePhoto>,
    val ingredients: List<Ingredient>,
)
