package com.oa.recipesaver.feature.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.oa.recipesaver.R
import com.oa.recipesaver.ui.theme.AppColors

/** Back chevron + "Recipes" label, matching the recipe tab's push destinations. */
@Composable
fun BackToRecipesTopBar(onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    BackTopBar(
        label = stringResource(R.string.recipe_list_title_recipes),
        onBackClick = onBackClick,
        modifier = modifier,
    )
}

/** Back chevron + custom label, for destinations that don't push back to the recipe list. */
@Composable
fun BackTopBar(label: String, onBackClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.clickable(onClick = onBackClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.ChevronLeft,
            contentDescription = null,
            tint = AppColors.Primary,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = AppColors.Primary,
        )
    }
}
