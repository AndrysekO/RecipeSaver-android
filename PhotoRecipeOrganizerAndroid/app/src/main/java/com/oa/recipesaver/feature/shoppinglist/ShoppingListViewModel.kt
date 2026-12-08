package com.oa.recipesaver.feature.shoppinglist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oa.recipesaver.domain.repository.RecipeRepository
import com.oa.recipesaver.domain.repository.ShoppingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One ticked-or-not ingredient row. */
data class ShoppingListItem(
    val ingredientId: Long,
    val text: String,
    val isTicked: Boolean,
)

/** A cart recipe and the ingredients of it that belong on the shopping list. */
data class ShoppingListGroup(
    val recipeId: String,
    val title: String,
    val items: List<ShoppingListItem>,
)

data class ShoppingListUiState(
    val groups: List<ShoppingListGroup> = emptyList(),
) {
    val isEmpty: Boolean get() = groups.isEmpty()
}

@HiltViewModel
class ShoppingListViewModel @Inject constructor(
    recipeRepository: RecipeRepository,
    private val shoppingRepository: ShoppingRepository,
) : ViewModel() {

    val uiState: StateFlow<ShoppingListUiState> = combine(
        recipeRepository.observeAll(),
        shoppingRepository.observeCartRecipeIds(),
        shoppingRepository.observeTickedIngredientIds(),
    ) { recipes, cartIds, tickedIds ->
        val groups = recipes
            .filter { it.id in cartIds }
            .map { recipe ->
                ShoppingListGroup(
                    recipeId = recipe.id,
                    title = recipe.title,
                    // Ingredients the user unchecked during OCR never reach the list at all.
                    items = recipe.ingredients
                        .filter { it.appearsInShoppingList }
                        .map { ingredient ->
                            ShoppingListItem(
                                ingredientId = ingredient.id,
                                text = ingredient.text,
                                isTicked = ingredient.id in tickedIds,
                            )
                        },
                )
            }
            // iOS renders a cart recipe whose ingredients are all excluded as a bare title with
            // no rows; skipping those is the safe improvement called for in §B12.
            .filter { it.items.isNotEmpty() }

        ShoppingListUiState(groups = groups)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoppingListUiState(),
    )

    fun onItemToggle(recipeId: String, ingredientId: Long) {
        viewModelScope.launch { shoppingRepository.toggleIngredient(recipeId, ingredientId) }
    }

    fun onClearAllConfirmed() {
        viewModelScope.launch { shoppingRepository.clearAll() }
    }
}
