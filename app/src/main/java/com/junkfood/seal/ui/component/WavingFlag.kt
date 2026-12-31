package com.junkfood.seal.ui.component

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

private const val PARTS = 14

/**
 * The emoji [flag] on a pole, in a light wind. The cloth moves more the further it is from the
 * pole. Only this small picture is drawn again for each frame, nothing around it.
 */
@Composable
fun WavingFlag(flag: String, modifier: Modifier = Modifier, width: Dp = 25.dp) {
    val pixels = with(LocalDensity.current) { width.toPx() }
    val cloth = remember(flag, pixels) { pictureOf(flag, pixels) }
    val points = remember { FloatArray((PARTS + 1) * 2 * 2) }
    val shades = remember { IntArray((PARTS + 1) * 2) }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG) }
    // Stands still when the user has turned animations off.
    val wind =
        rememberInfiniteTransition(label = "wind")
            .animateFloat(0f, 1f, infiniteRepeatable(tween(2_000, easing = LinearEasing)), label = "wind")
    val poleColor = MaterialTheme.colorScheme.onSurfaceVariant

    Canvas(modifier = modifier.size(width = width + 3.dp, height = width)) {
        val pole = 1.5.dp.toPx()
        val height = cloth.height.toFloat()
        val lift = height * 0.11f
        for (part in 0..PARTS) {
            val x = part / PARTS.toFloat()
            val wave = (2 * PI * (x * 1.15f - wind.value)).toFloat()
            // It is tied to the pole.
            val y = pole + lift + sin(wave) * lift * min(1f, x * 1.8f)
            val light = 1f - 0.2f * min(1f, x * 1.8f) * (1f - sin(wave + 1.2f)) / 2f
            val shade = (255 * light).toInt().let { android.graphics.Color.rgb(it, it, it) }
            for (row in 0..1) {
                val point = row * (PARTS + 1) + part
                points[2 * point] = pole / 2 + x * (size.width - pole / 2)
                points[2 * point + 1] = y + row * height
                shades[point] = shade
            }
        }
        drawContext.canvas.nativeCanvas.drawBitmapMesh(
            cloth,
            PARTS,
            1,
            points,
            0,
            // Older versions cannot do that on the graphics chip.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) shades else null,
            0,
            paint,
        )
        drawLine(
            color = poleColor,
            start = Offset(pole / 2, pole / 2),
            end = Offset(pole / 2, size.height - pole / 2),
            strokeWidth = pole,
            cap = StrokeCap.Round,
        )
    }
}

/** An emoji as a picture that is [width] pixels wide, without the space around it. */
private fun pictureOf(emoji: String, width: Float): Bitmap {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = width }
    val bounds = Rect()
    paint.getTextBounds(emoji, 0, emoji.length, bounds)
    paint.textSize *= width / bounds.width().coerceAtLeast(1)
    paint.getTextBounds(emoji, 0, emoji.length, bounds)
    val picture =
        Bitmap.createBitmap(
            bounds.width().coerceAtLeast(1),
            bounds.height().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
    Canvas(picture).drawText(emoji, -bounds.left.toFloat(), -bounds.top.toFloat(), paint)
    return picture
}
