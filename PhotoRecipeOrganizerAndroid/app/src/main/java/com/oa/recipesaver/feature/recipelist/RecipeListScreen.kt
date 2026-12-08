package com.oa.recipesaver.feature.recipelist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.oa.recipesaver.R
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.model.PhotoSource
import com.oa.recipesaver.domain.model.Recipe
import com.oa.recipesaver.domain.model.RecipePhoto
import com.oa.recipesaver.feature.common.MealTypeChip
import com.oa.recipesaver.feature.common.PhotoSourceBottomSheet
import com.oa.recipesaver.feature.common.mealTypeLabelRes
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing

@Composable
fun RecipeListScreen(
    modifier: Modifier = Modifier,
    onNavigateToRecipeForm: (PhotoSource) -> Unit = {},
    onNavigateToRecipeDetail: (String) -> Unit = {},
    viewModel: RecipeListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var showPhotoSourceSheet by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                RecipeListNavigationEvent.AddRecipe -> showPhotoSourceSheet = true
            }
        }
    }

    RecipeListContent(
        recipes = uiState.recipes,
        searchText = uiState.searchText,
        selectedMealTypeFilter = uiState.selectedMealTypeFilter,
        isEmpty = uiState.isEmpty,
        onSearchTextChange = viewModel::onSearchTextChange,
        onMealTypeFilterClick = viewModel::onMealTypeFilterClick,
        onAddClick = viewModel::onAddRecipeClick,
        onRecipeClick = onNavigateToRecipeDetail,
        modifier = modifier,
    )

    if (showPhotoSourceSheet) {
        PhotoSourceBottomSheet(
            onDismiss = { showPhotoSourceSheet = false },
            onSourceSelected = { source ->
                showPhotoSourceSheet = false
                onNavigateToRecipeForm(source)
            },
        )
    }
}

@Composable
private fun RecipeListContent(
    recipes: List<Recipe>,
    searchText: String,
    selectedMealTypeFilter: MealType?,
    isEmpty: Boolean,
    onSearchTextChange: (String) -> Unit,
    onMealTypeFilterClick: (MealType) -> Unit,
    onAddClick: () -> Unit,
    onRecipeClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    IconButton(onClick = onAddClick) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.cd_add_recipe),
                            tint = AppColors.Primary,
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.recipe_list_title_recipes),
                    style = MaterialTheme.typography.headlineLarge,
                    color = AppColors.Black,
                )
                // With no recipes at all there is nothing to search or filter, so both
                // controls are hidden and the empty state gets the screen (§B12).
                if (!isEmpty) {
                    SearchField(
                        value = searchText,
                        onValueChange = onSearchTextChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Spacing.lg),
                    )
                    MealTypeFilterRow(
                        selected = selectedMealTypeFilter,
                        onClick = onMealTypeFilterClick,
                        modifier = Modifier.padding(top = Spacing.md),
                    )
                }
            }
        }

        if (isEmpty) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                RecipeListEmptyState()
            }
        }

        items(recipes, key = { it.id }) { recipe ->
            RecipeGridItem(
                recipe = recipe,
                modifier = Modifier.clickable(onClick = { onRecipeClick(recipe.id) }),
            )
        }
    }
}

/**
 * Wrapping row of filter chips.
 *
 * Unlike the recipe form's chips this row **includes** [MealType.IN_CART] — a filter-only
 * pseudo-type that selects on shopping-cart membership — and allows deselection.
 */
@Composable
private fun MealTypeFilterRow(
    selected: MealType?,
    onClick: (MealType) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        MealType.entries.forEach { type ->
            MealTypeChip(
                label = stringResource(mealTypeLabelRes(type)),
                selected = type == selected,
                onClick = { onClick(type) },
            )
        }
    }
}

@Composable
private fun RecipeListEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Spacing.xxxl, bottom = Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.MenuBook,
            contentDescription = null,
            tint = AppColors.DarkGray,
            modifier = Modifier.size(64.dp),
        )
        Text(
            text = stringResource(R.string.recipe_list_no_recipes_yet),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AppColors.Black,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.recipe_list_tap_plus_button),
            style = MaterialTheme.typography.bodyLarge,
            color = AppColors.DarkGray,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = { Text(text = stringResource(R.string.common_search)) },
        leadingIcon = {
            Icon(imageVector = Icons.Default.Search, contentDescription = null)
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = null)
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(8.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = AppColors.Gray,
            unfocusedContainerColor = AppColors.Gray,
            disabledContainerColor = AppColors.Gray,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
        ),
    )
}

@Composable
private fun RecipeGridItem(recipe: Recipe, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        RecipeCoverImage(coverPhoto = recipe.coverPhoto, modifier = Modifier.fillMaxWidth())
        Text(
            text = recipe.title,
            style = MaterialTheme.typography.titleMedium,
            color = AppColors.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

@Composable
private fun RecipeCoverImage(coverPhoto: RecipePhoto?, modifier: Modifier = Modifier) {
    if (coverPhoto != null) {
        AsyncImage(
            model = coverPhoto.file,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(8.dp)),
        )
    } else {
        RecipeCoverPlaceholder(modifier = modifier)
    }
}

@Composable
private fun RecipeCoverPlaceholder(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(color = AppColors.Gray, shape = RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Restaurant,
            contentDescription = null,
            tint = AppColors.DarkGray,
            modifier = Modifier.aspectRatio(1f).padding(Spacing.xxl),
        )
    }
}
