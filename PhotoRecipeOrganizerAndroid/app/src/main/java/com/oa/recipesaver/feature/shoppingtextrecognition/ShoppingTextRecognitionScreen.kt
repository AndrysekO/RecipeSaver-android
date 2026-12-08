package com.oa.recipesaver.feature.shoppingtextrecognition

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.oa.recipesaver.R
import com.oa.recipesaver.domain.model.RecognizedTextItem
import com.oa.recipesaver.feature.common.BackTopBar
import com.oa.recipesaver.feature.common.CheckableRow
import com.oa.recipesaver.feature.common.PrimaryButton
import com.oa.recipesaver.feature.common.SecondaryButton
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing
import kotlin.math.roundToInt

private val SelectionAreaHeight = 480.dp
private val HandleSize = 22.dp
private val MinSelectionSize = 40.dp

@Composable
fun ShoppingTextRecognitionScreen(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {},
    onAccept: (List<RecognizedTextItem>) -> Unit = {},
    viewModel: ShoppingTextRecognitionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(viewModel) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                is ShoppingTextRecognitionNavigationEvent.Accepted -> onAccept(event.items)
            }
        }
    }

    // Opaque background: NavHost destinations don't paint one, so without this the screen we
    // navigated from keeps showing through wherever this screen's own content is transparent.
    Box(modifier = modifier.fillMaxSize().background(AppColors.Background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            BackTopBar(
                label = stringResource(R.string.common_back),
                onBackClick = onBackClick,
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )

            if (uiState.hasRecognized) {
                RecognizedItemsContent(
                    items = uiState.recognizedItems,
                    onToggle = viewModel::onToggleSelection,
                    onEditRequest = viewModel::onEditRequest,
                    onTryAgain = viewModel::onTryAgainClick,
                    onAccept = viewModel::onAcceptClick,
                    modifier = Modifier.weight(1f),
                )
            } else {
                val currentPhoto = uiState.currentPhoto
                if (currentPhoto != null) {
                    SelectionPhaseContent(
                        photo = currentPhoto,
                        imageSize = uiState.imageSize,
                        photoIndex = uiState.index,
                        photoCount = uiState.photos.size,
                        selectionRect = uiState.selectionRect,
                        onSelectionRectChange = viewModel::onSelectionRectChange,
                        onImageFrameMeasured = viewModel::onImageFrameMeasured,
                        onPreviousPhoto = viewModel::onPreviousPhoto,
                        onNextPhoto = viewModel::onNextPhoto,
                        onRecognizeClick = viewModel::onRecognizeClick,
                        isRecognizeEnabled = !uiState.isRecognizing && uiState.imageSize != null,
                    )
                }
            }
        }

        if (uiState.isRecognizing) {
            RecognizingOverlay(modifier = Modifier.fillMaxSize())
        }
    }

    val editingItem = uiState.editingItem
    if (editingItem != null) {
        EditItemDialog(
            text = uiState.editedText,
            onTextChange = viewModel::onEditedTextChange,
            onDismiss = viewModel::onEditDismiss,
            onSave = viewModel::onEditSave,
        )
    }
}

