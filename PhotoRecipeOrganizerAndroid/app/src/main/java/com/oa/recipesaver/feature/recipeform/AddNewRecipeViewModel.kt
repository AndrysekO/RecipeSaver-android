package com.oa.recipesaver.feature.recipeform

import androidx.lifecycle.SavedStateHandle
import androidx.navigation.toRoute
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.photo.PhotoStore
import com.oa.recipesaver.domain.model.NewIngredient
import com.oa.recipesaver.domain.model.NewRecipe
import com.oa.recipesaver.domain.repository.RecipeRepository
import com.oa.recipesaver.domain.repository.SettingsRepository
import com.oa.recipesaver.navigation.Route
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.util.UUID
import javax.inject.Inject

/** Form in ADD mode: the primary button inserts a brand new recipe. */
@HiltViewModel
class AddNewRecipeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    recipeRepository: RecipeRepository,
    photoStore: PhotoStore,
    settingsRepository: SettingsRepository,
) : RecipeFormViewModel(
    recipeRepository = recipeRepository,
    photoStore = photoStore,
    settingsRepository = settingsRepository,
    mode = RecipeFormMode.ADD,
    // Carried from the recipe list's photo-source sheet, so the first photo-card tap goes
    // straight to the source the user already chose.
    photoSource = savedStateHandle.toRoute<Route.RecipeForm>().photoSource,
) {

    override suspend fun persist(
        state: RecipeFormUiState,
        coverPhotoFile: File?,
        recipePhotoFiles: List<File>,
        ingredients: List<NewIngredient>,
    ) {
        recipeRepository.insert(
            NewRecipe(
                id = UUID.randomUUID().toString(),
                title = state.title.trim(),
                mealType = state.selectedMealType ?: MealType.OTHER,
                notes = state.notes.trim().ifBlank { null },
                createdAt = System.currentTimeMillis(),
                coverPhotoFile = coverPhotoFile,
                recipePhotoFiles = recipePhotoFiles,
                ingredients = ingredients,
            ),
        )
    }
}
