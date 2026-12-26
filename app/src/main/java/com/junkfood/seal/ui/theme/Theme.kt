package com.junkfood.seal.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import androidx.core.view.WindowCompat
import com.google.android.material.color.MaterialColors
import com.junkfood.seal.ui.common.LocalFixedColorRoles
import com.junkfood.seal.ui.common.LocalSealColorSwitch
import com.kyant.monet.LocalTonalPalettes
import com.kyant.monet.dynamicColorScheme

fun Color.applyOpacity(enabled: Boolean): Color {
    return if (enabled) this else this.copy(alpha = 0.62f)
}

@Composable
@ReadOnlyComposable
fun Color.harmonizeWith(other: Color) =
    Color(MaterialColors.harmonize(this.toArgb(), other.toArgb()))

@Composable
@ReadOnlyComposable
fun Color.harmonizeWithPrimary(): Color =
    this.harmonizeWith(other = MaterialTheme.colorScheme.primary)

@Composable
fun SealTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isHighContrastModeEnabled: Boolean = false,
    isSealColorEnabled: Boolean = LocalSealColorSwitch.current,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current

    // enableEdgeToEdge() sets the icon colours again after each rotation, and then it follows the
    // system's theme instead of the app's.
    val configuration = LocalConfiguration.current
    LaunchedEffect(darkTheme, configuration) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !darkTheme
        // Below Android 10 the navigation bar has its own background in the system's theme.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val chosenColors = dynamicColorScheme(!darkTheme)
    val colorScheme =
        when {
                !isSealColorEnabled -> chosenColors
                darkTheme -> SealDarkColors
                else -> SealLightColors
            }
            .run {
                if (!isHighContrastModeEnabled || !darkTheme) this
                else
                    copy(
                        surface = Color.Black,
                        background = Color.Black,
                        surfaceContainerLowest = Color.Black,
                        surfaceContainerLow = surfaceContainerLowest,
                        surfaceContainer = surfaceContainerLow,
                        surfaceContainerHigh = surfaceContainer,
                        surfaceContainerHighest = surfaceContainerHigh,
                    )
            }
    val sealColors =
        if (isSealColorEnabled) SealColors.brand(darkTheme)
        else SealColors.of(colorScheme.primary, colorScheme.onPrimary, darkTheme)

    val textStyle =
        LocalTextStyle.current.copy(
            lineBreak = LineBreak.Paragraph,
            textDirection = TextDirection.Content,
        )

    val tonalPalettes = LocalTonalPalettes.current

    CompositionLocalProvider(
        LocalFixedColorRoles provides
            if (isSealColorEnabled) FixedColorRoles.fromColorSchemes(SealLightColors, SealDarkColors)
            else FixedColorRoles.fromTonalPalettes(tonalPalettes),
        LocalSealColors provides sealColors,
        LocalTextStyle provides textStyle,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content,
        )
    }
}
