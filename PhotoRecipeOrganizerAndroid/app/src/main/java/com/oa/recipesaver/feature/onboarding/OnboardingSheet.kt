package com.oa.recipesaver.feature.onboarding

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oa.recipesaver.R
import com.oa.recipesaver.feature.common.PageIndicator
import com.oa.recipesaver.feature.common.PrimaryButton
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing

private val ImageMaxHeight = 300.dp

/** One page of the explainer. */
private data class OnboardingStep(
    @param:DrawableRes val image: Int,
    @param:StringRes val title: Int,
    @param:StringRes val description: Int,
)

/**
 * The four pages, in order (`04-screens.md` §S6).
 *
 * `onboarding.chooseIngredients` is shared with the OCR results subtitle — it is not
 * onboarding-only, so don't repurpose it.
 */
private val onboardingSteps = listOf(
    OnboardingStep(
        image = R.drawable.onboarding1,
        title = R.string.onboarding_scan_ingredients,
        description = R.string.onboarding_adjust_area,
    ),
    OnboardingStep(
        image = R.drawable.onboarding2,
        title = R.string.onboarding_recognized_ingredients,
        description = R.string.onboarding_choose_ingredients,
    ),
    OnboardingStep(
        image = R.drawable.onboarding3,
        title = R.string.onboarding_cart_button,
        description = R.string.onboarding_tap_cart_button,
    ),
    OnboardingStep(
        image = R.drawable.onboarding4,
        title = R.string.onboarding_shopping_list,
        description = R.string.onboarding_shopping_list_ready,
    ),
)

/**
 * "How It Works" — a four-page explainer opened on demand from the recipe form's ingredients
 * card. Deliberately **not** shown automatically on first launch.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingSheet(onDismiss: () -> Unit) {
    // The pages are tall, so skip the half-height state and open fully expanded.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = AppColors.Background,
    ) {
        val pagerState = rememberPagerState(pageCount = { onboardingSteps.size })

        // ModalBottomSheet measures its content with an unbounded height, so `fillMaxSize` and
        // `weight` inside it collapse to zero (the sheet renders blank). Deriving a definite
        // height from the window gives the pager something to fill.
        val density = LocalDensity.current
        val sheetHeight = with(density) {
            (LocalWindowInfo.current.containerSize.height * 0.9f).toDp()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = Spacing.lg, end = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.onboarding_how_it_works),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Black,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.cd_close_onboarding),
                        tint = AppColors.DarkGray,
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                StepPage(step = onboardingSteps[page])
            }

            PageIndicator(
                pageCount = onboardingSteps.size,
                currentPage = pagerState.currentPage,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = Spacing.lg),
            )

            // Done appears only on the final page, sliding up from the bottom (§S6).
            AnimatedVisibility(
                visible = pagerState.currentPage == onboardingSteps.lastIndex,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                PrimaryButton(
                    text = stringResource(R.string.common_done),
                    onClick = onDismiss,
                    modifier = Modifier.padding(horizontal = Spacing.lg),
                )
            }

            Spacer(modifier = Modifier.padding(bottom = Spacing.lg))
        }
    }
}

@Composable
private fun StepPage(step: OnboardingStep, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = Spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        // Flexible spacers above and below keep the content vertically centred.
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .heightIn(max = ImageMaxHeight)
                .shadow(elevation = 8.dp, shape = RoundedCornerShape(16.dp)),
        ) {
            Image(
                painter = painterResource(step.image),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.clip(RoundedCornerShape(16.dp)),
            )
        }

        Spacer(modifier = Modifier.padding(top = Spacing.xxl))
        Text(
            text = stringResource(step.title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = AppColors.Black,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.padding(top = Spacing.md))
        Text(
            text = stringResource(step.description),
            style = MaterialTheme.typography.bodyLarge,
            color = AppColors.DarkGray,
            textAlign = TextAlign.Center,
        )
    }
}
