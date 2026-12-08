package com.oa.recipesaver.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oa.recipesaver.R
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing

fun mealTypeLabelRes(type: MealType): Int = when (type) {
    MealType.BREAKFAST -> R.string.meal_type_breakfast
    MealType.MAIN_DISH -> R.string.meal_type_main_dish
    MealType.SALAD -> R.string.meal_type_salad
    MealType.SOUP -> R.string.meal_type_soup
    MealType.DESSERT -> R.string.meal_type_dessert
    MealType.SNACK -> R.string.meal_type_snack
    MealType.OTHER -> R.string.meal_type_other
    MealType.IN_CART -> R.string.meal_type_in_cart
}

/**
 * Capsule chip showing a meal type. Pass [onClick] to make it a selectable chip (recipe form);
 * omit it for a static badge (recipe detail).
 */
@Composable
fun MealTypeChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (selected) {
                    Modifier.background(Brush.linearGradient(listOf(AppColors.Primary, AppColors.PrimaryDarker)))
                } else {
                    Modifier
                        .background(AppColors.Background)
                        .border(width = 1.dp, color = AppColors.Border.copy(alpha = 0.3f), shape = shape)
                },
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = if (selected) Color.White else AppColors.DarkGray,
        )
    }
}
