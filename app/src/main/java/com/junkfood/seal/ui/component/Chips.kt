package com.junkfood.seal.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ButtonChip(
    modifier: Modifier = Modifier,
    label: String,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    iconColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconDescription: String? = null,
    onClick: () -> Unit,
) {
    AssistChip(
        modifier = modifier,
        border = chipBorder(),
        onClick = onClick,
        label = { Text(label) },
        colors = AssistChipDefaults.assistChipColors(leadingIconContentColor = iconColor),
        enabled = enabled,
        // Null without an icon: else its place stays empty.
        leadingIcon =
            icon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = iconDescription,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                }
            },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutlinedButtonChip(
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    label: String,
    shape: Shape = AssistChipDefaults.shape,
    onClick: () -> Unit,
) {
    AssistChip(
        modifier = modifier,
        border = chipBorder(),
        onClick = onClick,
        leadingIcon =
            icon?.let {
                {
                    Icon(
                        imageVector = it,
                        contentDescription = null,
                        modifier = Modifier.size(AssistChipDefaults.IconSize),
                    )
                }
            },
        label = { Text(text = label) },
        shape = shape,
    )
}

@Composable
fun VideoFilterChip(
    modifier: Modifier = Modifier,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    label: String,
    leadingIcon: ImageVector? = null,
    colors: SelectableChipColors = choiceChipColors(),
) {
    FilterChip(
        modifier = modifier,
        border = chipBorder(isSelected = selected),
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        label = { Text(text = label) },
        leadingIcon =
            leadingIcon?.let {
                { Icon(it, contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
            },
        colors = colors,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutChip(
    modifier: Modifier = Modifier,
    text: String,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    AssistChip(
        modifier = modifier,
        border = chipBorder(),
        onClick = { onClick?.invoke() },
        label = { Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingIcon =
            onRemove?.let {
                {
                    IconButton(
                        onClick = it,
                        modifier = Modifier.size(InputChipDefaults.IconSize),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Clear,
                            contentDescription = stringResource(id = R.string.remove),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(InputChipDefaults.IconSize),
                        )
                    }
                }
            },
    )
}

@Composable
fun SingleSelectChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingIcon: @Composable (() -> Unit)? = null,
    colors: SelectableChipColors = choiceChipColors(),
    border: BorderStroke? = chipBorder(selected),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        enabled = enabled,
        trailingIcon = trailingIcon,
        colors = colors,
        border = border,
        interactionSource = interactionSource,
    )
}

/** The chosen one of several chips is filled with ink. A lighter fill is easy to overlook. */
@Composable
fun choiceChipColors(): SelectableChipColors =
    FilterChipDefaults.filterChipColors(
        labelColor = MaterialTheme.colorScheme.onSurface,
        iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primary,
        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
        selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary,
    )

/** Strong enough to be seen in dialogs too, which are lighter than pages. */
@Composable
private fun chipBorder(isSelected: Boolean = false): BorderStroke? =
    if (isSelected) null
    else BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
