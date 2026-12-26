package com.junkfood.seal.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** All digits have the same width, so that text does not move while a number counts. */
private const val EVEN_DIGITS = "tnum"

private fun style(
    size: TextUnit,
    lineHeight: TextUnit,
    weight: FontWeight = FontWeight.Normal,
    spacing: TextUnit = 0.sp,
    isBody: Boolean = false,
) =
    TextStyle(
        fontSize = size,
        lineHeight = lineHeight,
        fontWeight = weight,
        letterSpacing = spacing,
        fontFeatureSettings = EVEN_DIGITS,
        lineBreak = if (isBody) LineBreak.Paragraph else LineBreak.Heading,
        textDirection = TextDirection.Content,
    )

/** The font of the phone: it knows every language of the app. Only the sizes are our own. */
val Typography =
    Typography(
        displayLarge = style(40.sp, 46.sp, FontWeight.SemiBold, (-0.5).sp),
        displayMedium = style(34.sp, 40.sp, FontWeight.SemiBold, (-0.4).sp),
        displaySmall = style(30.sp, 36.sp, FontWeight.SemiBold, (-0.3).sp),
        headlineLarge = style(26.sp, 32.sp, FontWeight.SemiBold, (-0.2).sp),
        headlineMedium = style(23.sp, 29.sp, FontWeight.SemiBold, (-0.1).sp),
        headlineSmall = style(20.sp, 26.sp, FontWeight.SemiBold),
        titleLarge = style(19.sp, 25.sp, FontWeight.SemiBold),
        titleMedium = style(16.sp, 22.sp, FontWeight.SemiBold),
        titleSmall = style(14.sp, 20.sp, FontWeight.SemiBold),
        bodyLarge = style(16.sp, 22.sp, isBody = true),
        bodyMedium = style(14.sp, 20.sp, isBody = true),
        bodySmall = style(12.5.sp, 17.sp, isBody = true),
        labelLarge = style(14.sp, 20.sp, FontWeight.SemiBold),
        labelMedium = style(12.5.sp, 16.sp, FontWeight.Medium),
        labelSmall = style(11.5.sp, 15.sp, FontWeight.Medium),
    )
