package com.junkfood.seal.ui.page.settings.appearance

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.android.material.color.DynamicColors
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.LocalDynamicColorSwitch
import com.junkfood.seal.ui.common.LocalPaletteStyleIndex
import com.junkfood.seal.ui.common.LocalSealColorSwitch
import com.junkfood.seal.ui.common.LocalSeedColor
import com.junkfood.seal.ui.common.Route
import com.junkfood.seal.ui.component.DownloadProgressBar
import com.junkfood.seal.ui.component.MediaThumbnail
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSingleChoiceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitchWithDivider
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.SegmentedChoice
import com.junkfood.seal.util.DarkThemePreference.Companion.OFF
import com.junkfood.seal.util.DarkThemePreference.Companion.ON
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.STYLE_FRUIT_SALAD
import com.junkfood.seal.util.STYLE_MONOCHROME
import com.junkfood.seal.util.STYLE_SPRITZ
import com.junkfood.seal.util.STYLE_TONAL_SPOT
import com.junkfood.seal.util.STYLE_VIBRANT
import com.junkfood.seal.util.paletteStyles
import com.junkfood.seal.util.toDisplayName
import com.kyant.monet.TonalPalettes.Companion.toTonalPalettes
import io.material.hct.Hct
import java.util.Locale

private val SeedColors =
    ((4..10) + (1..3)).map { it * 35.0 }.map { Color(Hct.from(it, 40.0, 40.0).toInt()) }

private val SamplePictures =
    listOf(R.drawable.sample, R.drawable.sample1, R.drawable.sample2, R.drawable.sample3)

/** Where the colors of the app come from. */
private enum class ColorSource(val textId: Int) {
    Seal(R.string.colors_seal),
    Wallpaper(R.string.colors_wallpaper),
    Own(R.string.colors_own),
}

