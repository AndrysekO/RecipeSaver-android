package com.oa.recipesaver.recipedetail

import androidx.lifecycle.SavedStateHandle
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.fakes.FakeRecipeRepository
import com.oa.recipesaver.fakes.FakeShoppingRepository
import com.oa.recipesaver.fakes.MainDispatcherRule
import com.oa.recipesaver.fakes.ingredient
import com.oa.recipesaver.fakes.recipe
import com.oa.recipesaver.feature.recipedetail.RecipeDetailViewModel
import com.oa.recipesaver.feature.recipedetail.showsNotesButton
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Recipe detail: `09-behavior-contracts.md` §B6 (cart), §B6.1 (OCR auto-add), §B8 (notes button). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RecipeDetailViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val withIngredients = recipe(
        id = "r1",
        ingredients = listOf(ingredient("flour", id = 1L), ingredient("salt", id = 2L)),
    )
    private val withoutIngredients = recipe(id = "r1", ingredients = emptyList())

    private val shopping = FakeShoppingRepository()

    private fun viewModel(stored: com.oa.recipesaver.domain.model.Recipe): RecipeDetailViewModel =
        RecipeDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("recipeId" to "r1")),
            recipeRepository = FakeRecipeRepository(listOf(stored)),
            shoppingRepository = shopping,
        )

    // --- B6: cart toggling ---

    @Test
    fun `toggling adds a recipe that has ingredients`() = runTest {
        val vm = viewModel(withIngredients)
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onCartToggle()
        advanceUntilIdle()

        assertTrue(shopping.isInCart("r1"))
        assertTrue(vm.uiState.value.isInCart)
    }

    @Test
    fun `toggling again removes it`() = runTest {
        val vm = viewModel(withIngredients)
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onCartToggle()
        advanceUntilIdle()
        vm.onCartToggle()
        advanceUntilIdle()

        assertFalse(shopping.isInCart("r1"))
    }

    @Test
    fun `a recipe with no ingredients is never added to the cart`() = runTest {
        val vm = viewModel(withoutIngredients)
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onCartToggle()
        advanceUntilIdle()

        // The screen shows the "Missing Ingredients" dialog instead; the guard is repeated in
        // the ViewModel so a future caller cannot bypass it.
        assertFalse(shopping.isInCart("r1"))
    }

    // --- B6.1: accepting OCR here writes through AND adds to the cart ---

    @Test
    fun `accepting recognized ingredients saves them and adds the recipe to the cart`() = runTest {
        val repository = FakeRecipeRepository(listOf(withoutIngredients))
        val vm = RecipeDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("recipeId" to "r1")),
            recipeRepository = repository,
            shoppingRepository = shopping,
        )
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onIngredientsRecognized(
            listOf(
                RecognizedTextItem(text = "400g spaghetti", isSelected = true),
                RecognizedTextItem(text = "salt", isSelected = false),
            ),
        )
        advanceUntilIdle()

        val saved = repository.recipes.single().ingredients
        assertEquals(listOf("400g spaghetti", "salt"), saved.map { it.text })
        assertEquals(listOf(true, false), saved.map { it.appearsInShoppingList })
        assertTrue("the cart-add is the intentional side effect", shopping.isInCart("r1"))
    }

    @Test
    fun `accepting an empty result clears the ingredients`() = runTest {
        val repository = FakeRecipeRepository(listOf(withIngredients))
        val vm = RecipeDetailViewModel(
            savedStateHandle = SavedStateHandle(mapOf("recipeId" to "r1")),
            recipeRepository = repository,
            shoppingRepository = shopping,
        )
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onIngredientsRecognized(emptyList())
        advanceUntilIdle()

        assertTrue(repository.recipes.single().ingredients.isEmpty())
    }

    // --- B8: notes button visibility ---

    @Test
    fun `no notes and no ingredients hides the button`() {
        assertFalse(recipe(notes = null, ingredients = emptyList()).showsNotesButton)
    }

    @Test
    fun `ingredients alone show the button`() {
        assertTrue(
            recipe(notes = null, ingredients = listOf(ingredient("flour"))).showsNotesButton,
        )
    }

    @Test
    fun `notes alone show the button`() {
        assertTrue(recipe(notes = "Bake 20m", ingredients = emptyList()).showsNotesButton)
    }

    @Test
    fun `an empty or blank note counts as no notes`() {
        assertFalse(recipe(notes = "", ingredients = emptyList()).showsNotesButton)
        assertFalse(recipe(notes = "   ", ingredients = emptyList()).showsNotesButton)
    }
}
