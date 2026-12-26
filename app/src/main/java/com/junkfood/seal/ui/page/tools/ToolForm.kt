package com.junkfood.seal.ui.page.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PasteFromClipBoardButton
import com.junkfood.seal.ui.theme.sealColors

/**
 * A field that looks like the one for links on Home.
 *
 * @param label what a screen reader calls the field
 * @param trailing the buttons at its end
 */
@Composable
internal fun ToolTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    label: String = placeholder,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(end = 4.dp),
        verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).semantics { contentDescription = label },
            textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            maxLines = maxLines,
            minLines = minLines,
            cursorBrush = SolidColor(MaterialTheme.sealColors.action),
            decorationBox = { field ->
                // The padding is in here, so that a touch next to the text opens the keyboard too.
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 15.dp)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = textStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = minLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    field()
                }
            },
        )
        trailing()
    }
}

/**
 * The field for the link of a YouTube video, with which every tool begins.
 *
 * @param isLoading shows that the page reads the link by itself
 * @param onGo what the keyboard does with the link, if the page has a button for it
 */
@Composable
internal fun ToolLinkField(
    url: String,
    onUrlChange: (String) -> Unit,
    isLoading: Boolean = false,
    onGo: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val keyboardController = LocalSoftwareKeyboardController.current
    ToolTextField(
        value = url,
        onValueChange = onUrlChange,
        placeholder = stringResource(R.string.youtube_link_hint),
        modifier = Modifier.padding(horizontal = 16.dp).padding(top = 8.dp),
        label = stringResource(R.string.video_url),
        keyboardOptions =
            KeyboardOptions(
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Uri,
                imeAction = if (onGo != null) ImeAction.Go else ImeAction.Done,
            ),
        keyboardActions =
            KeyboardActions(
                onGo = {
                    keyboardController?.hide()
                    onGo?.invoke()
                }
            ),
    ) {
        if (isLoading) LoadingSpinner(size = 18.dp)
        if (url.isEmpty()) {
            PasteFromClipBoardButton {
                onUrlChange(it.trim())
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } else {
            ClearButton { onUrlChange("") }
        }
    }
}

/** The name of an option, and below it what can be chosen. */
@Composable
internal fun ToolOption(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 16.dp)) {
        Text(
            text = label,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        content()
    }
}

/** Reads something from a site. That can take minutes, so it can be stopped. */
@Composable
internal fun FetchButton(
    text: String,
    loadingText: String,
    isLoading: Boolean,
    onFetch: () -> Unit,
    onCancel: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(top = 16.dp)
                .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isLoading) {
            LoadingSpinner(modifier = Modifier.padding(start = 4.dp), size = 20.dp)
            Text(
                text = loadingText,
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        } else {
            Button(
                onClick = onFetch,
                modifier = Modifier.weight(1f),
                shape = MaterialTheme.shapes.medium,
            ) {
                Text(text)
            }
        }
    }
}

/** Why a tool could not do its work. */
@Composable
internal fun ToolError(message: String, modifier: Modifier = Modifier) {
    Text(
        text = message,
        modifier = modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 10.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
    )
}
