package com.oa.recipesaver.feature.shoppinglist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.oa.recipesaver.R
import com.oa.recipesaver.feature.common.CheckableRow
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing

@Composable
fun ShoppingListScreen(
    modifier: Modifier = Modifier,
    viewModel: ShoppingListViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var showClearAllConfirm by remember { mutableStateOf(false) }

    ShoppingListContent(
        groups = uiState.groups,
        onItemToggle = viewModel::onItemToggle,
        onClearAllClick = { showClearAllConfirm = true },
        modifier = modifier,
    )

    if (showClearAllConfirm) {
        ClearAllConfirmationDialog(
            onConfirm = {
                showClearAllConfirm = false
                viewModel.onClearAllConfirmed()
            },
            onDismiss = { showClearAllConfirm = false },
        )
    }
}

@Composable
private fun ShoppingListContent(
    groups: List<ShoppingListGroup>,
    onItemToggle: (recipeId: String, ingredientId: Long) -> Unit,
    onClearAllClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Height is reserved whether or not the button shows, so the title doesn't jump
                // up under the status bar once the list empties.
                .heightIn(min = 48.dp)
                .padding(horizontal = Spacing.lg),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Destructive, and only offered while there is something to clear (§S7).
            if (groups.isNotEmpty()) {
                IconButton(onClick = onClearAllClick) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = stringResource(R.string.cd_clear_shopping_list),
                        tint = Color.Red,
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.shopping_list_title),
            style = MaterialTheme.typography.headlineLarge,
            color = AppColors.Black,
            modifier = Modifier.padding(horizontal = Spacing.lg),
        )

        if (groups.isEmpty()) {
            EmptyState(modifier = Modifier.fillMaxSize())
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                groups.forEach { group ->
                    item(key = "header-${group.recipeId}") {
                        Text(
                            text = group.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.Black,
                            modifier = Modifier.animateItem(),
                        )
                    }
                    items(
                        count = group.items.size,
                        key = { index -> "item-${group.items[index].ingredientId}" },
                    ) { index ->
                        val item = group.items[index]
                        CheckableRow(
                            text = item.text,
                            checked = item.isTicked,
                            onCheckedChange = { onItemToggle(group.recipeId, item.ingredientId) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xxl),
        ) {
            Icon(
                imageVector = Icons.Outlined.ShoppingCart,
                contentDescription = null,
                tint = AppColors.DarkGray.copy(alpha = 0.5f),
                modifier = Modifier.size(80.dp),
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Text(
                    text = stringResource(R.string.shopping_list_empty_cart),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Black,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = stringResource(R.string.shopping_list_add_items_to_shopping_list),
                    style = MaterialTheme.typography.bodyLarge,
                    color = AppColors.DarkGray,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = Spacing.xl),
                )
            }
        }
    }
}

@Composable
private fun ClearAllConfirmationDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.shopping_list_clear_all_confirm_title)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.common_yes)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_no)) }
        },
    )
}