@Composable
private fun RecognizingOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.3f))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .padding(Spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            CircularProgressIndicator(color = Color.White)
            Text(
                text = stringResource(R.string.shopping_text_recognizing),
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun SelectionPhaseContent(
    photo: Uri,
    imageSize: Size?,
    photoIndex: Int,
    photoCount: Int,
    selectionRect: Rect,
    onSelectionRectChange: (Rect) -> Unit,
    onImageFrameMeasured: (Rect) -> Unit,
    onPreviousPhoto: () -> Unit,
    onNextPhoto: () -> Unit,
    onRecognizeClick: () -> Unit,
    isRecognizeEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xl)
                .padding(bottom = Spacing.md),
        ) {
            Text(
                text = stringResource(R.string.shopping_text_scan_ingreadients),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AppColors.Black,
            )
            Spacer(modifier = Modifier.height(Spacing.sm))
            Text(
                text = stringResource(R.string.shopping_text_adjust_area),
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.DarkGray,
            )
        }

        SelectionImageArea(
            photo = photo,
            imageSize = imageSize,
            selectionRect = selectionRect,
            onSelectionRectChange = onSelectionRectChange,
            onImageFrameMeasured = onImageFrameMeasured,
            modifier = Modifier.padding(horizontal = Spacing.xl),
        )

        ImageNavigationControls(
            index = photoIndex,
            count = photoCount,
            onPrevious = onPreviousPhoto,
            onNext = onNextPhoto,
            modifier = Modifier.padding(vertical = Spacing.md),
        )

        PrimaryButton(
            text = stringResource(R.string.shopping_text_recognize_text),
            onClick = onRecognizeClick,
            enabled = isRecognizeEnabled,
            modifier = Modifier
                .padding(horizontal = Spacing.xl)
                .padding(vertical = Spacing.md),
        )
    }
}

@Composable
private fun SelectionImageArea(
    photo: Uri,
    imageSize: Size?,
    selectionRect: Rect,
    onSelectionRectChange: (Rect) -> Unit,
    onImageFrameMeasured: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(SelectionAreaHeight)
            .onSizeChanged { containerSize = it },
    ) {
        if (containerSize.width > 0 && containerSize.height > 0 && imageSize != null) {
            val fittedFrame = remember(photo, imageSize, containerSize) {
                fittedImageRect(
                    imageSize = imageSize,
                    containerSize = Size(containerSize.width.toFloat(), containerSize.height.toFloat()),
                )
            }

            LaunchedEffect(fittedFrame) { onImageFrameMeasured(fittedFrame) }

            Box(
                modifier = Modifier
                    .offset { IntOffset(fittedFrame.left.roundToInt(), fittedFrame.top.roundToInt()) }
                    .size(
                        width = with(density) { fittedFrame.width.toDp() },
                        height = with(density) { fittedFrame.height.toDp() },
                    ),
            ) {
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp)),
                )
                SelectionBox(
                    rect = selectionRect,
                    bounds = fittedFrame.size,
                    onRectChange = onSelectionRectChange,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AppColors.Primary)
            }
        }
    }
}

@Composable
private fun SelectionBox(
    rect: Rect,
    bounds: Size,
    onRectChange: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val handleSizePx = with(density) { HandleSize.toPx() }
    val minSizePx = with(density) { MinSelectionSize.toPx() }
    val latestRect = rememberUpdatedState(rect)
    val latestBounds = rememberUpdatedState(bounds)

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                .size(
                    width = with(density) { rect.width.toDp() },
                    height = with(density) { rect.height.toDp() },
                )
                .background(AppColors.Yellow.copy(alpha = 0.15f))
                .border(width = 2.dp, color = AppColors.Yellow)
                .pointerInput(Unit) {
                    var startRect = Rect.Zero
                    var totalDrag = Offset.Zero
                    detectDragGestures(
                        onDragStart = {
                            startRect = latestRect.value
                            totalDrag = Offset.Zero
                        },
                        onDragEnd = { totalDrag = Offset.Zero },
                        onDragCancel = { totalDrag = Offset.Zero },
                    ) { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                        val moved = startRect.translated(totalDrag.x, totalDrag.y)
                        onRectChange(moved.clampedTo(latestBounds.value))
                    }
                },
        )

        Corner.entries.forEach { corner ->
            val handleOffset = corner.handleOffset(rect, handleSizePx)
            Box(
                modifier = Modifier
                    .offset { IntOffset(handleOffset.x.roundToInt(), handleOffset.y.roundToInt()) }
                    .size(HandleSize)
                    .clip(CircleShape)
                    .background(AppColors.Yellow)
                    .pointerInput(Unit) {
                        var startRect = Rect.Zero
                        var totalDrag = Offset.Zero
                        detectDragGestures(
                            onDragStart = {
                                startRect = latestRect.value
                                totalDrag = Offset.Zero
                            },
                            onDragEnd = { totalDrag = Offset.Zero },
                            onDragCancel = { totalDrag = Offset.Zero },
                        ) { change, dragAmount ->
                            change.consume()
                            totalDrag += dragAmount
                            onRectChange(corner.resize(startRect, totalDrag, latestBounds.value, minSizePx))
                        }
                    },
            )
        }
    }
}

