package com.oa.recipesaver.feature.recipeform

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.oa.recipesaver.R
import com.oa.recipesaver.data.photo.createImageCaptureUri
import com.oa.recipesaver.domain.model.MealType
import com.oa.recipesaver.domain.model.PhotoSlot
import com.oa.recipesaver.domain.model.PhotoSource
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.feature.common.BackToRecipesTopBar
import com.oa.recipesaver.feature.common.MealTypeChip
import com.oa.recipesaver.feature.onboarding.OnboardingSheet
import com.oa.recipesaver.feature.common.PhotoSourceBottomSheet
import com.oa.recipesaver.feature.common.PrimaryButton
import com.oa.recipesaver.feature.common.mealTypeLabelRes
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing
import kotlin.math.roundToInt

private val FORM_MEAL_TYPES = listOf(
    MealType.BREAKFAST,
    MealType.MAIN_DISH,
    MealType.SALAD,
    MealType.SOUP,
    MealType.DESSERT,
    MealType.SNACK,
    MealType.OTHER,
)

private enum class PhotoSheetTarget { COVER, RECIPE_PHOTOS }

@Composable
fun RecipeFormScreen(
    viewModel: RecipeFormViewModel,
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {},
    onSubmitSuccess: () -> Unit = {},
    onNavigateToScan: (List<Uri>) -> Unit = {},
    // Result of the scan screen's Accept, read by the caller straight off this destination's
    // NavBackStackEntry — see AppNavHost for why it isn't routed through the ViewModel's own
    // SavedStateHandle.
    recognizedIngredients: List<RecognizedTextItem>? = null,
    onRecognizedIngredientsConsumed: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsState()

    var photoSheetTarget by remember { mutableStateOf<PhotoSheetTarget?>(null) }
    var showOnboarding by remember { mutableStateOf(false) }

    LaunchedEffect(recognizedIngredients) {
        if (recognizedIngredients != null) {
            viewModel.onIngredientsRecognized(recognizedIngredients)
            onRecognizedIngredientsConsumed()
        }
    }

    val coverPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let(viewModel::onCoverPhotoSelected)
    }
    // Capacity has to be read at launch time, not composition time, so re-picking after removing
    // a photo offers the right number of slots.
    var recipePhotoPickerLimit by remember { mutableIntStateOf(MAX_RECIPE_PHOTOS) }
    val recipePhotosPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.onRecipePhotosSelected(uris.take(recipePhotoPickerLimit))
    }

    // TakePicture writes into a URI we supply, so the target file is created up front and the
    // pending values are remembered until the camera app returns.
    val context = LocalContext.current
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaptureTarget by remember { mutableStateOf<PhotoSheetTarget?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { captured ->
        val uri = pendingCaptureUri
        if (captured && uri != null) {
            when (pendingCaptureTarget) {
                PhotoSheetTarget.COVER -> viewModel.onCoverPhotoSelected(uri)
                PhotoSheetTarget.RECIPE_PHOTOS -> viewModel.onRecipePhotosSelected(listOf(uri))
                null -> Unit
            }
        }
        pendingCaptureUri = null
        pendingCaptureTarget = null
    }

    fun launchCamera(target: PhotoSheetTarget) {
        val uri = createImageCaptureUri(context)
        pendingCaptureUri = uri
        pendingCaptureTarget = target
        // A device with no camera app would otherwise throw ActivityNotFoundException.
        runCatching { cameraLauncher.launch(uri) }.onFailure {
            pendingCaptureUri = null
            pendingCaptureTarget = null
        }
    }

    fun launchPicker(target: PhotoSheetTarget) {
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        when (target) {
            PhotoSheetTarget.COVER -> coverPhotoPicker.launch(request)
            PhotoSheetTarget.RECIPE_PHOTOS -> recipePhotosPicker.launch(request)
        }
    }

    /** §S2: CAMERA captures, GALLERY picks, and an unset source asks first. */
    fun requestPhoto(target: PhotoSheetTarget) {
        if (target == PhotoSheetTarget.RECIPE_PHOTOS) {
            recipePhotoPickerLimit = uiState.remainingPhotoCapacity
        }
        when (uiState.photoSource) {
            PhotoSource.CAMERA -> launchCamera(target)
            PhotoSource.GALLERY -> launchPicker(target)
            null -> photoSheetTarget = target
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                RecipeFormNavigationEvent.SubmitSuccess -> onSubmitSuccess()
            }
        }
    }

    val scrollState = rememberScrollState()
    var titleCardY by remember { mutableIntStateOf(0) }
    var photosCardY by remember { mutableIntStateOf(0) }

    // On a failed submit, scroll to the first offending card — title first, else photos (§B1).
    LaunchedEffect(uiState.titleError, uiState.photosError) {
        when {
            uiState.titleError -> scrollState.animateScrollTo(titleCardY)
            uiState.photosError -> scrollState.animateScrollTo(photosCardY)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState)
            .padding(horizontal = Spacing.lg),
    ) {
        BackToRecipesTopBar(
            onBackClick = onBackClick,
            modifier = Modifier.padding(top = Spacing.sm),
        )
        Text(
            text = stringResource(uiState.mode.titleRes()),
            style = MaterialTheme.typography.headlineLarge,
            color = AppColors.Black,
            modifier = Modifier.padding(top = Spacing.sm, bottom = Spacing.lg),
        )

        TitleCard(
            value = uiState.title,
            onValueChange = viewModel::onTitleChange,
            isError = uiState.titleError,
            modifier = Modifier.onGloballyPositioned { titleCardY = it.positionInParent().y.roundToInt() },
        )
        Spacer(modifier = Modifier.height(Spacing.lg))

        MealTypeCard(
            selected = uiState.selectedMealType,
            onSelect = viewModel::onMealTypeSelect,
        )
        Spacer(modifier = Modifier.height(Spacing.lg))

        CoverPhotoCard(
            coverPhoto = uiState.coverPhoto,
            onClick = { requestPhoto(PhotoSheetTarget.COVER) },
            onRemove = viewModel::onCoverPhotoRemoved,
        )
        Spacer(modifier = Modifier.height(Spacing.lg))

        PhotosCard(
            photos = uiState.recipePhotos,
            isError = uiState.photosError,
            onAddClick = { requestPhoto(PhotoSheetTarget.RECIPE_PHOTOS) },
            onRemove = viewModel::onRecipePhotoRemoved,
            onSwapClick = viewModel::onRecipePhotosSwapClick,
            modifier = Modifier.onGloballyPositioned { photosCardY = it.positionInParent().y.roundToInt() },
        )
        Spacer(modifier = Modifier.height(Spacing.lg))

        NotesCard(
            value = uiState.notes,
            onValueChange = viewModel::onNotesChange,
        )

        if (uiState.recipePhotos.isNotEmpty()) {
            Spacer(modifier = Modifier.height(Spacing.lg))
            val scanPhotoUris = uiState.recipePhotos.map(PhotoSlot::toUri)
            if (uiState.ingredients.isEmpty()) {
                GenerateIngredientsCard(
                    onHowItWorksClick = { showOnboarding = true },
                    onExtractClick = { onNavigateToScan(scanPhotoUris) },
                )
            } else {
                RecognizedIngredientsCard(
                    ingredients = uiState.ingredients.map { it.text },
                    onRescanClick = { onNavigateToScan(scanPhotoUris) },
                )
            }
        }

        Spacer(modifier = Modifier.height(Spacing.xxl))
        PrimaryButton(
            text = stringResource(uiState.mode.primaryButtonRes()),
            onClick = viewModel::onSubmitClick,
            isProcessing = uiState.isProcessing,
        )
        Spacer(modifier = Modifier.height(Spacing.xxxl))
    }

    if (showOnboarding) {
        OnboardingSheet(onDismiss = { showOnboarding = false })
    }

    photoSheetTarget?.let { target ->
        PhotoSourceBottomSheet(
            onDismiss = { photoSheetTarget = null },
            onSourceSelected = { source ->
                photoSheetTarget = null
                viewModel.onPhotoSourceSelected(source)
                when (source) {
                    PhotoSource.CAMERA -> launchCamera(target)
                    PhotoSource.GALLERY -> launchPicker(target)
                }
            },
        )
    }
}

