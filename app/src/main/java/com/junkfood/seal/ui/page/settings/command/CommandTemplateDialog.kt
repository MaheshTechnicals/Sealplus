package com.junkfood.seal.ui.page.settings.command

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.database.objects.OptionShortcut
import com.junkfood.seal.ui.component.AddButton
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.LinkButton
import com.junkfood.seal.ui.component.PasteFromClipBoardButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.ShortcutChip
import com.junkfood.seal.util.DatabaseUtil
import kotlinx.coroutines.launch

@Preview
@Composable
fun CommandTemplateDialog(
    commandTemplate: CommandTemplate = CommandTemplate(0, "", ""),
    newTemplate: Boolean = commandTemplate.id == 0,
    onDismissRequest: () -> Unit = {},
    confirmationCallback: (Int) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var templateText by remember { mutableStateOf(commandTemplate.template) }
    var templateName by remember { mutableStateOf(commandTemplate.name) }
    var isError by remember { mutableStateOf(false) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        // A touch next to the dialog must not throw away a long command.
        properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = false),
        title = { Text(stringResource(if (newTemplate) R.string.new_template else R.string.edit)) },
        confirmButton = {
            ConfirmButton {
                if (templateName.isBlank()) {
                    isError = true
                } else {
                    scope.launch {
                        val id =
                            if (newTemplate) {
                                DatabaseUtil.insertTemplate(
                                        CommandTemplate(0, templateName, templateText)
                                    )
                                    .toInt()
                            } else {
                                DatabaseUtil.updateTemplate(
                                    commandTemplate.copy(
                                        name = templateName,
                                        template = templateText,
                                    )
                                )
                                commandTemplate.id
                            }
                        confirmationCallback(id)
                        onDismissRequest()
                    }
                }
            }
        },
        dismissButton = { DismissButton(onClick = onDismissRequest) },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.edit_template_desc))
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    value = templateName,
                    onValueChange = {
                        templateName = it
                        isError = false
                    },
                    label = { Text(stringResource(R.string.template_label)) },
                    maxLines = 1,
                    isError = isError,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    shape = MaterialTheme.shapes.medium,
                )
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
                    value = templateText,
                    onValueChange = { templateText = it },
                    textStyle =
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    trailingIcon = {
                        if (templateText.isEmpty()) PasteFromClipBoardButton { templateText = it }
                        else ClearButton { templateText = "" }
                    },
                    label = { Text(stringResource(R.string.custom_command_template)) },
                    maxLines = 12,
                    minLines = 3,
                    shape = MaterialTheme.shapes.medium,
                )
                // Its text starts where the text above starts.
                LinkButton(modifier = Modifier.offset(x = (-12).dp))
            }
        },
    )
}

@Composable
fun OptionChipsDialog(onDismissRequest: () -> Unit = {}) {
    val scope = rememberCoroutineScope()
    val shortcuts by remember { DatabaseUtil.getShortcuts() }.collectAsState(emptyList())
    var text by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val softwareKeyboardController = LocalSoftwareKeyboardController.current
    val addShortcut: () -> Unit = {
        scope.launch {
            val option = text.trim()
            if (option.isNotEmpty() && shortcuts.none { it.option == option }) {
                DatabaseUtil.insertShortcut(OptionShortcut(option = option))
            }
            text = ""
        }
    }
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(stringResource(R.string.edit_shortcuts)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.edit_shortcuts_desc),
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                FlowRow(
                    modifier =
                        // Leaves room for the text field below when the screen is low.
                        Modifier.weight(1f, fill = false)
                            .heightIn(max = 400.dp)
                            .verticalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    shortcuts.forEach { item ->
                        ShortcutChip(
                            text = item.option,
                            onRemove = { scope.launch { DatabaseUtil.deleteShortcut(item) } },
                        )
                    }
                }
                val label = stringResource(R.string.shortcuts)
                OutlinedTextField(
                    modifier =
                        Modifier.fillMaxWidth().padding(top = 8.dp).semantics {
                            contentDescription = label
                        },
                    value = text,
                    onValueChange = { text = it },
                    textStyle =
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    trailingIcon = {
                        AddButton(onClick = addShortcut, enabled = text.isNotEmpty())
                    },
                    keyboardActions =
                        KeyboardActions(
                            onDone = {
                                addShortcut()
                                softwareKeyboardController?.hide()
                                focusManager.moveFocus(FocusDirection.Down)
                            }
                        ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    maxLines = 2,
                    shape = MaterialTheme.shapes.medium,
                )
            }
        },
        confirmButton = {
            ConfirmButton(
                text = stringResource(androidx.appcompat.R.string.abc_action_mode_done),
                onClick = onDismissRequest,
            )
        },
    )
}
