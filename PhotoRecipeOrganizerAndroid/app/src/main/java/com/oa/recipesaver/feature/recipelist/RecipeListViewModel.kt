package com.oa.recipesaver.feature.recipelist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.model.Recipe
import com.oa.recipesaver.domain.repository.RecipeRepository
import com.oa.recipesaver.domain.repository.ShoppingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

data class RecipeListUiState(
    /** Already filtered — the grid renders this as-is. */
    val recipes: List<Recipe> = emptyList(),
    val searchText: String = "",
    val selectedMealTypeFilter: MealType? = null,
    /**
     * True when the user has no recipes **at all**, as opposed to a search or filter matching
     * none. The two get different empty states (§B12).
     */
    val isEmpty: Boolean = false,
)

sealed interface RecipeListNavigationEvent {
    data object AddRecipe : RecipeListNavigationEvent
}

private data class ListFilters(val searchText: String = "", val mealType: MealType? = null)

@HiltViewModel
class RecipeListViewModel @Inject constructor(
    recipeRepository: RecipeRepository,
    shoppingRepository: ShoppingRepository,
) : ViewModel() {

    private val filters = MutableStateFlow(ListFilters())

    val uiState: StateFlow<RecipeListUiState> = combine(
        recipeRepository.observeAll(),
        shoppingRepository.observeCartRecipeIds(),
        filters,
    ) { recipes, cartIds, activeFilters ->
        RecipeListUiState(
            recipes = filterRecipes(
                recipes = recipes,
                searchText = activeFilters.searchText,
                mealTypeFilter = activeFilters.mealType,
                cartRecipeIds = cartIds,
            ),
            searchText = activeFilters.searchText,
            selectedMealTypeFilter = activeFilters.mealType,
            isEmpty = recipes.isEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RecipeListUiState(),
    )

    private val _navigationEvents = Channel<RecipeListNavigationEvent>(Channel.BUFFERED)
    val navigationEvents = _navigationEvents.receiveAsFlow()

    fun onSearchTextChange(text: String) {
        filters.update { it.copy(searchText = text) }
    }

    /**
     * Filter chips allow deselection: tapping the active chip clears the filter. (The recipe
     * form's chips deliberately do not — see §B3.)
     */
    fun onMealTypeFilterClick(mealType: MealType) {
        filters.update { it.copy(mealType = if (it.mealType == mealType) null else mealType) }
    }

    fun onAddRecipeClick() {
        _navigationEvents.trySend(RecipeListNavigationEvent.AddRecipe)
    }
}
