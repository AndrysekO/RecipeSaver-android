package com.oa.recipesaver.feature.recipedetail

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RemoveShoppingCart
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.oa.recipesaver.R
import com.oa.recipesaver.domain.model.Ingredient
import com.oa.recipesaver.domain.model.RecipePhoto
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.feature.common.BackToRecipesTopBar
import com.oa.recipesaver.feature.common.MealTypeChip
import com.oa.recipesaver.feature.common.annotateUrls
import com.oa.recipesaver.feature.common.PageIndicator
import com.oa.recipesaver.feature.common.mealTypeLabelRes
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing

private val CartGreen = Color(0xFF34C759)

@Composable
fun RecipeDetailScreen(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {},
    onNavigateToEdit: () -> Unit = {},
    onNavigateToScan: (List<Uri>) -> Unit = {},
    // Result of the scan screen's Accept, read off this destination's NavBackStackEntry — see
    // AppNavHost for why it isn't routed through the ViewModel's own SavedStateHandle.
    recognizedIngredients: List<RecognizedTextItem>? = null,
    onRecognizedIngredientsConsumed: () -> Unit = {},
    viewModel: RecipeDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(recognizedIngredients) {
        if (recognizedIngredients != null) {
            viewModel.onIngredientsRecognized(recognizedIngredients)
            onRecognizedIngredientsConsumed()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                RecipeDetailNavigationEvent.DeleteSuccess -> onBackClick()
            }
        }
    }

    if (uiState.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = AppColors.Primary)
        }
        return
    }

    val recipe = uiState.recipe ?: return

    var showNotesSheet by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showMissingIngredients by remember { mutableStateOf(false) }
    // Index of the photo opened full-screen, or null when the viewer is closed.
    var viewerPhotoIndex by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        BackToRecipesTopBar(
            onBackClick = onBackClick,
            modifier = Modifier.padding(start = Spacing.lg, top = Spacing.sm),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.lg, vertical = Spacing.lg),
        ) {
            CoverImage(coverPhoto = recipe.coverPhoto)
            Spacer(modifier = Modifier.width(Spacing.lg))
            Column {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(Spacing.sm))
                MealTypeChip(
                    label = stringResource(mealTypeLabelRes(recipe.mealType)),
                    selected = false,
                )
                Spacer(modifier = Modifier.height(Spacing.sm))
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                    CartActionButton(
                        isInCart = uiState.isInCart,
                        onClick = {
                            when {
                                recipe.ingredients.isNotEmpty() -> viewModel.onCartToggle()
                                // Offer scanning only when there is something to scan; the
                                // dialog's "Yes" would otherwise lead nowhere. Form validation
                                // makes a photo-less recipe unreachable, but don't rely on it.
                                recipe.photos.isNotEmpty() -> showMissingIngredients = true
                            }
                        },
                    )
                    if (recipe.showsNotesButton) {
                        CircularActionButton(
                            icon = Icons.AutoMirrored.Filled.Notes,
                            contentDescription = stringResource(R.string.cd_view_notes),
                            onClick = { showNotesSheet = true },
                        )
                    }
                    CircularActionButton(
                        icon = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.cd_edit_recipe),
                        onClick = onNavigateToEdit,
                    )
                    CircularActionButton(
                        icon = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cd_delete_recipe),
                        onClick = { showDeleteConfirm = true },
                    )
                }
            }
        }

        HorizontalDivider(color = AppColors.Border.copy(alpha = 0.3f))

        if (recipe.photos.isNotEmpty()) {
            PhotoCarousel(
                photos = recipe.photos,
                onPhotoClick = { index -> viewerPhotoIndex = index },
                modifier = Modifier.padding(top = Spacing.lg),
            )
        }
    }

    viewerPhotoIndex?.let { index ->
        FullScreenPhotoViewer(
            photos = recipe.photos,
            initialPage = index,
            onDismiss = { viewerPhotoIndex = null },
        )
    }

    if (showNotesSheet) {
        NotesBottomSheet(
            notes = recipe.notes,
            ingredients = recipe.ingredients,
            onDismiss = { showNotesSheet = false },
        )
    }

    if (showDeleteConfirm) {
        DeleteConfirmationDialog(
            onConfirm = {
                showDeleteConfirm = false
                viewModel.onDeleteConfirmed()
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }

    if (showMissingIngredients) {
        MissingIngredientsDialog(
            onConfirm = {
                showMissingIngredients = false
                // Scanning needs the recipe's own photos, never the cover (§05).
                onNavigateToScan(recipe.photos.map { Uri.fromFile(it.file) })
            },
            onDismiss = { showMissingIngredients = false },
        )
    }
}

@Composable
private fun CoverImage(coverPhoto: RecipePhoto?, modifier: Modifier = Modifier) {
    if (coverPhoto != null) {
        AsyncImage(
            model = coverPhoto.file,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(120.dp)
                .clip(RoundedCornerShape(8.dp)),
        )
    } else {
        Box(
            modifier = modifier
                .size(120.dp)
                .background(color = AppColors.Gray, shape = RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Restaurant,
                contentDescription = null,
                tint = AppColors.DarkGray,
                modifier = Modifier.size(60.dp),
            )
        }
    }
}

@Composable
private fun CircularActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(50.dp)
            .shadow(elevation = 6.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(AppColors.Background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = AppColors.Primary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CartActionButton(
    isInCart: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(50.dp)) {
        CircularActionButton(
            icon = if (isInCart) Icons.Default.RemoveShoppingCart else Icons.Default.AddShoppingCart,
            contentDescription = stringResource(
                if (isInCart) R.string.cd_remove_from_cart else R.string.cd_add_to_cart,
            ),
            onClick = onClick,
        )
        if (isInCart) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 10.dp, y = (-4).dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = CartGreen,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun PhotoCarousel(
    photos: List<RecipePhoto>,
    onPhotoClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { photos.size })
    Column(modifier = modifier) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        ) { page ->
            AsyncImage(
                model = photos[page].file,
                contentDescription = stringResource(R.string.cd_open_photo),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Spacing.xs)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onPhotoClick(page) },
            )
        }
        if (photos.size > 1) {
            PageIndicator(
                pageCount = photos.size,
                currentPage = pagerState.currentPage,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = Spacing.md),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotesBottomSheet(
    notes: String?,
    ingredients: List<Ingredient>,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.xxl)
                .padding(vertical = Spacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxxl),
        ) {
            if (!notes.isNullOrBlank()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Text(
                        text = stringResource(R.string.common_notes),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Black,
                    )
                    // URLs are detected at render time and the note itself stays plain text;
                    // SelectionContainer makes the copy gesture work, as on iOS (§S3/§B9).
                    SelectionContainer {
                        Text(
                            text = annotateUrls(notes),
                            style = MaterialTheme.typography.bodyLarge,
                            color = AppColors.Black,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            if (ingredients.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    Text(
                        text = stringResource(R.string.common_ingredients),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Black,
                    )
                    SelectionContainer {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                        ) {
                            ingredients.forEach { ingredient ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(AppColors.Black),
                                    )
                                    Spacer(modifier = Modifier.width(Spacing.sm))
                                    Text(
                                        text = ingredient.text,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = AppColors.Black,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeleteConfirmationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.recipe_detail_delete_recipe)) },
        text = { Text(stringResource(R.string.recipe_detail_delete_recipe_confirmation)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(text = stringResource(R.string.common_delete), color = Color.Red)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}

@Composable
private fun MissingIngredientsDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.recipe_detail_missing_ingredients)) },
        text = { Text(stringResource(R.string.recipe_detail_need_scan_ingredients)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.common_yes)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
