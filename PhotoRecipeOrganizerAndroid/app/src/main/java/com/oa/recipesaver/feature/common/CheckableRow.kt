package com.oa.recipesaver.feature.common

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing

/**
 * The card-style checkable row shared by the shopping list and the OCR results list — the same
 * reuse iOS gets from `RecognizedItemRow`.
 *
 * [trailing] is how the two call sites differ: the OCR list hangs a pencil button there, the
 * shopping list passes nothing (`04-screens.md` §S7 — "No edit affordance here").
 */
@Composable
fun CheckableRow(
    text: String,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(12.dp))
            .background(color = AppColors.Background, shape = RoundedCornerShape(12.dp))
            // toggleable rather than clickable so the checked state is announced to TalkBack.
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = { onCheckedChange() },
            )
            .padding(Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CheckBoxIndicator(checked = checked)
        Spacer(modifier = Modifier.width(Spacing.md))
        Text(
            text = text,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = if (checked) AppColors.Black else AppColors.DarkGray,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
private fun CheckBoxIndicator(checked: Boolean, modifier: Modifier = Modifier) {
    val scale by animateFloatAsState(
        targetValue = if (checked) 1f else 0.8f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "checkboxScale",
    )

    Box(
        modifier = modifier
            .size(24.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (checked) AppColors.Primary else Color.Transparent)
            .border(
                width = 2.dp,
                color = if (checked) AppColors.Primary else AppColors.DarkGray.copy(alpha = 0.3f),
                shape = RoundedCornerShape(8.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(14.dp)
                    .scale(scale),
            )
        }
    }
}
