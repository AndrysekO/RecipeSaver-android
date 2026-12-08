package com.oa.recipesaver.data.repository

import com.oa.recipesaver.data.prefs.AppPreferences
import com.oa.recipesaver.data.prefs.AppPreferences.Companion.tickKey
import com.oa.recipesaver.data.prefs.AppPreferences.Companion.tickedIngredientId
import com.oa.recipesaver.domain.repository.ShoppingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ShoppingRepositoryImpl @Inject constructor(
    private val preferences: AppPreferences,
) : ShoppingRepository {

    override fun observeCartRecipeIds(): Flow<Set<String>> = preferences.cartRecipeIds

    override fun observeTickedIngredientIds(): Flow<Set<Long>> =
        preferences.tickedIngredients.map { entries ->
            entries.mapNotNullTo(mutableSetOf()) { it.tickedIngredientId() }
        }

    override suspend fun addRecipe(recipeId: String) = preferences.addCartRecipe(recipeId)

    override suspend fun removeRecipe(recipeId: String) = preferences.removeCartRecipe(recipeId)

    override suspend fun isInCart(recipeId: String): Boolean =
        recipeId in preferences.cartRecipeIds.first()

    override suspend fun clearAll() = preferences.clearShoppingList()

    override suspend fun toggleIngredient(recipeId: String, ingredientId: Long) =
        preferences.toggleTickedIngredient(recipeId, ingredientId)

    override suspend fun isIngredientTicked(recipeId: String, ingredientId: Long): Boolean =
        tickKey(recipeId, ingredientId) in preferences.tickedIngredients.first()
}
