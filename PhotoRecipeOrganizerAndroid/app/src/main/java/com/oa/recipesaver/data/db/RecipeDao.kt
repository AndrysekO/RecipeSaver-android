package com.oa.recipesaver.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.oa.recipesaver.data.db.entity.IngredientEntity
import com.oa.recipesaver.data.db.entity.RecipeEntity
import com.oa.recipesaver.data.db.entity.RecipePhotoEntity
import com.oa.recipesaver.domain.model.MealType
import kotlinx.coroutines.flow.Flow

@Dao
interface RecipeDao {

    @Transaction
    @Query("SELECT * FROM recipes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<RecipeWithRelations>>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun getById(id: String): RecipeWithRelations?

    @Transaction
    @Query("SELECT * FROM recipes WHERE id = :id")
    fun observeById(id: String): Flow<RecipeWithRelations?>

    @Transaction
    @Query("SELECT * FROM recipes WHERE id IN (:ids)")
    suspend fun getByIds(ids: Set<String>): List<RecipeWithRelations>

    @Insert
    suspend fun insertRecipeEntity(recipe: RecipeEntity)

    @Insert
    suspend fun insertPhotos(photos: List<RecipePhotoEntity>)

    @Insert
    suspend fun insertIngredients(ingredients: List<IngredientEntity>)

    @Update
    suspend fun updateRecipeEntity(recipe: RecipeEntity)

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("SELECT filePath FROM recipe_photos WHERE recipeId = :recipeId")
    suspend fun getPhotoPaths(recipeId: String): List<String>

    @Query("DELETE FROM ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredientsForRecipe(recipeId: String)

    @Query("DELETE FROM recipe_photos WHERE recipeId = :recipeId")
    suspend fun deletePhotosForRecipe(recipeId: String)

    /** Updates only the editable columns, leaving `createdAt` untouched. */
    @Query("UPDATE recipes SET title = :title, mealType = :mealType, notes = :notes WHERE id = :id")
    suspend fun updateRecipeFields(id: String, title: String, mealType: MealType, notes: String?)

    @Transaction
    suspend fun insertRecipeWithRelations(
        recipe: RecipeEntity,
        photos: List<RecipePhotoEntity>,
        ingredients: List<IngredientEntity>,
    ) {
        insertRecipeEntity(recipe)
        if (photos.isNotEmpty()) insertPhotos(photos)
        if (ingredients.isNotEmpty()) insertIngredients(ingredients)
    }

    /** Replaces the photo and ingredient sets wholesale; the recipe row keeps its `createdAt`. */
    @Transaction
    suspend fun updateRecipeWithRelations(
        id: String,
        title: String,
        mealType: MealType,
        notes: String?,
        photos: List<RecipePhotoEntity>,
        ingredients: List<IngredientEntity>,
    ) {
        updateRecipeFields(id = id, title = title, mealType = mealType, notes = notes)
        deletePhotosForRecipe(id)
        if (photos.isNotEmpty()) insertPhotos(photos)
        deleteIngredientsForRecipe(id)
        if (ingredients.isNotEmpty()) insertIngredients(ingredients)
    }

    @Transaction
    suspend fun replaceIngredients(recipeId: String, ingredients: List<IngredientEntity>) {
        deleteIngredientsForRecipe(recipeId)
        if (ingredients.isNotEmpty()) insertIngredients(ingredients)
    }
}
