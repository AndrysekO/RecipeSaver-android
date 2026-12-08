package com.oa.recipesaver.fakes

import com.oa.recipesaver.domain.repository.ShoppingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/**
 * In-memory [ShoppingRepository] for ViewModel tests. Mirrors the real implementation's
 * invariant that removing a recipe also drops its ticks.
 */
class FakeShoppingRepository(
    cartRecipeIds: Set<String> = emptySet(),
) : ShoppingRepository {

    private val cart = MutableStateFlow(cartRecipeIds)

    /** `"<recipeId>|<ingredientId>"`, matching the real storage shape. */
    private val ticked = MutableStateFlow(emptySet<String>())

    override fun observeCartRecipeIds(): Flow<Set<String>> = cart.asStateFlow()

    override fun observeTickedIngredientIds(): Flow<Set<Long>> =
        ticked.map { entries -> entries.mapNotNullTo(mutableSetOf()) { it.substringAfter('|').toLongOrNull() } }

    override suspend fun addRecipe(recipeId: String) {
        cart.value = cart.value + recipeId
    }

    override suspend fun removeRecipe(recipeId: String) {
        cart.value = cart.value - recipeId
        ticked.value = ticked.value.filterNotTo(mutableSetOf()) { it.startsWith("$recipeId|") }
    }

    override suspend fun isInCart(recipeId: String): Boolean = recipeId in cart.value

    override suspend fun clearAll() {
        cart.value = emptySet()
        ticked.value = emptySet()
    }

    override suspend fun toggleIngredient(recipeId: String, ingredientId: Long) {
        val entry = "$recipeId|$ingredientId"
        ticked.value = if (entry in ticked.value) ticked.value - entry else ticked.value + entry
    }

    override suspend fun isIngredientTicked(recipeId: String, ingredientId: Long): Boolean =
        "$recipeId|$ingredientId" in ticked.value
}
