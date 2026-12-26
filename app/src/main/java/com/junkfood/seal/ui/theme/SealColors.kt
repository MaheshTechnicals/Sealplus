package com.junkfood.seal.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/*
 * The colors of SealPlus come from its logo: a drawing in red ink on white paper. The app itself is
 * ink and paper, and pictures bring the color. Red is only for starting a download and for its
 * progress, so that it always means the same.
 */

private val Red = Color(0xFFD22F3A)

internal val SealDarkColors =
    darkColorScheme(
        primary = Color(0xFFEFECE9),
        onPrimary = Color(0xFF1A1918),
        primaryContainer = Color(0xFF353331),
        onPrimaryContainer = Color(0xFFEFECE9),
        inversePrimary = Color(0xFF1D1B1A),
        secondary = Color(0xFFC9C4BF),
        onSecondary = Color(0xFF1A1918),
        secondaryContainer = Color(0xFF353331),
        onSecondaryContainer = Color(0xFFEFECE9),
        tertiary = Color(0xFFFF8A85),
        onTertiary = Color(0xFF3B0A0D),
        tertiaryContainer = Color(0xFF4A1C1E),
        onTertiaryContainer = Color(0xFFFFDAD7),
        background = Color(0xFF121110),
        onBackground = Color(0xFFEFECE9),
        surface = Color(0xFF121110),
        onSurface = Color(0xFFEFECE9),
        surfaceVariant = Color(0xFF2A2827),
        onSurfaceVariant = Color(0xFFABA5A0),
        surfaceTint = Color(0xFF121110),
        inverseSurface = Color(0xFFEFECE9),
        inverseOnSurface = Color(0xFF1D1B1A),
        error = Color(0xFFFF8A85),
        onError = Color(0xFF3B0A0D),
        errorContainer = Color(0xFF4A1C1E),
        onErrorContainer = Color(0xFFFFDAD7),
        outline = Color(0xFF6F6A66),
        outlineVariant = Color(0xFF33302E),
        scrim = Color.Black,
        surfaceBright = Color(0xFF353331),
        surfaceDim = Color(0xFF0C0B0B),
        surfaceContainerLowest = Color(0xFF0C0B0B),
        surfaceContainerLow = Color(0xFF1A1918),
        surfaceContainer = Color(0xFF201F1E),
        surfaceContainerHigh = Color(0xFF2A2827),
        surfaceContainerHighest = Color(0xFF353331),
    )

internal val SealLightColors =
    lightColorScheme(
        primary = Color(0xFF1D1B1A),
        onPrimary = Color(0xFFFBFAF8),
        primaryContainer = Color(0xFFE7E3DE),
        onPrimaryContainer = Color(0xFF1D1B1A),
        inversePrimary = Color(0xFFEFECE9),
        secondary = Color(0xFF4A4541),
        onSecondary = Color(0xFFFBFAF8),
        secondaryContainer = Color(0xFFE7E3DE),
        onSecondaryContainer = Color(0xFF1D1B1A),
        tertiary = Color(0xFFB3212B),
        onTertiary = Color.White,
        tertiaryContainer = Color(0xFFFFDAD7),
        onTertiaryContainer = Color(0xFF410007),
        background = Color(0xFFFBFAF8),
        onBackground = Color(0xFF1D1B1A),
        surface = Color(0xFFFBFAF8),
        onSurface = Color(0xFF1D1B1A),
        surfaceVariant = Color(0xFFE7E3DE),
        onSurfaceVariant = Color(0xFF625C57),
        surfaceTint = Color(0xFFFBFAF8),
        inverseSurface = Color(0xFF2A2827),
        inverseOnSurface = Color(0xFFEFECE9),
        error = Color(0xFFB3212B),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD7),
        onErrorContainer = Color(0xFF410007),
        outline = Color(0xFF8B847E),
        outlineVariant = Color(0xFFDDD8D2),
        scrim = Color.Black,
        surfaceBright = Color(0xFFFBFAF8),
        surfaceDim = Color(0xFFDFDAD4),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF4F2EF),
        surfaceContainer = Color(0xFFEEEBE7),
        surfaceContainerHigh = Color(0xFFE7E3DE),
        surfaceContainerHighest = Color(0xFFDFDAD4),
    )

/**
 * What a Material color scheme has no name for.
 *
 * @property action the button that starts a download, and the progress of downloads
 * @property success a file that is there
 * @property warning something waits, or the user has to do something
 */
@Immutable
data class SealColors(
    val action: Color,
    val onAction: Color,
    val success: Color,
    val warning: Color,
) {
    internal companion object {
        fun brand(isDark: Boolean) = of(Red, Color.White, isDark)

        /** For colors that the user has chosen. */
        fun of(action: Color, onAction: Color, isDark: Boolean) =
            SealColors(
                action = action,
                onAction = onAction,
                success = if (isDark) Color(0xFF8CC79A) else Color(0xFF2F6B42),
                warning = if (isDark) Color(0xFFE8A33D) else Color(0xFF8A5300),
            )
    }
}

internal val LocalSealColors = staticCompositionLocalOf { SealColors.brand(isDark = true) }

val MaterialTheme.sealColors: SealColors
    @Composable @ReadOnlyComposable get() = LocalSealColors.current

/**
 * Whether someone who comes from version 3.2.0 or older gets the colors of the app.
 *
 * @param isGradientOn the purple dark theme of that time, which was on from the start
 * @param isAlwaysDark then that theme was all that the user has seen, and never the chosen colors
 */
internal fun hadSealColors(
    isGradientOn: Boolean,
    hasChosenColors: Boolean,
    isAlwaysDark: Boolean,
): Boolean = isGradientOn && (isAlwaysDark || !hasChosenColors)