/** Existing photos live on disk; the OCR screen takes `file://` URIs for those just as happily. */
private fun PhotoSlot.toUri(): Uri = when (this) {
    is PhotoSlot.Existing -> Uri.fromFile(file)
    is PhotoSlot.New -> uri
}

private fun RecipeFormMode.titleRes(): Int = when (this) {
    RecipeFormMode.ADD -> R.string.add_new_recipe_add_recipe
    RecipeFormMode.EDIT -> R.string.add_new_recipe_update_recipe
}

private fun RecipeFormMode.primaryButtonRes(): Int = titleRes()

/** Red 1dp outline drawn over a card while it is in error (§S2). */
private fun Modifier.errorBorder(isError: Boolean): Modifier =
    if (isError) border(1.dp, Color.Red, RoundedCornerShape(8.dp)) else this

@Composable
private fun FormCard(
    title: String,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp))
            .background(color = AppColors.Background, shape = RoundedCornerShape(16.dp))
            .padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = AppColors.Black,
                modifier = Modifier.weight(1f),
            )
            action?.invoke()
        }
        content()
    }
}

@Composable
private fun formFieldColors() = TextFieldDefaults.colors(
    focusedContainerColor = AppColors.Gray,
    unfocusedContainerColor = AppColors.Gray,
    disabledContainerColor = AppColors.Gray,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
)

