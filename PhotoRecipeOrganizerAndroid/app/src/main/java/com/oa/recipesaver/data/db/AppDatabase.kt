package com.oa.recipesaver.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.oa.recipesaver.data.db.entity.IngredientEntity
import com.oa.recipesaver.data.db.entity.RecipeEntity
import com.oa.recipesaver.data.db.entity.RecipePhotoEntity

/**
 * Owns the app's Room database. Android's equivalent of iOS's `ModelContainerManager` — the
 * single place that opens/configures the persistent store; DAOs obtained from it do the actual
 * reading and writing.
 */
@Database(
    entities = [RecipeEntity::class, IngredientEntity::class, RecipePhotoEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun recipeDao(): RecipeDao
}
