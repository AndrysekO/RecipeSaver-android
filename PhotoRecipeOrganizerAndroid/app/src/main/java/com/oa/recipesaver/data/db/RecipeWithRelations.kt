package com.oa.recipesaver.data.db

import androidx.room.Embedded
import androidx.room.Relation
import com.oa.recipesaver.data.db.entity.IngredientEntity
import com.oa.recipesaver.data.db.entity.RecipeEntity
import com.oa.recipesaver.data.db.entity.RecipePhotoEntity

data class RecipeWithRelations(
    @Embedded val recipe: RecipeEntity,
    @Relation(parentColumn = "id", entityColumn = "recipeId")
    val photos: List<RecipePhotoEntity>,
    @Relation(parentColumn = "id", entityColumn = "recipeId")
    val ingredients: List<IngredientEntity>,
)
