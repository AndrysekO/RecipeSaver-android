package com.oa.recipesaver.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * Cart membership and per-ingredient tick state for the shopping list.
 *
 * Android port of iOS's `ShoppingManaging`, with two deliberate differences:
 * - reads are `Flow`s rather than imperative getters, so screens update themselves;
 * - ticks are keyed by `Ingredient.id`, not by ingredient text.
 */
interface ShoppingRepository {

    /** Ids of recipes currently in the cart. */
    fun observeCartRecipeIds(): Flow<Set<String>>

    /**
     * Ids of ingredient rows the user has ticked off.
     *
     * Flat rather than grouped by recipe because `ingredients.id` is a globally unique
     * autoincrement key — a row is ticked or it isn't, and the shopping list only ever asks
     * about ingredients it is already rendering under a known recipe.
     */
    fun observeTickedIngredientIds(): Flow<Set<Long>>

    suspend fun addRecipe(recipeId: String)

    /** Removes the recipe from the cart **and** discards its ticked ingredients. */
    suspend fun removeRecipe(recipeId: String)

    suspend fun isInCart(recipeId: String): Boolean

    /** Empties the cart and every tick. Backs the shopping list's "Clear All". */
    suspend fun clearAll()

    suspend fun toggleIngredient(recipeId: String, ingredientId: Long)

    suspend fun isIngredientTicked(recipeId: String, ingredientId: Long): Boolean
}
