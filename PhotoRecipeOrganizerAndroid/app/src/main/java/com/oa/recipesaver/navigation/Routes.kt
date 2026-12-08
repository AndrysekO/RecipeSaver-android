package com.oa.recipesaver.navigation

import com.oa.recipesaver.domain.model.PhotoSource
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Key under which [com.oa.recipesaver.feature.shoppingtextrecognition.ShoppingTextRecognitionScreen]
 * writes its accepted, JSON-encoded `List<RecognizedTextItem>` into the previous back stack
 * entry's [androidx.lifecycle.SavedStateHandle] — the standard way to return a result to the
 * screen that navigated here.
 */
const val RECOGNIZED_INGREDIENTS_RESULT_KEY = "recognized_ingredients_result"

/**
 * Shared with `encodeDefaults = true` so `RecognizedTextItem.isSelected` (default `true`) is
 * always written — the default [Json] omits properties equal to their declared default.
 */
val resultJson = Json { encodeDefaults = true }

sealed interface Route {
    @Serializable
    data object RecipeList : Route

    @Serializable
    data class RecipeForm(
        val recipeId: String? = null,
        val photoSource: PhotoSource? = null,
    ) : Route

    @Serializable
    data class RecipeDetail(val recipeId: String) : Route

    @Serializable
    data class ShoppingTextRecognition(val photoUris: List<String>) : Route

    @Serializable
    data object ShoppingList : Route

    @Serializable
    data object Settings : Route
}