@Composable
fun AppearancePreferences(onNavigateBack: () -> Unit, onNavigateTo: (String) -> Unit) {
    val picture = remember { SamplePictures.random() }
    val isWallpaperAvailable = remember { DynamicColors.isDynamicColorAvailable() }
    val seedColor = LocalSeedColor.current
    val paletteStyle = LocalPaletteStyleIndex.current
    val colorSource =
        when {
            LocalSealColorSwitch.current -> ColorSource.Seal
            LocalDynamicColorSwitch.current && isWallpaperAvailable -> ColorSource.Wallpaper
            else -> ColorSource.Own
        }

    fun selectSource(source: ColorSource) {
        if (source != ColorSource.Seal) {
            PreferenceUtil.switchDynamicColor(enabled = source == ColorSource.Wallpaper)
        }
        // The default color is none of those below, and one of them should have the check mark.
        if (
            source == ColorSource.Own &&
                paletteStyle != STYLE_MONOCHROME &&
                SeedColors.none { it.toArgb() == seedColor }
        ) {
            PreferenceUtil.modifyThemeSeedColor(SeedColors.first().toArgb(), paletteStyle)
        }
        PreferenceUtil.switchSealColors(enabled = source == ColorSource.Seal)
    }

    SealPage(title = stringResource(R.string.look_and_feel), onNavigateBack = onNavigateBack) {
        item { DownloadPreview(picture) }

        item { PreferenceSubtitle(text = stringResource(R.string.colors)) }
        items(ColorSource.entries.filter { it != ColorSource.Wallpaper || isWallpaperAvailable }) {
            source ->
            PreferenceSingleChoiceItem(
                text = stringResource(source.textId),
                selected = source == colorSource,
            ) {
                selectSource(source)
            }
        }
        item {
            AnimatedVisibility(visible = colorSource == ColorSource.Own) {
                OwnColorChoice(seedColor = seedColor, paletteStyle = paletteStyle)
            }
        }

        item {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = PageMargin, vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
        item {
            val isDarkTheme = LocalDarkTheme.current.isDarkTheme()
            PreferenceSwitchWithDivider(
                title = stringResource(R.string.dark_theme),
                description = LocalDarkTheme.current.getDarkThemeDesc(),
                icon = if (isDarkTheme) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                isChecked = isDarkTheme,
                onChecked = {
                    PreferenceUtil.modifyDarkThemePreference(if (isDarkTheme) OFF else ON)
                },
                onClick = { onNavigateTo(Route.DARK_THEME) },
            )
        }
        item {
            PreferenceItem(
                title = stringResource(R.string.language),
                description = Locale.getDefault().toDisplayName(),
                icon = Icons.Outlined.Language,
            ) {
                onNavigateTo(Route.LANGUAGES)
            }
        }
    }
}

/** A download as it looks on the home page, to see the chosen colors at once. */
@Composable
private fun DownloadPreview(picture: Int) {
    Column(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(14.dp)
                .clearAndSetSemantics {},
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MediaThumbnail(model = picture)
            Column(
                modifier = Modifier.weight(1f).padding(start = 14.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(R.string.video_title_sample_text),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.video_creator_sample_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        DownloadProgressBar(progress = 0.6f)
    }
}

/** The color that the theme is made of, and how strong it is. */
@Composable
private fun OwnColorChoice(seedColor: Int, paletteStyle: Int) {
    val isMonochrome = paletteStyle == STYLE_MONOCHROME
    // Black and white is not a style of a color, so another color starts with the normal one.
    val colorStyle = if (isMonochrome) STYLE_TONAL_SPOT else paletteStyle
    val selectedIndex =
        if (isMonochrome) SeedColors.size
        else SeedColors.indexOfFirst { it.toArgb() == seedColor }

    Column(modifier = Modifier.fillMaxWidth().animateContentSize()) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            // The chosen one may be outside of a small screen.
            state = rememberLazyListState((selectedIndex - 2).coerceAtLeast(0)),
            contentPadding = PaddingValues(horizontal = PageMargin - 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(SeedColors.size) { index ->
                ColorSwatch(
                    color = SeedColors[index],
                    style = colorStyle,
                    description = stringResource(R.string.color_number, index + 1),
                    isSelected = index == selectedIndex,
                ) {
                    PreferenceUtil.modifyThemeSeedColor(SeedColors[index].toArgb(), colorStyle)
                }
            }
            item {
                ColorSwatch(
                    color = Color.Black,
                    style = STYLE_MONOCHROME,
                    description = stringResource(R.string.color_monochrome),
                    isSelected = isMonochrome,
                ) {
                    PreferenceUtil.modifyThemeSeedColor(Color.Black.toArgb(), STYLE_MONOCHROME)
                }
            }
        }
        if (!isMonochrome) {
            SegmentedChoice(
                options =
                    listOf(STYLE_TONAL_SPOT, STYLE_SPRITZ, STYLE_FRUIT_SALAD, STYLE_VIBRANT),
                selected = paletteStyle,
                label = { style ->
                    stringResource(
                        when (style) {
                            STYLE_SPRITZ -> R.string.palette_spritz
                            STYLE_FRUIT_SALAD -> R.string.palette_fruit_salad
                            STYLE_VIBRANT -> R.string.palette_vibrant
                            else -> R.string.palette_tonal_spot
                        }
                    )
                },
                onSelect = { PreferenceUtil.modifyThemeSeedColor(seedColor, it) },
                modifier =
                    Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 8.dp),
            )
        }
    }
}

/** Shows the three main colors that become of [color]. */
@Composable
private fun ColorSwatch(
    color: Color,
    style: Int,
    description: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val (top, start, end) =
        remember(color, style) {
            color.toTonalPalettes(paletteStyles[style]).run {
                Triple(accent1(80.0), accent2(90.0), accent3(60.0))
            }
        }
    val checkScale by animateFloatAsState(if (isSelected) 1f else 0f, label = "check")
    Box(
        modifier =
            Modifier.size(48.dp)
                .clip(CircleShape)
                .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = description }
                .padding(4.dp)
                .drawBehind {
                    drawArc(top, startAngle = 180f, sweepAngle = 180f, useCenter = true)
                    drawArc(start, startAngle = 90f, sweepAngle = 90f, useCenter = true)
                    drawArc(end, startAngle = 0f, sweepAngle = 90f, useCenter = true)
                },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier.size(22.dp)
                    .graphicsLayer {
                        scaleX = checkScale
                        scaleY = checkScale
                        alpha = checkScale
                    }
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}
