package com.oa.recipesaver.data.db.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.oa.recipesaver.domain.model.MealType

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mealType: MealType,
    val notes: String?,
    val createdAt: Long,
)
