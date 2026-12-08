package com.oa.recipesaver.feature.recipeform

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.photo.PhotoStore
import com.oa.recipesaver.domain.model.NewIngredient
import com.oa.recipesaver.domain.model.PhotoSlot
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.domain.model.UpdatedRecipe
import com.oa.recipesaver.domain.repository.RecipeRepository
import com.oa.recipesaver.domain.repository.SettingsRepository
import com.oa.recipesaver.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

/**
 * Form in EDIT mode: pre-fills from the stored recipe and the primary button updates it in place,
 * keeping the original id and `createdAt`.
 */
@HiltViewModel
class EditRecipeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    recipeRepository: RecipeRepository,
    photoStore: PhotoStore,
    settingsRepository: SettingsRepository,
) : RecipeFormViewModel(recipeRepository, photoStore, settingsRepository, RecipeFormMode.EDIT) {

    private val recipeId: String = requireNotNull(savedStateHandle.toRoute<Route.RecipeForm>().recipeId) {
        "EditRecipeViewModel requires a recipeId on the route"
    }

    init {
        viewModelScope.launch {
            val recipe = recipeRepository.getById(recipeId) ?: return@launch
            _uiState.update { state ->
                state.copy(
                    title = recipe.title,
                    selectedMealType = recipe.mealType,
                    notes = recipe.notes.orEmpty(),
                    coverPhoto = recipe.coverPhoto?.let { PhotoSlot.Existing(it.file) },
                    recipePhotos = recipe.photos.map { PhotoSlot.Existing(it.file) },
                    // Existing ingredients seed the OCR item list so the "Recognized Ingredients"
                    // card shows them, and so re-saving without re-scanning keeps them.
                    ingredients = recipe.ingredients.map {
                        RecognizedTextItem(text = it.text, isSelected = it.appearsInShoppingList)
                    },
                )
            }
        }
    }

    override suspend fun persist(
        state: RecipeFormUiState,
        coverPhotoFile: File?,
        recipePhotoFiles: List<File>,
        ingredients: List<NewIngredient>,
    ) {
        recipeRepository.update(
            UpdatedRecipe(
                id = recipeId,
                title = state.title.trim(),
                mealType = state.selectedMealType ?: MealType.OTHER,
                notes = state.notes.trim().ifBlank { null },
                coverPhotoFile = coverPhotoFile,
                recipePhotoFiles = recipePhotoFiles,
                ingredients = ingredients,
            ),
        )
    }
}
