package com.oa.recipesaver.feature.recipedetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.oa.recipesaver.domain.model.NewIngredient
import com.oa.recipesaver.domain.model.Recipe
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.domain.repository.RecipeRepository
import com.oa.recipesaver.domain.repository.ShoppingRepository
import com.oa.recipesaver.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RecipeDetailUiState(
    val recipe: Recipe? = null,
    val isLoading: Boolean = true,
    val isInCart: Boolean = false,
)

sealed interface RecipeDetailNavigationEvent {
    data object DeleteSuccess : RecipeDetailNavigationEvent
}

@HiltViewModel
class RecipeDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val recipeRepository: RecipeRepository,
    private val shoppingRepository: ShoppingRepository,
) : ViewModel() {

    private val recipeId: String = savedStateHandle.toRoute<Route.RecipeDetail>().recipeId

    val uiState: StateFlow<RecipeDetailUiState> = combine(
        recipeRepository.observeById(recipeId),
        shoppingRepository.observeCartRecipeIds(),
    ) { recipe, cartIds ->
        RecipeDetailUiState(recipe = recipe, isLoading = false, isInCart = recipeId in cartIds)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecipeDetailUiState(),
    )

    private val _navigationEvents = Channel<RecipeDetailNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    /**
     * Callers must not invoke this when the recipe has no ingredients — that case shows the
     * "Missing Ingredients" dialog instead of toggling (`09-behavior-contracts.md` §B6). The
     * guard is repeated here so the rule survives a future caller that forgets it.
     */
    fun onCartToggle() {
        val recipe = uiState.value.recipe ?: return
        if (recipe.ingredients.isEmpty()) return
        viewModelScope.launch {
            if (uiState.value.isInCart) {
                shoppingRepository.removeRecipe(recipeId)
            } else {
                shoppingRepository.addRecipe(recipeId)
            }
        }
    }

    /**
     * Commits the OCR result reached from this screen.
     *
     * The recipe is **auto-added to the cart** as a deliberate side effect: the user only got
     * here by tapping the cart button on a recipe with no ingredients, so adding it was the
     * intent all along (`09-behavior-contracts.md` §B6.1). Accepting OCR from the recipe *form*
     * does not touch the cart.
     */
    fun onIngredientsRecognized(items: List<RecognizedTextItem>) {
        viewModelScope.launch {
            recipeRepository.replaceIngredients(
                recipeId = recipeId,
                ingredients = items.map {
                    NewIngredient(text = it.text, appearsInShoppingList = it.isSelected)
                },
            )
            shoppingRepository.addRecipe(recipeId)
        }
    }

    fun onDeleteConfirmed() {
        viewModelScope.launch {
            recipeRepository.delete(recipeId)
            _navigationEvents.send(RecipeDetailNavigationEvent.DeleteSuccess)
        }
    }
}
