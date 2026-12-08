package com.oa.recipesaver.data.db.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recipe_photos",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId")],
)
data class RecipePhotoEntity(
    @PrimaryKey val id: String,
    val recipeId: String,
    /** Relative path under [android.content.Context.getFilesDir], e.g. `photos/<uuid>.jpg`. */
    val filePath: String,
    val position: Int,
    val isCover: Boolean,
)
