package com.oa.recipesaver.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.oa.recipesaver.BuildConfig
import com.oa.recipesaver.R
import com.oa.recipesaver.domain.model.ImageQuality
import com.oa.recipesaver.ui.theme.AppColors
import com.oa.recipesaver.ui.theme.Spacing

/** Matches the height the other tab roots reserve for a toolbar action, so titles line up. */
private val HeaderHeight = 48.dp

/** Width of the leading glyph column, mirroring iOS's `iconWidth`. */
private val IconColumnWidth = 24.dp

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    SettingsContent(
        imageQuality = uiState.imageQuality,
        onImageQualitySelected = viewModel::onImageQualitySelected,
        modifier = modifier,
    )
}

@Composable
private fun SettingsContent(
    imageQuality: ImageQuality,
    onImageQualitySelected: (ImageQuality) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppColors.Background)
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(modifier = Modifier.height(HeaderHeight))

        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineLarge,
            color = AppColors.Black,
            modifier = Modifier.padding(horizontal = Spacing.lg),
        )

        // iOS has a Support section above this one (Rate the App) and, for non-premium users, a
        // purchase section. Neither is ported, so Image Quality is the first section here.
        SectionHeader(
            text = stringResource(R.string.settings_image_quality),
            modifier = Modifier.padding(top = Spacing.xxl),
        )
        ImageQualityPicker(
            selected = imageQuality,
            onSelect = onImageQualitySelected,
            modifier = Modifier.padding(horizontal = Spacing.lg),
        )
        Text(
            text = stringResource(R.string.settings_image_quality_description),
            style = MaterialTheme.typography.bodyMedium,
            color = AppColors.DarkGray,
            modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
        )

        SectionHeader(
            text = stringResource(R.string.common_about),
            modifier = Modifier.padding(top = Spacing.xl),
        )
        VersionRow(modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md))

        Spacer(modifier = Modifier.height(Spacing.xxxl))
    }
}

@Composable
private fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        // Uppercased to match iOS's inset-grouped list headers; the string resources themselves
        // stay in title case so they can be reused elsewhere.
        text = text.uppercase(),
        style = MaterialTheme.typography.bodyMedium,
        color = AppColors.DarkGray,
        modifier = modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
    )
}

@Composable
private fun ImageQualityPicker(
    selected: ImageQuality,
    onSelect: (ImageQuality) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        ImageQuality.entries.forEachIndexed { index, quality ->
            SegmentedButton(
                selected = quality == selected,
                onClick = { onSelect(quality) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = ImageQuality.entries.size,
                ),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = AppColors.Background,
                    activeContentColor = AppColors.Black,
                    activeBorderColor = AppColors.Border,
                    inactiveContainerColor = AppColors.Gray,
                    inactiveContentColor = AppColors.DarkGray,
                    inactiveBorderColor = AppColors.Border,
                ),
                // The default leading checkmark shifts the label off-centre; iOS shows none.
                icon = {},
            ) {
                Text(text = stringResource(quality.labelRes()))
            }
        }
    }
}

@Composable
private fun VersionRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = AppColors.Black,
            modifier = Modifier.size(IconColumnWidth),
        )
        Spacer(modifier = Modifier.width(Spacing.md))
        Text(
            text = stringResource(R.string.common_version),
            style = MaterialTheme.typography.bodyLarge,
            color = AppColors.Black,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = appVersionLabel(),
            style = MaterialTheme.typography.bodyLarge.merge(
                // Monospaced digits so the version doesn't jitter between builds.
                TextStyle(fontFeatureSettings = "tnum"),
            ),
            color = AppColors.DarkGray,
        )
    }
}

/** `"<versionName> (<versionCode>)"`, e.g. `1.0 (1)`. */
@Composable
private fun appVersionLabel(): String {
    // Read from the package manager rather than BuildConfig so the row reflects what is actually
    // installed; BuildConfig is the fallback if the lookup ever fails.
    val context = LocalContext.current
    return runCatching {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        val code = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        "${info.versionName} ($code)"
    }.getOrElse { "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})" }
}

private fun ImageQuality.labelRes(): Int = when (this) {
    ImageQuality.REGULAR -> R.string.settings_image_quality_regular
    ImageQuality.HIGH -> R.string.settings_image_quality_high
}
