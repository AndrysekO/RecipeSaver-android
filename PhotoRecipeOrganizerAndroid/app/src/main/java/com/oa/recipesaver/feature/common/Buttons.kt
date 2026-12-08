package com.oa.recipesaver.feature.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isProcessing: Boolean = false,
) {
    // A processing button is never tappable, whatever the caller passed.
    val isEnabled = enabled && !isProcessing
    Box(
        modifier = modifier
            .fillMaxWidth()
            // Must precede shadow/background: `alpha` only affects what is drawn *after* it in
            // the chain, so placing it later dims the label alone and leaves the gradient at
            // full strength. It also made the gradient drop out entirely on the OCR screen.
            .alpha(if (isEnabled) 1f else 0.7f)
            .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp), spotColor = AppColors.Primary)
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(AppColors.Primary, AppColors.PrimaryDarker)))
            .clickable(enabled = isEnabled, onClick = onClick)
            .padding(Spacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        if (isProcessing) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(24.dp),
            )
        } else {
            Text(text = text, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.Gray)
            .clickable(onClick = onClick)
            .padding(Spacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = AppColors.Black, style = MaterialTheme.typography.titleMedium)
    }
}
