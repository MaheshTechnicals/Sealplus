package com.junkfood.seal.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.junkfood.seal.ui.theme.sealColors

/** Something is loading, and nobody knows how long. */
@Composable
fun LoadingSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    CircularProgressIndicator(
        modifier = modifier.size(size),
        color = color,
        trackColor = Color.Transparent,
        strokeWidth = if (size < 24.dp) 2.dp else 2.5.dp,
        strokeCap = StrokeCap.Round,
    )
}

/**
 * How far a download is.
 *
 * @param progress from 0 to 1, or less than 0 when it is not known
 */
@Composable
fun DownloadProgressBar(progress: Float, modifier: Modifier = Modifier, isPaused: Boolean = false) {
    val color =
        if (isPaused) MaterialTheme.colorScheme.outline else MaterialTheme.sealColors.action
    val track = MaterialTheme.colorScheme.outlineVariant
    if (progress < 0 && !isPaused) {
        LinearProgressIndicator(
            modifier = modifier.fillMaxWidth().height(3.dp),
            color = color,
            trackColor = track,
            strokeCap = StrokeCap.Round,
        )
        return
    }
    // yt-dlp says something about five times a second. In between, the bar goes on by itself.
    val shown by
        animateFloatAsState(progress.coerceIn(0f, 1f), animationSpec = tween(350), label = "progress")
    LinearProgressIndicator(
        // Read while drawing, so that only the bar is drawn again.
        progress = { shown },
        modifier = modifier.fillMaxWidth().height(3.dp),
        color = color,
        trackColor = track,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}