@Composable
private fun TitleCard(
    value: String,
    onValueChange: (String) -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    FormCard(title = stringResource(R.string.common_title), modifier = modifier.errorBorder(isError)) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(text = stringResource(R.string.add_new_recipe_textfield_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(8.dp),
            colors = formFieldColors(),
        )
    }
}

@Composable
private fun MealTypeCard(
    selected: MealType?,
    onSelect: (MealType) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormCard(title = stringResource(R.string.add_new_recipe_meal_type), modifier = modifier) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            FORM_MEAL_TYPES.forEach { type ->
                MealTypeChip(
                    label = stringResource(mealTypeLabelRes(type)),
                    selected = type == selected,
                    onClick = { onSelect(type) },
                )
            }
        }
    }
}

@Composable
private fun CoverPhotoCard(
    coverPhoto: PhotoSlot?,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FormCard(title = stringResource(R.string.add_new_recipe_cover_photo), modifier = modifier) {
        if (coverPhoto != null) {
            // The box is wider than the thumbnail so the remove button, which overhangs the
            // top-right corner, keeps a full 48dp touch target instead of being clipped.
            Box(modifier = Modifier.size(width = 140.dp, height = 132.dp)) {
                AsyncImage(
                    model = coverPhoto.model,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .size(120.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClick),
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Cancel,
                        contentDescription = stringResource(R.string.cd_remove_cover_photo),
                        tint = AppColors.DarkGray,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
        } else {
            DashedPhotoPlaceholder(
                label = stringResource(R.string.add_new_recipe_add_cover_photo),
                icon = Icons.Default.PhotoCamera,
                iconSize = 34.dp,
                onClick = onClick,
                modifier = Modifier.size(120.dp),
            )
        }
    }
}

@Composable
private fun PhotosCard(
    photos: List<PhotoSlot>,
    isError: Boolean,
    onAddClick: () -> Unit,
    onRemove: (PhotoSlot) -> Unit,
    onSwapClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FormCard(
        title = stringResource(R.string.add_new_recipe_photos),
        modifier = modifier.errorBorder(isError),
        action = {
            if (photos.size > 1) {
                IconButton(onClick = onSwapClick) {
                    Icon(
                        imageVector = Icons.Default.Repeat,
                        contentDescription = stringResource(R.string.cd_swap_photos),
                        tint = AppColors.Primary,
                    )
                }
            }
        },
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            photos.forEachIndexed { index, slot ->
                RecipePhotoTile(photo = slot, index = index + 1, onRemove = { onRemove(slot) })
            }
            if (photos.size < MAX_RECIPE_PHOTOS) {
                DashedPhotoPlaceholder(
                    label = stringResource(R.string.add_new_recipe_add_photos),
                    icon = Icons.Default.Add,
                    iconSize = 24.dp,
                    onClick = onAddClick,
                    modifier = Modifier.size(100.dp, 120.dp),
                )
            }
        }
    }
}

@Composable
private fun RecipePhotoTile(
    photo: PhotoSlot,
    index: Int,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.size(100.dp, 120.dp)) {
        AsyncImage(
            model = photo.model,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp)),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(Spacing.xs)
                .size(28.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = index.toString(),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(28.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Cancel,
                contentDescription = stringResource(R.string.cd_remove_photo),
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun DashedPhotoPlaceholder(
    label: String,
    icon: ImageVector,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(AppColors.Background)
            .dashedBorder(color = AppColors.DarkGray, cornerRadius = 8.dp)
            .clickable(onClick = onClick)
            .padding(Spacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AppColors.DarkGray,
                modifier = Modifier.size(iconSize),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.DarkGray,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun Modifier.dashedBorder(
    color: Color,
    cornerRadius: Dp,
    strokeWidth: Dp = 1.dp,
    dashLength: Dp = 6.dp,
    gapLength: Dp = 4.dp,
): Modifier = drawWithContent {
    drawContent()
    val stroke = Stroke(
        width = strokeWidth.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashLength.toPx(), gapLength.toPx())),
    )
    drawRoundRect(
        color = color,
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = stroke,
    )
}

@Composable
private fun NotesCard(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormCard(title = stringResource(R.string.common_notes), modifier = modifier) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 100.dp),
            placeholder = { Text(text = stringResource(R.string.add_new_recipe_notes_placeholder)) },
            shape = RoundedCornerShape(8.dp),
            colors = formFieldColors(),
        )
    }
}

