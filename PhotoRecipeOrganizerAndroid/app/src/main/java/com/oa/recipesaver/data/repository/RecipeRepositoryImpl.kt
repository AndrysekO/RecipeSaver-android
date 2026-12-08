package com.oa.recipesaver.data.repository

import android.content.Context
import com.oa.recipesaver.data.db.RecipeDao
import com.oa.recipesaver.data.db.RecipeWithRelations
import com.oa.recipesaver.data.db.entity.IngredientEntity
import com.oa.recipesaver.data.db.entity.RecipeEntity
import com.oa.recipesaver.data.db.entity.RecipePhotoEntity
import com.oa.recipesaver.domain.model.Ingredient
import com.oa.recipesaver.domain.model.NewIngredient
import com.oa.recipesaver.domain.model.NewRecipe
import com.oa.recipesaver.domain.model.Recipe
import com.oa.recipesaver.domain.model.RecipePhoto
import com.oa.recipesaver.domain.model.UpdatedRecipe
import com.oa.recipesaver.domain.repository.RecipeRepository
import com.oa.recipesaver.domain.repository.ShoppingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID
import javax.inject.Inject

class RecipeRepositoryImpl @Inject constructor(
    private val recipeDao: RecipeDao,
    private val shoppingRepository: ShoppingRepository,
    @param:ApplicationContext private val context: Context,
) : RecipeRepository {

    override fun observeAll(): Flow<List<Recipe>> =
        recipeDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeById(id: String): Flow<Recipe?> =
        recipeDao.observeById(id).map { it?.toDomain() }

    override suspend fun getById(id: String): Recipe? =
        recipeDao.getById(id)?.toDomain()

    override suspend fun getByIds(ids: Set<String>): List<Recipe> =
        recipeDao.getByIds(ids).map { it.toDomain() }

    override suspend fun insert(recipe: NewRecipe): String {
        val photos = buildList {
            recipe.coverPhotoFile?.let { add(it.toPhotoEntity(recipe.id, position = 0, isCover = true)) }
            recipe.recipePhotoFiles.forEachIndexed { index, file ->
                add(file.toPhotoEntity(recipe.id, position = index, isCover = false))
            }
        }
        recipeDao.insertRecipeWithRelations(
            recipe = RecipeEntity(
                id = recipe.id,
                title = recipe.title,
                mealType = recipe.mealType,
                notes = recipe.notes,
                createdAt = recipe.createdAt,
            ),
            photos = photos,
            ingredients = recipe.ingredients.toEntities(recipe.id),
        )
        return recipe.id
    }

    override suspend fun update(recipe: UpdatedRecipe) {
        val previousPaths = recipeDao.getPhotoPaths(recipe.id).toSet()

        val photos = buildList {
            recipe.coverPhotoFile?.let { add(it.toPhotoEntity(recipe.id, position = 0, isCover = true)) }
            recipe.recipePhotoFiles.forEachIndexed { index, file ->
                add(file.toPhotoEntity(recipe.id, position = index, isCover = false))
            }
        }
        recipeDao.updateRecipeWithRelations(
            id = recipe.id,
            title = recipe.title,
            mealType = recipe.mealType,
            notes = recipe.notes,
            photos = photos,
            ingredients = recipe.ingredients.toEntities(recipe.id),
        )

        // Files for rows that no longer exist would otherwise leak — Room's cascade never touches
        // the filesystem. Kept photos reuse their path, so diffing paths is enough.
        (previousPaths - photos.map { it.filePath }.toSet())
            .forEach { path -> File(context.filesDir, path).delete() }
    }

    override suspend fun delete(id: String) {
        val photoPaths = recipeDao.getPhotoPaths(id)
        recipeDao.deleteById(id)
        photoPaths.forEach { path -> File(context.filesDir, path).delete() }
        // Room's cascade only reaches DB rows. Cart membership and ticks live in DataStore, so
        // without this they outlive the recipe forever — iOS leaks exactly this way.
        shoppingRepository.removeRecipe(id)
    }

    override suspend fun replaceIngredients(recipeId: String, ingredients: List<NewIngredient>) {
        recipeDao.replaceIngredients(recipeId, ingredients.toEntities(recipeId))
    }

    private fun List<NewIngredient>.toEntities(recipeId: String) =
        mapIndexed { index, ingredient ->
            IngredientEntity(
                recipeId = recipeId,
                text = ingredient.text,
                appearsInShoppingList = ingredient.appearsInShoppingList,
                position = index,
            )
        }

    private fun File.toPhotoEntity(recipeId: String, position: Int, isCover: Boolean) = RecipePhotoEntity(
        id = UUID.randomUUID().toString(),
        recipeId = recipeId,
        filePath = "photos/$name",
        position = position,
        isCover = isCover,
    )

    private fun RecipeWithRelations.toDomain(): Recipe {
        val sortedPhotos = photos.sortedBy { it.position }
        return Recipe(
            id = recipe.id,
            title = recipe.title,
            mealType = recipe.mealType,
            notes = recipe.notes,
            createdAt = recipe.createdAt,
            coverPhoto = sortedPhotos.firstOrNull { it.isCover }?.toDomain(),
            photos = sortedPhotos.filterNot { it.isCover }.map { it.toDomain() },
            ingredients = ingredients.sortedBy { it.position }.map { it.toDomain() },
        )
    }

    private fun RecipePhotoEntity.toDomain() = RecipePhoto(
        id = id,
        file = File(context.filesDir, filePath),
        position = position,
    )

    private fun IngredientEntity.toDomain() = Ingredient(
        id = id,
        text = text,
        appearsInShoppingList = appearsInShoppingList,
        position = position,
    )
}
