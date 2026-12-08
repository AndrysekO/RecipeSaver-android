package com.oa.recipesaver.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oa.recipesaver.R
import com.oa.recipesaver.domain.model.PhotoSource
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoSourceBottomSheet(
    onDismiss: () -> Unit,
    onSourceSelected: (PhotoSource) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xl)
                .padding(top = Spacing.xl, bottom = Spacing.xxl),
        ) {
            Text(
                text = stringResource(R.string.sheet_select_photo_source),
                style = MaterialTheme.typography.bodyMedium,
                color = AppColors.DarkGray,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(Spacing.lg))
            PhotoSourceRow(
                icon = Icons.Default.PhotoCamera,
                label = stringResource(R.string.common_camera),
                onClick = { onSourceSelected(PhotoSource.CAMERA) },
            )
            Spacer(modifier = Modifier.height(Spacing.md))
            PhotoSourceRow(
                icon = Icons.Default.PhotoLibrary,
                label = stringResource(R.string.common_photo_gallery),
                onClick = { onSourceSelected(PhotoSource.GALLERY) },
            )
        }
    }
}

@Composable
private fun PhotoSourceRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AppColors.Gray)
            .clickable(onClick = onClick)
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = AppColors.Black)
        Spacer(modifier = Modifier.width(Spacing.md))
        Text(text = label, style = MaterialTheme.typography.titleMedium, color = AppColors.Black)
    }
}
