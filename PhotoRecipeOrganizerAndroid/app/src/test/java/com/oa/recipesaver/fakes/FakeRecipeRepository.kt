package com.oa.recipesaver.fakes

import com.oa.recipesaver.domain.model.Ingredient
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.model.NewIngredient
import com.oa.recipesaver.domain.model.NewRecipe
import com.oa.recipesaver.domain.model.Recipe
import com.oa.recipesaver.domain.model.RecipePhoto
import com.oa.recipesaver.domain.model.UpdatedRecipe
import com.oa.recipesaver.domain.repository.RecipeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/** In-memory [RecipeRepository] for ViewModel tests. Recipes are held newest-first, as Room does. */
class FakeRecipeRepository(recipes: List<Recipe> = emptyList()) : RecipeRepository {

    private val state = MutableStateFlow(recipes.sortedByDescending { it.createdAt })

    /** What the repository currently holds, so tests can assert on what was written. */
    val recipes: List<Recipe> get() = state.value

    override fun observeAll(): Flow<List<Recipe>> = state.asStateFlow()

    override fun observeById(id: String): Flow<Recipe?> =
        state.map { list -> list.firstOrNull { it.id == id } }

    override suspend fun getById(id: String): Recipe? = state.value.firstOrNull { it.id == id }

    override suspend fun getByIds(ids: Set<String>): List<Recipe> = state.value.filter { it.id in ids }

    override suspend fun insert(recipe: NewRecipe): String {
        state.value = (state.value + recipe.toDomain()).sortedByDescending { it.createdAt }
        return recipe.id
    }

    override suspend fun update(recipe: UpdatedRecipe) {
        state.value = state.value.map { existing ->
            if (existing.id != recipe.id) {
                existing
            } else {
                // An edit preserves id and createdAt and replaces everything else wholesale.
                existing.copy(
                    title = recipe.title,
                    mealType = recipe.mealType,
                    notes = recipe.notes,
                    ingredients = recipe.ingredients.toDomain(),
                )
            }
        }
    }

    override suspend fun delete(id: String) {
        state.value = state.value.filterNot { it.id == id }
    }

    override suspend fun replaceIngredients(recipeId: String, ingredients: List<NewIngredient>) {
        state.value = state.value.map { recipe ->
            if (recipe.id == recipeId) recipe.copy(ingredients = ingredients.toDomain()) else recipe
        }
    }

    private fun NewRecipe.toDomain() = Recipe(
        id = id,
        title = title,
        mealType = mealType,
        notes = notes,
        createdAt = createdAt,
        coverPhoto = null,
        photos = emptyList(),
        ingredients = ingredients.toDomain(),
    )

    private fun List<NewIngredient>.toDomain() = mapIndexed { index, ingredient ->
        Ingredient(
            id = index.toLong(),
            text = ingredient.text,
            appearsInShoppingList = ingredient.appearsInShoppingList,
            position = index,
        )
    }
}

/** Builds a [Recipe] with sensible defaults so tests only state what they care about. */
fun recipe(
    id: String = "recipe-1",
    title: String = "Carbonara",
    mealType: MealType = MealType.OTHER,
    notes: String? = null,
    createdAt: Long = 0L,
    ingredients: List<Ingredient> = emptyList(),
    coverPhoto: RecipePhoto? = null,
    photos: List<RecipePhoto> = emptyList(),
) = Recipe(
    id = id,
    title = title,
    mealType = mealType,
    notes = notes,
    createdAt = createdAt,
    coverPhoto = coverPhoto,
    photos = photos,
    ingredients = ingredients,
)

/** Builds a [RecipePhoto] backed by a path on disk, as the repository would return. */
fun photo(path: String, position: Int = 0) =
    RecipePhoto(id = path, file = java.io.File(path), position = position)

/** Builds an [Ingredient]; [appearsInShoppingList] decides shopping-list membership. */
fun ingredient(
    text: String,
    id: Long = text.hashCode().toLong(),
    appearsInShoppingList: Boolean = true,
    position: Int = 0,
) = Ingredient(
    id = id,
    text = text,
    appearsInShoppingList = appearsInShoppingList,
    position = position,
)
