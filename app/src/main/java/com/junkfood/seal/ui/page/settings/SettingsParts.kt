package com.junkfood.seal.ui.page.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSingleChoiceItem
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import kotlin.math.roundToInt

/** What a dialog is about, above its rows. Only for dialogs with `isList = true`. */
@Composable
internal fun DialogDescription(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A row of a dialog that does something. Only for dialogs with `isList = true`. */
@Composable
internal fun DialogActionItem(text: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 46.dp)
                .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.padding(end = 16.dp).size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** A field that opens a menu with [options]. Takes less room than a list with all of them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> SelectField(
    label: String,
    value: String,
    options: List<T>,
    optionText: @Composable (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var isOpen by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = isOpen,
        onExpandedChange = { isOpen = it && enabled },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            modifier =
                Modifier.fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled),
            enabled = enabled,
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = isOpen) },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
        )
        ExposedDropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            shape = MaterialTheme.shapes.medium,
            // One step lighter than the dialog below it.
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            options.forEach { option ->
                SealMenuItem(text = optionText(option)) {
                    isOpen = false
                    onSelect(option)
                }
            }
        }
    }
}

/**
 * A thin slider with a round thumb.
 *
 * @param description what it changes, for the screen reader
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThinSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    description: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors =
        SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant)
    Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = description },
        enabled = enabled,
        onValueChangeFinished = onValueChangeFinished,
        colors = colors,
        interactionSource = interactionSource,
        steps = steps,
        thumb = {
            Box(
                modifier =
                    Modifier.size(18.dp)
                        .background(
                            color =
                                if (enabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                            shape = CircleShape,
                        )
            )
        },
        track = { state ->
            SliderDefaults.Track(
                sliderState = state,
                modifier = Modifier.height(4.dp),
                enabled = enabled,
                colors = colors,
                // The value is written above the slider. Marks for up to 100 steps would be noise.
                drawStopIndicator = {},
                drawTick = { _, _ -> },
                thumbTrackGapSize = 0.dp,
            )
        },
        valueRange = valueRange,
    )
}

/** A number that is set with a slider. */
@Composable
internal fun SliderItem(
    title: String,
    description: String,
    icon: ImageVector,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean = true,
    /** What the user reads below both ends. The slider itself may count something else. */
    ends: Pair<Int, Int> = valueRange.start.roundToInt() to valueRange.endInclusive.roundToInt(),
) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 10.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.padding(top = 2.dp, end = 18.dp).size(22.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f).alignByBaseline(),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = valueText,
                    modifier = Modifier.padding(start = 16.dp).alignByBaseline(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ThinSlider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                steps = steps,
                description = title,
                enabled = enabled,
                onValueChangeFinished = onValueChangeFinished,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                ends.toList().forEach {
                    Text(
                        text = it.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The name of [value], or that of [default] when an older version saved something else. */
@Composable
internal fun choiceText(choices: List<Pair<Int, Int>>, value: Int, default: Int): String {
    val choice =
        choices.firstOrNull { it.first == value } ?: choices.first { it.first == default }
    return stringResource(choice.second)
}

@Composable
internal fun ChoiceDialog(
    title: String,
    choices: List<Pair<Int, Int>>,
    initialChoice: Int,
    onDismissRequest: () -> Unit,
    description: String? = null,
    onConfirm: (Int) -> Unit,
) {
    var selected by remember { mutableIntStateOf(initialChoice) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(title) },
        isList = true,
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                if (description != null) DialogDescription(text = description)
                choices.forEach { (choice, textId) ->
                    DialogSingleChoiceItem(
                        text = stringResource(textId),
                        selected = selected == choice,
                    ) {
                        selected = choice
                    }
                }
            }
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.cancel), onClick = onDismissRequest)
        },
        confirmButton = {
            ConfirmButton(text = stringResource(R.string.okay)) {
                onConfirm(selected)
                onDismissRequest()
            }
        },
    )
}