@Composable
private fun GenerateIngredientsCard(
    onHowItWorksClick: () -> Unit,
    onExtractClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FormCard(
        title = stringResource(R.string.common_ingredients),
        modifier = modifier,
        action = {
            Text(
                text = stringResource(R.string.recipe_form_how_it_works),
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.Primary,
                modifier = Modifier.clickable(onClick = onHowItWorksClick),
            )
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.Gray)
                .clickable(onClick = onExtractClick)
                .padding(Spacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Default.DocumentScanner, contentDescription = null, tint = AppColors.Black)
            Spacer(modifier = Modifier.width(Spacing.md))
            Text(
                text = stringResource(R.string.add_new_recipe_extract_ingredients),
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.Black,
                modifier = Modifier.weight(1f),
            )
            Icon(imageVector = Icons.Default.ChevronRight, contentDescription = null, tint = AppColors.DarkGray)
        }
    }
}

@Composable
private fun RecognizedIngredientsCard(
    ingredients: List<String>,
    onRescanClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FormCard(title = stringResource(R.string.common_ingredients), modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            ingredients.forEach { ingredient ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(AppColors.Black),
                    )
                    Spacer(modifier = Modifier.width(Spacing.sm))
                    Text(text = ingredient, style = MaterialTheme.typography.bodyLarge, color = AppColors.Black)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Spacing.sm)
                .clickable(onClick = onRescanClick),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = AppColors.Primary)
            Spacer(modifier = Modifier.width(Spacing.sm))
            Text(
                text = stringResource(R.string.add_new_recipe_rescan_photos),
                style = MaterialTheme.typography.titleMedium,
                color = AppColors.Primary,
            )
        }
    }
}

