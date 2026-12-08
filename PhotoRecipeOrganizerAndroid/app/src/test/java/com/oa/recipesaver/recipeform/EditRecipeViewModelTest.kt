package com.oa.recipesaver.recipeform

import androidx.lifecycle.SavedStateHandle
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.model.PhotoSlot
import com.oa.recipesaver.fakes.FakePhotoStore
import com.oa.recipesaver.fakes.FakeRecipeRepository
import com.oa.recipesaver.fakes.FakeSettingsRepository
import com.oa.recipesaver.fakes.MainDispatcherRule
import com.oa.recipesaver.fakes.ingredient
import com.oa.recipesaver.fakes.photo
import com.oa.recipesaver.fakes.recipe
import com.oa.recipesaver.feature.recipeform.EditRecipeViewModel
import com.oa.recipesaver.feature.recipeform.RecipeFormMode
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Edit-mode prefill and update: `09-behavior-contracts.md` §B7 (full replace), §B9 (notes). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EditRecipeViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val photos = FakePhotoStore()
    private val settings = FakeSettingsRepository()

    private fun viewModel(stored: com.oa.recipesaver.domain.model.Recipe): Pair<EditRecipeViewModel, FakeRecipeRepository> {
        val repository = FakeRecipeRepository(listOf(stored))
        return EditRecipeViewModel(
            savedStateHandle = SavedStateHandle(mapOf("recipeId" to stored.id)),
            recipeRepository = repository,
            photoStore = photos,
            settingsRepository = settings,
        ) to repository
    }

    @Test
    fun `the form opens in EDIT mode`() = runTest {
        val (vm, _) = viewModel(recipe())
        advanceUntilIdle()
        assertEquals(RecipeFormMode.EDIT, vm.uiState.value.mode)
    }

    @Test
    fun `title, meal type and notes are pre-filled`() = runTest {
        val (vm, _) = viewModel(
            recipe(title = "Carbonara", mealType = MealType.MAIN_DISH, notes = "Serve hot"),
        )
        advanceUntilIdle()

        assertEquals("Carbonara", vm.uiState.value.title)
        assertEquals(MealType.MAIN_DISH, vm.uiState.value.selectedMealType)
        assertEquals("Serve hot", vm.uiState.value.notes)
    }

    @Test
    fun `null notes become an empty string for the text field`() = runTest {
        val (vm, _) = viewModel(recipe(notes = null))
        advanceUntilIdle()

        // §B9: stored as null, shown as "" so the field is not rendered with the word "null".
        assertEquals("", vm.uiState.value.notes)
    }

    @Test
    fun `existing ingredients seed the recognized list with their selection preserved`() = runTest {
        val (vm, _) = viewModel(
            recipe(
                ingredients = listOf(
                    ingredient("flour", id = 1L, appearsInShoppingList = true),
                    ingredient("salt", id = 2L, appearsInShoppingList = false),
                ),
            ),
        )
        advanceUntilIdle()

        assertEquals(listOf("flour", "salt"), vm.uiState.value.ingredients.map { it.text })
        assertEquals(listOf(true, false), vm.uiState.value.ingredients.map { it.isSelected })
    }

    @Test
    fun `an edit keeps the original id and createdAt`() = runTest {
        val original = recipe(id = "r1", title = "Old", createdAt = 12_345)
        val (vm, repository) = viewModel(original)
        advanceUntilIdle()

        vm.onTitleChange("New")
        vm.onRecipePhotosSelected(listOf(android.net.Uri.parse("content://media/p1")))
        vm.onSubmitClick()
        advanceUntilIdle()

        val saved = repository.recipes.single()
        assertEquals("r1", saved.id)
        assertEquals("New", saved.title)
        assertEquals("createdAt must survive an edit", 12_345L, saved.createdAt)
    }

    @Test
    fun `existing photos are reused rather than re-processed`() = runTest {
        val stored = recipe(id = "r1")
        val (vm, _) = viewModel(stored)
        advanceUntilIdle()
        // Give it an existing slot, as the prefill would for a recipe with photos.
        vm.onRecipePhotosSelected(listOf(android.net.Uri.parse("content://media/new")))
        val before = photos.requests.size

        vm.onSubmitClick()
        advanceUntilIdle()

        // Only the newly picked photo hits the store; §09 defect #4 is about not re-encoding
        // untouched ones.
        assertEquals(before + 1, photos.requests.size)
        assertTrue(photos.requests.all { it.uri.lastPathSegment == "new" })
    }

    @Test
    fun `replacing ingredients is a full replace, not a merge`() = runTest {
        val (vm, repository) = viewModel(
            recipe(id = "r1", ingredients = listOf(ingredient("old", id = 1L))),
        )
        advanceUntilIdle()

        vm.onTitleChange("Carbonara")
        vm.onRecipePhotosSelected(listOf(android.net.Uri.parse("content://media/p1")))
        vm.onIngredientsRecognized(
            listOf(com.oa.recipesaver.domain.model.RecognizedTextItem(text = "new")),
        )
        vm.onSubmitClick()
        advanceUntilIdle()

        assertEquals(listOf("new"), repository.recipes.single().ingredients.map { it.text })
    }

    @Test
    fun `pre-filled photos are reused byte-identical and never re-processed`() = runTest {
        val (vm, repository) = viewModel(
            recipe(id = "r1", photos = listOf(photo("photos/kept.jpg"))),
        )
        advanceUntilIdle()

        // The prefill turns stored photos into Existing slots.
        assertEquals(
            listOf(PhotoSlot.Existing(java.io.File("photos/kept.jpg"))),
            vm.uiState.value.recipePhotos,
        )

        vm.onTitleChange("Carbonara")
        vm.onSubmitClick()
        advanceUntilIdle()

        // §09 defect #4: iOS re-encodes every photo on edit. An untouched one must not be
        // handed to the photo store at all.
        assertTrue("an untouched photo must not be re-processed", photos.requests.isEmpty())
        assertEquals("Carbonara", repository.recipes.single().title)
    }
}
