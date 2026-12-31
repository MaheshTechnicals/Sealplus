package com.junkfood.seal.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.junkfood.seal.R

private val DialogPadding = 24.dp

@Composable
fun HelpDialog(
    text: String,
    onDismissRequest: () -> Unit = {},
    dismissButton: @Composable (() -> Unit)? = null,
    confirmButton: @Composable () -> Unit = {
        ConfirmButton(text = stringResource(id = R.string.got_it)) { onDismissRequest() }
    },
) {
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(id = R.string.how_does_it_work)) },
        text = { Text(text = text) },
        confirmButton = confirmButton,
        dismissButton = dismissButton,
    )
}

/**
 * Every dialog of the app.
 *
 * @param icon for a short question. The dialog is centered then
 * @param isDanger something is deleted or turned off, which the color of the icon shows
 * @param isList the content is a list of rows. They go from one side to the other, so that the
 *   whole row reacts to a touch, and have the padding of the dialog themselves.
 */
@Composable
fun SealDialog(
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable (() -> Unit)?,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: ImageVector? = null,
    isDanger: Boolean = false,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    isList: Boolean = false,
    properties: DialogProperties = DialogProperties(),
) {
    val isCentered = icon != null
    val textAlign = if (isCentered) TextAlign.Center else TextAlign.Unspecified
    val alignment = if (isCentered) Alignment.Center else Alignment.CenterStart
    DialogCard(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        cardModifier = Modifier.widthIn(min = 280.dp, max = 460.dp),
        properties = properties,
    ) {
        Column(modifier = Modifier.padding(vertical = DialogPadding)) {
            if (icon != null) {
                DialogIcon(
                    icon = icon,
                    isDanger = isDanger,
                    modifier =
                        Modifier.align(Alignment.CenterHorizontally).padding(bottom = 16.dp),
                )
            }
            if (title != null) {
                ProvideTextStyle(MaterialTheme.typography.headlineSmall.copy(textAlign = textAlign)) {
                    Box(
                        modifier =
                            Modifier.fillMaxWidth()
                                .padding(horizontal = DialogPadding)
                                .padding(bottom = 8.dp)
                                .semantics { heading() },
                        contentAlignment = alignment,
                    ) {
                        title()
                    }
                }
            }
            if (text != null) {
                CompositionLocalProvider(
                    LocalContentColor provides
                        if (isList) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    ProvideTextStyle(MaterialTheme.typography.bodyMedium.copy(textAlign = textAlign)) {
                        Box(
                            modifier =
                                Modifier.weight(1f, fill = false)
                                    .fillMaxWidth()
                                    .padding(horizontal = if (isList) 0.dp else DialogPadding),
                            contentAlignment = alignment,
                        ) {
                            text()
                        }
                    }
                }
            }
            if (confirmButton != null || dismissButton != null) {
                DialogButtons(
                    confirmButton = confirmButton,
                    dismissButton = dismissButton,
                    modifier = Modifier.padding(horizontal = DialogPadding).padding(top = 20.dp),
                )
            }
        }
    }
}

/** The window of a dialog with its motion, and the surface in it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DialogCard(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    cardModifier: Modifier = Modifier,
    properties: DialogProperties = DialogProperties(),
    content: @Composable () -> Unit,
) {
    BasicAlertDialog(onDismissRequest = onDismissRequest, modifier = modifier, properties = properties) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        DisposableEffect(window) {
            window?.setWindowAnimations(R.style.Motion_SealPlus_Dialog)
            onDispose {}
        }
        Surface(
            modifier = cardModifier,
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            // On a dark page, a shadow does not show where the dialog ends.
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            content = content,
        )
    }
}

@Composable
private fun DialogIcon(icon: ImageVector, isDanger: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            modifier
                .size(52.dp)
                .background(
                    color = if (isDanger) colors.errorContainer else colors.surfaceContainerHighest,
                    shape = CircleShape,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (isDanger) colors.onErrorContainer else colors.onSurface,
        )
    }
}

/**
 * Two buttons have half of the width each. When a label does not fit into its half, with a long
 * translation or a big font, they are below each other.
 */
@Composable
private fun DialogButtons(
    confirmButton: @Composable (() -> Unit)?,
    dismissButton: @Composable (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier,
        content = {
            // Each in a box, so that there is one thing to measure for each.
            if (dismissButton != null) Box(propagateMinConstraints = true) { dismissButton() }
            if (confirmButton != null) Box(propagateMinConstraints = true) { confirmButton() }
        },
    ) { buttons, constraints ->
        val gap = 8.dp.roundToPx()
        val width = constraints.maxWidth
        val half = (width - gap) / 2
        val isRow =
            buttons.size == 2 &&
                buttons.all { it.maxIntrinsicWidth(Constraints.Infinity) <= half }
        if (isRow) {
            val placeables = buttons.map { it.measure(Constraints.fixedWidth(half)) }
            layout(width, placeables.maxOf { it.height }) {
                placeables.forEachIndexed { i, button -> button.placeRelative(i * (half + gap), 0) }
            }
        } else {
            // The one that goes on is on top.
            val placeables = buttons.map { it.measure(Constraints.fixedWidth(width)) }.asReversed()
            layout(width, placeables.sumOf { it.height }) {
                var y = 0
                for (button in placeables) {
                    button.placeRelative(0, y)
                    y += button.height
                }
            }
        }
    }
}

/** The name of a group inside of a dialog. */
@Composable
fun DialogSubtitle(modifier: Modifier = Modifier, text: String) {
    Text(
        text = text,
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = DialogPadding)
                .padding(top = 16.dp, bottom = 4.dp)
                .semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.titleSmall,
    )
}
