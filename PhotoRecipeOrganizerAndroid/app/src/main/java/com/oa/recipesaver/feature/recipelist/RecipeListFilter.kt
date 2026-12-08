package com.oa.recipesaver.feature.recipelist

import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.model.Recipe
import java.text.Normalizer

private val CombiningMarks = Regex("\\p{Mn}+")

/**
 * Folds a string for searching: lower-cased and stripped of diacritics.
 *
 * iOS gets this free from `localizedStandardContains`; Kotlin's `contains` is neither
 * case- nor diacritic-insensitive, so Czech users could not type "polevka" and match
 * "Polévka" without this (`09-behavior-contracts.md` §B2).
 */
internal fun String.foldForSearch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(CombiningMarks, "")
        .lowercase()

/**
 * Applies the recipe list's search and meal-type filter, in that order.
 *
 * Pure so it can be unit-tested directly — the Android equivalent of the seam iOS gets from
 * `RecipeListViewModel.filterRecipes()`.
 *
 * @param cartRecipeIds backs the [MealType.IN_CART] pseudo-filter, which selects on shopping-cart
 *  membership rather than on `recipe.mealType`.
 */
internal fun filterRecipes(
    recipes: List<Recipe>,
    searchText: String,
    mealTypeFilter: MealType?,
    cartRecipeIds: Set<String>,
): List<Recipe> {
    var result = recipes

    if (searchText.isNotBlank()) {
        val query = searchText.foldForSearch()
        // Titles only — never notes or ingredients.
        result = result.filter { it.title.foldForSearch().contains(query) }
    }

    if (mealTypeFilter != null) {
        result = if (mealTypeFilter == MealType.IN_CART) {
            result.filter { it.id in cartRecipeIds }
        } else {
            result.filter { it.mealType == mealTypeFilter }
        }
    }

    return result
}
