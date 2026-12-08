package com.oa.recipesaver.recipelist

import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.fakes.recipe
import com.oa.recipesaver.feature.recipelist.filterRecipes
import org.junit.Assert.assertEquals
import org.junit.Test

/** `09-behavior-contracts.md` §B2 — search and meal-type filtering. */
class RecipeListFilterTest {

    private val carbonara = recipe(id = "1", title = "Carbonara", mealType = MealType.MAIN_DISH)
    private val salad = recipe(id = "2", title = "Caesar Salad", mealType = MealType.SALAD)
    private val soup = recipe(id = "3", title = "Polévka", mealType = MealType.SOUP)
    private val all = listOf(carbonara, salad, soup)

    private fun filter(
        searchText: String = "",
        mealType: MealType? = null,
        cart: Set<String> = emptySet(),
    ) = filterRecipes(all, searchText, mealType, cart).map { it.id }

    // --- B2.1 / B2.3 ---

    @Test
    fun `no filter keeps everything`() {
        assertEquals(listOf("1", "2", "3"), filter())
    }

    @Test
    fun `clearing the meal type filter restores the full list`() {
        assertEquals(listOf("2"), filter(mealType = MealType.SALAD))
        assertEquals(listOf("1", "2", "3"), filter(mealType = null))
    }

    // --- B2.2 ---

    @Test
    fun `meal type filter keeps only that type`() {
        assertEquals(listOf("2"), filter(mealType = MealType.SALAD))
        assertEquals(listOf("1"), filter(mealType = MealType.MAIN_DISH))
    }

    // --- B2.4 ---

    @Test
    fun `IN_CART filters on cart membership regardless of meal type`() {
        assertEquals(listOf("3"), filter(mealType = MealType.IN_CART, cart = setOf("3")))
        assertEquals(listOf("1", "3"), filter(mealType = MealType.IN_CART, cart = setOf("1", "3")))
        assertEquals(emptyList<String>(), filter(mealType = MealType.IN_CART))
    }

    // --- B2.5 ---

    @Test
    fun `search is case insensitive`() {
        assertEquals(listOf("1"), filter(searchText = "carb"))
        assertEquals(listOf("1"), filter(searchText = "CARB"))
    }

    @Test
    fun `search is diacritic insensitive in both directions`() {
        assertEquals(listOf("3"), filter(searchText = "polevka"))
        assertEquals(listOf("3"), filter(searchText = "Polévka"))
    }

    @Test
    fun `search matches substrings, not just prefixes`() {
        assertEquals(listOf("1"), filter(searchText = "bonara"))
    }

    @Test
    fun `search that matches nothing yields an empty list`() {
        assertEquals(emptyList<String>(), filter(searchText = "soup"))
    }

    @Test
    fun `blank search does not filter`() {
        assertEquals(listOf("1", "2", "3"), filter(searchText = "   "))
    }

    @Test
    fun `search matches the title only`() {
        val withNotes = recipe(id = "4", title = "Plain", notes = "carbonara style")
        assertEquals(
            emptyList<String>(),
            filterRecipes(listOf(withNotes), "carbonara", null, emptySet()).map { it.id },
        )
    }

    // --- B2.6 ---

    @Test
    fun `search and meal type filter are applied together`() {
        assertEquals(listOf("2"), filter(searchText = "a", mealType = MealType.SALAD))
        // "Polévka" matches the search but is a SOUP, so the AND yields nothing.
        assertEquals(emptyList<String>(), filter(searchText = "polevka", mealType = MealType.SALAD))
    }

    @Test
    fun `search combines with the IN_CART filter too`() {
        assertEquals(
            listOf("1"),
            filter(searchText = "carb", mealType = MealType.IN_CART, cart = setOf("1", "2")),
        )
    }
}
