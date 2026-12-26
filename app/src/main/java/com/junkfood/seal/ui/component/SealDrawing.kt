package com.junkfood.seal.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R

/** The seal of the logo as a line drawing. It takes any color, for light and dark pages. */
@Composable
fun SealDrawing(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Icon(
        painter = painterResource(R.drawable.seal_drawing),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = color,
    )
}