@Composable
private fun ImageNavigationControls(
    index: Int,
    count: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (count <= 1) return

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NavCircleButton(
            icon = Icons.Default.ChevronLeft,
            contentDescription = stringResource(R.string.cd_previous_photo),
            enabled = index > 0,
            onClick = onPrevious,
        )
        Spacer(modifier = Modifier.width(Spacing.md))
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(AppColors.Gray)
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Photo,
                contentDescription = null,
                tint = AppColors.Black,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(Spacing.xs))
            Text(
                text = stringResource(R.string.ocr_photo_counter, index + 1, count),
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.Black,
            )
        }
        Spacer(modifier = Modifier.width(Spacing.md))
        NavCircleButton(
            icon = Icons.Default.ChevronRight,
            contentDescription = stringResource(R.string.cd_next_photo),
            enabled = index < count - 1,
            onClick = onNext,
        )
    }
}

@Composable
private fun NavCircleButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .shadow(elevation = 4.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(AppColors.Background)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) AppColors.Black else AppColors.Border,
        )
    }
}

@Composable
private fun RecognizedItemsContent(
    items: List<RecognizedTextItem>,
    onToggle: (RecognizedTextItem) -> Unit,
    onEditRequest: (RecognizedTextItem) -> Unit,
    onTryAgain: () -> Unit,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedCount = items.count { it.isSelected }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xl, vertical = Spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.shopping_text_recognized_items),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = AppColors.Black,
                modifier = Modifier.weight(1f),
            )
            if (items.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.ocr_selected_counter, selectedCount, items.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.DarkGray,
                )
            }
        }
        Text(
            text = stringResource(R.string.onboarding_choose_ingredients),
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.DarkGray,
            modifier = Modifier.padding(horizontal = Spacing.xl),
        )

        if (items.isEmpty()) {
            NoTextFoundContent(modifier = Modifier.weight(1f))
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = Spacing.xl),
                contentPadding = PaddingValues(vertical = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(items, key = { it.id }) { item ->
                    RecognizedItemRow(
                        item = item,
                        onToggle = { onToggle(item) },
                        onEdit = { onEditRequest(item) },
                    )
                }
            }
        }

        SecondaryButton(
            text = stringResource(R.string.common_try_again),
            onClick = onTryAgain,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
        )
        PrimaryButton(
            text = stringResource(R.string.common_accept),
            onClick = onAccept,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
        )
        Spacer(modifier = Modifier.height(Spacing.md))
    }
}

@Composable
private fun RecognizedItemRow(
    item: RecognizedTextItem,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CheckableRow(
        text = item.text,
        checked = item.isSelected,
        onCheckedChange = onToggle,
        modifier = modifier,
        trailing = {
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(R.string.cd_edit_item),
                    tint = AppColors.DarkGray,
                )
            }
        },
    )
}

@Composable
private fun NoTextFoundContent(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ManageSearch,
                contentDescription = null,
                tint = AppColors.DarkGray.copy(alpha = 0.5f),
                modifier = Modifier.size(48.dp),
            )
            Text(
                text = stringResource(R.string.shopping_text_no_text_found),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = AppColors.DarkGray,
            )
            Text(
                text = stringResource(R.string.shopping_text_adjusting_area),
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.DarkGray.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun EditItemDialog(
    text: String,
    onTextChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.alert_edit_item)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.alert_edit_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AppColors.DarkGray,
                )
                Spacer(modifier = Modifier.height(Spacing.md))
                TextField(
                    value = text,
                    onValueChange = onTextChange,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onSave) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
