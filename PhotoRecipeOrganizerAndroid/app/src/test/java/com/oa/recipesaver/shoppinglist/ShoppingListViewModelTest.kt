package com.oa.recipesaver.shoppinglist

import com.oa.recipesaver.fakes.FakeRecipeRepository
import com.oa.recipesaver.fakes.FakeShoppingRepository
import com.oa.recipesaver.fakes.MainDispatcherRule
import com.oa.recipesaver.fakes.ingredient
import com.oa.recipesaver.fakes.recipe
import com.oa.recipesaver.feature.shoppinglist.ShoppingListViewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Shopping list content and ticking: `09-behavior-contracts.md` §B6, §B7, §B12. */
class ShoppingListViewModelTest {

    @get:Rule val mainDispatcherRule = MainDispatcherRule()

    private val carbonara = recipe(
        id = "r1",
        title = "Carbonara",
        createdAt = 2_000,
        ingredients = listOf(
            ingredient("flour", id = 1L, appearsInShoppingList = true),
            ingredient("salt", id = 2L, appearsInShoppingList = false),
        ),
    )
    private val soup = recipe(
        id = "r2",
        title = "Polévka",
        createdAt = 1_000,
        ingredients = listOf(ingredient("water", id = 3L, appearsInShoppingList = true)),
    )
    private val allUnselected = recipe(
        id = "r3",
        title = "Empty",
        createdAt = 500,
        ingredients = listOf(ingredient("nothing", id = 4L, appearsInShoppingList = false)),
    )

    private val shopping = FakeShoppingRepository()
    private val recipes = FakeRecipeRepository(listOf(carbonara, soup, allUnselected))
    private fun viewModel() = ShoppingListViewModel(recipes, shopping)

    // --- B6/B7: what appears ---

    @Test
    fun `an empty cart yields no groups`() = runTest {
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertTrue(vm.uiState.value.groups.isEmpty())
        assertTrue(vm.uiState.value.isEmpty)
    }

    @Test
    fun `only recipes in the cart are grouped`() = runTest {
        shopping.addRecipe("r1")
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(listOf("Carbonara"), vm.uiState.value.groups.map { it.title })
    }

    @Test
    fun `unselected ingredients never reach the shopping list`() = runTest {
        shopping.addRecipe("r1")
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // "salt" was unchecked during OCR, so it is stored but not shown here.
        assertEquals(listOf("flour"), vm.uiState.value.groups.single().items.map { it.text })
    }

    @Test
    fun `a cart recipe whose ingredients are all unselected is skipped entirely`() = runTest {
        shopping.addRecipe("r3")
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        // iOS renders a bare title with no rows here; §B12 calls skipping it the safe improvement.
        assertTrue(vm.uiState.value.groups.isEmpty())
        assertTrue(vm.uiState.value.isEmpty)
    }

    @Test
    fun `several cart recipes each get their own group`() = runTest {
        shopping.addRecipe("r1")
        shopping.addRecipe("r2")
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(listOf("Carbonara", "Polévka"), vm.uiState.value.groups.map { it.title })
    }

    // --- ticking ---

    @Test
    fun `rows start unticked and reflect stored tick state`() = runTest {
        shopping.addRecipe("r1")
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        assertFalse(vm.uiState.value.groups.single().items.single().isTicked)

        vm.onItemToggle(recipeId = "r1", ingredientId = 1L)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.groups.single().items.single().isTicked)
    }

    @Test
    fun `toggling a row flips only that row`() = runTest {
        shopping.addRecipe("r1")
        shopping.addRecipe("r2")
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onItemToggle(recipeId = "r1", ingredientId = 1L)
        advanceUntilIdle()

        val ticked = vm.uiState.value.groups.flatMap { it.items }.associate { it.text to it.isTicked }
        assertEquals(mapOf("flour" to true, "water" to false), ticked)
    }

    @Test
    fun `toggling twice returns the row to unticked`() = runTest {
        shopping.addRecipe("r1")
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onItemToggle("r1", 1L)
        advanceUntilIdle()
        vm.onItemToggle("r1", 1L)
        advanceUntilIdle()

        assertFalse(vm.uiState.value.groups.single().items.single().isTicked)
    }

    // --- clear all ---

    @Test
    fun `clear all empties the list and every tick`() = runTest {
        shopping.addRecipe("r1")
        shopping.addRecipe("r2")
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        vm.onItemToggle("r1", 1L)
        advanceUntilIdle()

        vm.onClearAllConfirmed()
        advanceUntilIdle()

        assertTrue(vm.uiState.value.groups.isEmpty())
        assertFalse(shopping.isIngredientTicked("r1", 1L))
    }

    @Test
    fun `removing a recipe from the cart drops its group and its ticks`() = runTest {
        shopping.addRecipe("r1")
        val vm = viewModel()
        backgroundScope.launch { vm.uiState.collect {} }
        advanceUntilIdle()
        vm.onItemToggle("r1", 1L)
        advanceUntilIdle()

        shopping.removeRecipe("r1")
        advanceUntilIdle()

        assertTrue(vm.uiState.value.groups.isEmpty())
        assertFalse(shopping.isIngredientTicked("r1", 1L))
    }
}
