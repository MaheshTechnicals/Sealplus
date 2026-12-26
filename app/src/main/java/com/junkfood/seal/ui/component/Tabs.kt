package com.junkfood.seal.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback

/**
 * A choice between a few things, all visible at once. When they do not fit, for example in another
 * language or with a big font, the row can be moved.
 */
@Composable
fun <T> SegmentedChoice(
    options: List<T>,
    selected: T?,
    label: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    BoxWithConstraints(
        modifier =
            modifier
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        val width = constraints.maxWidth
        Segments(
            width = width,
            modifier =
                Modifier.horizontalScroll(rememberScrollState()).padding(SegmentPadding).selectableGroup(),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                val background by
                    animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primary.copy(alpha = 0f),
                        label = "segment",
                    )
                val content by
                    animateColorAsState(
                        if (isSelected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "segmentText",
                    )
                Box(
                    modifier =
                        Modifier.height(36.dp)
                            .clip(MaterialTheme.shapes.small)
                            .background(background)
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                onClick = {
                                    if (!isSelected) view.slightHapticFeedback()
                                    onSelect(option)
                                },
                            )
                            .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.labelLarge,
                        color = content,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

private val SegmentPadding = 4.dp

/**
 * All segments have the same width. When one of the texts needs more, each gets what its text needs
 * and a part of what is left. When there is nothing left, they can be scrolled.
 *
 * @param width of the place for all of them, with the padding
 */
@Composable
private fun Segments(width: Int, modifier: Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { segments, constraints ->
        val available = width - 2 * SegmentPadding.roundToPx()
        val needed = segments.map { it.maxIntrinsicWidth(constraints.maxHeight) }
        val left = available - needed.sum()
        val equal = available / segments.size.coerceAtLeast(1)
        val placeables =
            segments.mapIndexed { index, segment ->
                val segmentWidth =
                    when {
                        needed.all { it <= equal } -> equal
                        left > 0 -> needed[index] + left / segments.size
                        else -> needed[index]
                    }
                segment.measure(Constraints(minWidth = segmentWidth, maxWidth = segmentWidth))
            }
        layout(placeables.sumOf { it.width }, placeables.maxOfOrNull { it.height } ?: 0) {
            var x = 0
            placeables.forEach {
                it.placeRelative(x, 0)
                x += it.width
            }
        }
    }
}
