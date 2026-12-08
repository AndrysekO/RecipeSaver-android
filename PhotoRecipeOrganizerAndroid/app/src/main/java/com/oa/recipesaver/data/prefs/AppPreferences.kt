package com.oa.recipesaver.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.oa.recipesaver.domain.model.ImageQuality
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "recipe_saver_prefs")

/**
 * Key–value state that deliberately lives outside Room, mirroring iOS's use of `UserDefaults`
 * for the shopping list: the database stays a pure recipe store and cart state is trivially
 * clearable.
 */
@Singleton
class AppPreferences @Inject constructor(@param:ApplicationContext private val context: Context) {

    private val dataStore = context.dataStore

    /** Ids of the recipes currently "in the cart". */
    val cartRecipeIds: Flow<Set<String>> =
        dataStore.data.map { it[CART_RECIPE_IDS] ?: emptySet() }

    /**
     * Ticked ingredient rows, stored as `"<recipeId>|<ingredientId>"` so a recipe's ticks can be
     * dropped wholesale when it leaves the cart.
     *
     * iOS keys ticks by ingredient *text*, which loses the tick when an ingredient is renamed and
     * makes two identical texts in one recipe share a tick. Room gives ingredients a stable
     * `id`, so this keys by that instead — an intentional fix, per `02-data-model.md`.
     */
    val tickedIngredients: Flow<Set<String>> =
        dataStore.data.map { it[TICKED_INGREDIENTS] ?: emptySet() }

    /** Resolution cap for newly saved recipe photos; defaults to [ImageQuality.DEFAULT]. */
    val imageQuality: Flow<ImageQuality> =
        dataStore.data.map { ImageQuality.fromStoredValue(it[IMAGE_QUALITY]) }

    suspend fun setImageQuality(quality: ImageQuality) {
        dataStore.edit { prefs -> prefs[IMAGE_QUALITY] = quality.storedValue }
    }

    suspend fun addCartRecipe(recipeId: String) {
        dataStore.edit { prefs ->
            prefs[CART_RECIPE_IDS] = (prefs[CART_RECIPE_IDS] ?: emptySet()) + recipeId
        }
    }

    /** Removes the recipe and, in the same write, the ticks that belong to it. */
    suspend fun removeCartRecipe(recipeId: String) {
        dataStore.edit { prefs ->
            prefs[CART_RECIPE_IDS] = (prefs[CART_RECIPE_IDS] ?: emptySet()) - recipeId
            prefs[TICKED_INGREDIENTS] = (prefs[TICKED_INGREDIENTS] ?: emptySet())
                .filterNotTo(mutableSetOf()) { it.belongsTo(recipeId) }
        }
    }

    suspend fun toggleTickedIngredient(recipeId: String, ingredientId: Long) {
        val entry = tickKey(recipeId, ingredientId)
        dataStore.edit { prefs ->
            val current = prefs[TICKED_INGREDIENTS] ?: emptySet()
            prefs[TICKED_INGREDIENTS] = if (entry in current) current - entry else current + entry
        }
    }

    /** Wipes both keys — they must never drift apart. */
    suspend fun clearShoppingList() {
        dataStore.edit { prefs ->
            prefs.remove(CART_RECIPE_IDS)
            prefs.remove(TICKED_INGREDIENTS)
        }
    }

    companion object {
        private val CART_RECIPE_IDS = stringSetPreferencesKey("shopping_list_recipes")
        private val TICKED_INGREDIENTS = stringSetPreferencesKey("shopping_list_ticked_ingredients")
        private val IMAGE_QUALITY = stringPreferencesKey("image_quality")

        internal fun tickKey(recipeId: String, ingredientId: Long) = "$recipeId|$ingredientId"

        /** Matches on the full `recipeId|` prefix so one id can't match another's suffix. */
        internal fun String.belongsTo(recipeId: String) = startsWith("$recipeId|")

        /** The ingredient id half of a `"<recipeId>|<ingredientId>"` entry, or null if malformed. */
        internal fun String.tickedIngredientId(): Long? = substringAfter('|', "").toLongOrNull()
    }
}
