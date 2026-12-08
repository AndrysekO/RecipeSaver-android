package com.oa.recipesaver.shoppinglist

import app.cash.turbine.test
import com.oa.recipesaver.fakes.FakeShoppingRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cart-state contracts from `09-behavior-contracts.md` §B6, exercised against the fake so
 * the fake and the real implementation are held to the same rules.
 */
class ShoppingRepositoryContractTest {

    private val repository = FakeShoppingRepository()

    @Test
    fun `adding and removing a recipe flips cart membership`() = runTest {
        assertFalse(repository.isInCart("r1"))

        repository.addRecipe("r1")
        assertTrue(repository.isInCart("r1"))

        repository.removeRecipe("r1")
        assertFalse(repository.isInCart("r1"))
    }

    @Test
    fun `toggling an ingredient flips only that row`() = runTest {
        repository.toggleIngredient("r1", ingredientId = 10L)

        assertTrue(repository.isIngredientTicked("r1", 10L))
        assertFalse(repository.isIngredientTicked("r1", 11L))

        repository.toggleIngredient("r1", ingredientId = 10L)
        assertFalse(repository.isIngredientTicked("r1", 10L))
    }

    @Test
    fun `removing a recipe discards its ticks but leaves other recipes alone`() = runTest {
        repository.addRecipe("r1")
        repository.addRecipe("r2")
        repository.toggleIngredient("r1", 10L)
        repository.toggleIngredient("r2", 20L)

        repository.removeRecipe("r1")

        assertFalse(repository.isIngredientTicked("r1", 10L))
        assertTrue(repository.isIngredientTicked("r2", 20L))
    }

    @Test
    fun `clearAll empties both the cart and every tick`() = runTest {
        repository.addRecipe("r1")
        repository.toggleIngredient("r1", 10L)

        repository.clearAll()

        assertFalse(repository.isInCart("r1"))
        assertFalse(repository.isIngredientTicked("r1", 10L))
    }

    @Test
    fun `cart membership is observable`() = runTest {
        repository.observeCartRecipeIds().test {
            assertEquals(emptySet<String>(), awaitItem())

            repository.addRecipe("r1")
            assertEquals(setOf("r1"), awaitItem())

            repository.removeRecipe("r1")
            assertEquals(emptySet<String>(), awaitItem())
        }
    }

    @Test
    fun `ticked ingredient ids are observable`() = runTest {
        repository.observeTickedIngredientIds().test {
            assertEquals(emptySet<Long>(), awaitItem())

            repository.toggleIngredient("r1", 42L)
            assertEquals(setOf(42L), awaitItem())
        }
    }
}
