package com.oa.recipesaver.domain.repository

import com.oa.recipesaver.domain.model.NewIngredient
import com.oa.recipesaver.domain.model.NewRecipe
import com.oa.recipesaver.domain.model.Recipe
import com.oa.recipesaver.domain.model.UpdatedRecipe
import kotlinx.coroutines.flow.Flow

interface RecipeRepository {
    fun observeAll(): Flow<List<Recipe>>
    fun observeById(id: String): Flow<Recipe?>
    suspend fun getById(id: String): Recipe?
    suspend fun getByIds(ids: Set<String>): List<Recipe>
    suspend fun insert(recipe: NewRecipe): String
    suspend fun update(recipe: UpdatedRecipe)
    suspend fun delete(id: String)
    suspend fun replaceIngredients(recipeId: String, ingredients: List<NewIngredient>)
}
