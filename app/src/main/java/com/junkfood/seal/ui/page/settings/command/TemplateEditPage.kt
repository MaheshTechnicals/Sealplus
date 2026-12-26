package com.junkfood.seal.ui.page.settings.command

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.LinkButton
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PasteFromClipBoardButton
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.SectionHeader
import com.junkfood.seal.ui.component.ShortcutChip
import com.junkfood.seal.ui.page.tools.ToolOption
import com.junkfood.seal.ui.page.tools.ToolTextField
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.PreferenceUtil
import kotlinx.coroutines.launch

/** @param templateId 0 or less for a new template */
@Composable
fun TemplateEditPage(onDismissRequest: () -> Unit, templateId: Int) {
    val scope = rememberCoroutineScope()
    val commandTemplate =
        PreferenceUtil.templateListStateFlow.collectAsState().value.find { it.id == templateId }
            ?: CommandTemplate(0, "", "")
    val shortcuts by remember { DatabaseUtil.getShortcuts() }.collectAsState(emptyList())

    var templateText by remember { mutableStateOf(commandTemplate.template) }
    var templateName by remember { mutableStateOf(commandTemplate.name) }
    var isEditingShortcuts by remember { mutableStateOf(false) }

    SealPage(
        title = stringResource(if (templateId <= 0) R.string.new_template else R.string.edit),
        modifier = Modifier.imePadding(),
        onNavigateBack = onDismissRequest,
        actions = {
            TextButton(
                onClick = {
                    scope.launch {
                        commandTemplate.copy(name = templateName, template = templateText).run {
                            if (id == 0) DatabaseUtil.insertTemplate(this)
                            else DatabaseUtil.updateTemplate(this)
                        }
                        onDismissRequest()
                    }
                },
                enabled = templateName.isNotEmpty(),
            ) {
                Text(stringResource(androidx.appcompat.R.string.abc_action_mode_done))
            }
        },
    ) {
        item(key = "name") {
            val label = stringResource(R.string.template_label)
            ToolOption(label) {
                ToolTextField(
                    value = templateName,
                    onValueChange = { templateName = it },
                    placeholder = "",
                    label = label,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                )
            }
        }
        item(key = "command") {
            val label = stringResource(R.string.custom_command_template)
            ToolOption(label) {
                ToolTextField(
                    value = templateText,
                    onValueChange = { templateText = it },
                    placeholder = "",
                    label = label,
                    singleLine = false,
                    minLines = 6,
                    maxLines = 12,
                    textStyle =
                        MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                ) {
                    if (templateText.isEmpty()) PasteFromClipBoardButton { templateText = it }
                    else ClearButton { templateText = "" }
                }
            }
            Text(
                text = stringResource(R.string.edit_template_desc),
                modifier = Modifier.padding(horizontal = PageMargin).padding(top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            LinkButton(modifier = Modifier.padding(start = 4.dp, top = 4.dp))
        }
        item(key = "shortcuts") {
            SectionHeader(
                text = stringResource(R.string.shortcuts),
                modifier = Modifier.padding(top = 16.dp),
            ) {
                IconButton(onClick = { isEditingShortcuts = true }) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.edit_shortcuts),
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FlowRow(
                modifier = Modifier.padding(horizontal = PageMargin),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                shortcuts.forEach { item ->
                    ShortcutChip(
                        text = item.option,
                        onClick = {
                            templateText =
                                if (templateText.isEmpty()) item.option
                                else
                                    templateText.removeSuffix(" ").removeSuffix("\n") +
                                        "\n${item.option}"
                        },
                    )
                }
            }
        }
    }
    if (isEditingShortcuts) OptionChipsDialog { isEditingShortcuts = false }
}
