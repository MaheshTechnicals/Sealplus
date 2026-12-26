package com.junkfood.seal.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.ui.theme.sealColors

private const val DISABLED_ALPHA = 0.4f

/** One setting: what it is, what it is set to, and at the end how to change it. */
@Composable
private fun PreferenceRow(
    title: String,
    description: String?,
    icon: Painter?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = PageMargin, vertical = 10.dp)
                .alpha(if (enabled) 1f else DISABLED_ALPHA),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        if (icon != null) {
            Icon(
                painter = icon,
                contentDescription = null,
                modifier = Modifier.padding(end = 18.dp).size(22.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!description.isNullOrEmpty()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke(this)
    }
}

@Composable
private fun painterOf(icon: Any?): Painter? =
    when (icon) {
        is ImageVector -> rememberVectorPainter(icon)
        is Painter -> icon
        else -> null
    }

@Composable
fun PreferenceItem(
    title: String,
    description: String? = null,
    icon: Any? = null,
    enabled: Boolean = true,
    onLongClickLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    onClick: () -> Unit = {},
) {
    PreferenceRow(
        title = title,
        description = description,
        icon = painterOf(icon),
        enabled = enabled,
        modifier =
            Modifier.combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
                onClickLabel = onClickLabel,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel,
            ),
        leading = leadingIcon,
        trailing = trailingIcon?.let { { it() } },
    )
}

@Composable
fun PreferenceItemVariant(
    modifier: Modifier = Modifier,
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onLongClickLabel: String? = null,
    onLongClick: () -> Unit = {},
    onClickLabel: String? = null,
    onClick: () -> Unit = {},
) {
    PreferenceRow(
        title = title,
        description = description,
        icon = painterOf(icon),
        enabled = enabled,
        modifier =
            Modifier.combinedClickable(
                    enabled = enabled,
                    onClick = onClick,
                    onClickLabel = onClickLabel,
                    onLongClick = onLongClick,
                    onLongClickLabel = onLongClickLabel,
                )
                .then(modifier),
    )
}

@Composable
fun PreferenceSingleChoiceItem(
    modifier: Modifier = Modifier,
    text: String,
    selected: Boolean,
    contentPadding: PaddingValues = PaddingValues(horizontal = PageMargin, vertical = 8.dp),
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .then(modifier)
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f).padding(end = 16.dp),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        RadioButton(selected = selected, onClick = null)
    }
}

@Composable
fun PreferenceSwitch(
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isChecked: Boolean = true,
    onClick: (() -> Unit) = {},
) {
    val interactionSource = remember { MutableInteractionSource() }
    PreferenceRow(
        title = title,
        description = description,
        icon = painterOf(icon),
        enabled = enabled,
        modifier =
            Modifier.toggleable(
                value = isChecked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { onClick() },
                indication = LocalIndication.current,
                interactionSource = interactionSource,
            ),
    ) {
        Switch(
            checked = isChecked,
            onCheckedChange = null,
            modifier = Modifier.padding(start = 16.dp),
            interactionSource = interactionSource,
        )
    }
}

/** The row opens a page or a dialog, and the switch turns the setting on and off. */
@Composable
fun PreferenceSwitchWithDivider(
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isSwitchEnabled: Boolean = enabled,
    isChecked: Boolean = true,
    onClick: (() -> Unit) = {},
    onChecked: () -> Unit = {},
) {
    PreferenceRow(
        title = title,
        description = description,
        icon = painterOf(icon),
        enabled = enabled,
        modifier =
            Modifier.clickable(
                enabled = enabled,
                onClick = onClick,
                onClickLabel = stringResource(id = R.string.open_settings),
            ),
    ) {
        Switch(
            checked = isChecked,
            onCheckedChange = { onChecked() },
            modifier = Modifier.padding(start = 16.dp).semantics { contentDescription = title },
            enabled = isSwitchEnabled,
        )
    }
}

/** A row on a surface of its own, for the most important thing of a page. */
@Composable
private fun PreferenceCard(
    title: String,
    description: String?,
    icon: ImageVector?,
    modifier: Modifier = Modifier,
    iconColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .then(modifier)
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.padding(end = 16.dp).size(22.dp),
                tint = iconColor,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            if (!description.isNullOrEmpty()) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke()
    }
}

