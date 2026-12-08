package com.oa.recipesaver.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppLightColorScheme = lightColorScheme(
    primary = AppColors.Primary,
    onPrimary = Color.White,
    background = AppColors.Background,
    onBackground = AppColors.Black,
    surface = AppColors.Background,
    onSurface = AppColors.Black,
    surfaceVariant = AppColors.Gray,
    onSurfaceVariant = AppColors.DarkGray,
    outline = AppColors.Border,
    error = Color.Red,
)

@Composable
fun RecipeSaverTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppLightColorScheme,
        typography = Typography,
        content = content,
    )
}
