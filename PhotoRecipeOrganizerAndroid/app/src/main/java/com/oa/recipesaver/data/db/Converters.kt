package com.oa.recipesaver.data.db

import androidx.room.TypeConverter
import com.oa.recipesaver.domain.model.MealType

class Converters {

    @TypeConverter
    fun fromMealType(mealType: MealType): String = mealType.name

    @TypeConverter
    fun toMealType(value: String): MealType = MealType.valueOf(value)
}