/** Something that the user should look at. */
@Composable
fun PreferencesCautionCard(
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit = {},
) {
    PreferenceCard(
        title = title,
        description = description,
        icon = icon,
        modifier = Modifier.clickable(onClick = onClick),
        iconColor = MaterialTheme.sealColors.warning,
    )
}

@Composable
fun PreferencesHintCard(
    title: String,
    description: String? = null,
    icon: ImageVector? = null,
    onClick: () -> Unit = {},
) {
    PreferenceCard(
        title = title,
        description = description,
        icon = icon,
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** The switch for everything else on its page. */
@Composable
fun PreferenceSwitchWithContainer(
    title: String,
    icon: ImageVector? = null,
    isChecked: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    PreferenceCard(
        title = title,
        description = null,
        icon = icon,
        modifier =
            Modifier.toggleable(
                value = isChecked,
                role = Role.Switch,
                onValueChange = { onClick() },
                interactionSource = interactionSource,
                indication = LocalIndication.current,
            ),
    ) {
        Switch(
            checked = isChecked,
            onCheckedChange = null,
            modifier = Modifier.padding(start = 16.dp),
            interactionSource = interactionSource,
        )
    }
}

@Composable
fun CreditItem(
    title: String,
    license: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit = {},
) {
    PreferenceRow(
        title = title,
        description = license,
        icon = null,
        enabled = enabled,
        modifier = Modifier.clickable(enabled = enabled, onClick = onClick),
    )
}

@Composable
fun TemplateItem(
    label: String = "",
    template: String? = null,
    selected: Boolean = false,
    isMultiSelectEnabled: Boolean = false,
    checked: Boolean = false,
    onClick: () -> Unit = {},
    onSelect: () -> Unit = {},
    onCheckedChange: (Boolean) -> Unit = {},
    onLongClick: () -> Unit = {},
) {
    Row(
        modifier =
            (if (isMultiSelectEnabled)
                    Modifier.toggleable(value = checked, onValueChange = onCheckedChange)
                else
                    Modifier.combinedClickable(
                        onClick = onClick,
                        onClickLabel = stringResource(R.string.edit),
                        onLongClick = onLongClick,
                        onLongClickLabel = stringResource(R.string.multiselect_mode),
                    ))
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(start = PageMargin, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedVisibility(visible = isMultiSelectEnabled) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                modifier = Modifier.padding(end = 16.dp).clearAndSetSemantics {},
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (template != null) {
                Text(
                    text = template,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        AnimatedVisibility(visible = !isMultiSelectEnabled) {
            RadioButton(
                selected = selected,
                onClick = onSelect,
                modifier = Modifier.semantics { contentDescription = label },
            )
        }
    }
}

/** The name of a group of settings. */
@Composable
fun PreferenceSubtitle(
    text: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues =
        PaddingValues(start = PageMargin, end = PageMargin, top = 24.dp, bottom = 6.dp),
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text = text,
        modifier = modifier.padding(contentPadding).semantics { heading() },
        color = color,
        style = MaterialTheme.typography.titleSmall,
    )
}

/** What the user should know about the settings above. */
@Composable
fun PreferenceInfo(
    modifier: Modifier = Modifier,
    text: String,
    icon: ImageVector = Icons.Outlined.Info,
    applyPaddings: Boolean = true,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(
                    if (applyPaddings) PaddingValues(horizontal = PageMargin, vertical = 16.dp)
                    else PaddingValues()
                )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.padding(end = 12.dp, top = 1.dp).size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview
@Composable
private fun PreferencePreview() {
    SealTheme(darkTheme = true) {
        Surface {
            Column {
                PreferenceSwitchWithContainer(title = "Use cookies", isChecked = true) {}
                PreferenceSubtitle(text = "General")
                PreferenceItem(title = "Folder", description = "/Download", icon = Icons.Outlined.Info)
                PreferenceSwitch(title = "Notifications", isChecked = false, icon = Icons.Outlined.Info)
                PreferenceInfo(text = "What this means.")
            }
        }
    }
}
