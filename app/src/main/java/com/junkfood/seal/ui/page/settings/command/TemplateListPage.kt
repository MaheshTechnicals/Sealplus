package com.junkfood.seal.ui.page.settings.command

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AssignmentReturn
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentPasteGo
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.database.backup.BackupUtil
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.ToastKind
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DestructiveButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.HelpDialog
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.PreferenceItem
import com.junkfood.seal.ui.component.PreferenceSubtitle
import com.junkfood.seal.ui.component.PreferenceSwitchWithContainer
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.TemplateItem
import com.junkfood.seal.ui.component.pageWidth
import com.junkfood.seal.ui.page.settings.about.YtdlpRepository
import com.junkfood.seal.util.CUSTOM_COMMAND
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.TEMPLATE_ID
import com.junkfood.seal.util.makeToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun TemplateListPage(onNavigateBack: () -> Unit, onNavigateToEditPage: (Int) -> Unit) {
    val templates by PreferenceUtil.templateListStateFlow.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var showHelpDialog by remember { mutableStateOf(false) }

    var isMultiSelectEnabled by remember { mutableStateOf(false) }

    val selectedTemplates = remember { mutableStateListOf<CommandTemplate>() }
    LaunchedEffect(isMultiSelectEnabled) {
        if (!isMultiSelectEnabled) {
            // The bar with their number is still on its way out.
            delay(200)
            selectedTemplates.clear()
        }
    }

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showShortcutsDialog by remember { mutableStateOf(false) }
    var isCustomCommandEnabled by remember { mutableStateOf(CUSTOM_COMMAND.getBoolean()) }

    var selectedTemplateId by TEMPLATE_ID.intState

    BackHandler(isMultiSelectEnabled) { isMultiSelectEnabled = false }

    fun showExported(count: Int) =
        context.makeToast(context.getString(R.string.template_exported).format(count), ToastKind.Success)

    SealPage(
        title =
            stringResource(
                if (isMultiSelectEnabled) R.string.custom_command_template
                else R.string.custom_command
            ),
        onNavigateBack = onNavigateBack,
        actions = {
            IconButton(
                onClick = {
                    view.slightHapticFeedback()
                    showHelpDialog = true
                }
            ) {
                Icon(Icons.Outlined.HelpOutline, stringResource(R.string.how_does_it_work))
            }
            if (!isMultiSelectEnabled) {
                MoreMenu { close ->
                    SealMenuItem(
                        stringResource(R.string.export_to_clipboard),
                        Icons.Outlined.ContentPasteGo,
                    ) {
                        close()
                        scope.launch {
                            clipboardManager.setText(
                                AnnotatedString(BackupUtil.exportTemplatesToJson())
                            )
                            showExported(templates.size)
                        }
                    }
                    SealMenuItem(
                        stringResource(R.string.import_from_clipboard),
                        Icons.Outlined.AssignmentReturn,
                    ) {
                        close()
                        val json = clipboardManager.getText()?.text.orEmpty()
                        if (json.isNotEmpty()) {
                            scope.launch {
                                val count = DatabaseUtil.importTemplatesFromJson(json)
                                context.makeToast(
                                    context.getString(R.string.template_imported).format(count),
                                    ToastKind.Success,
                                )
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = isMultiSelectEnabled,
                enter = expandVertically(expandFrom = Alignment.Top),
                exit = shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                SelectionBar(
                    selectedCount = selectedTemplates.size,
                    totalCount = templates.size,
                    onSelectAll = {
                        view.slightHapticFeedback()
                        selectedTemplates.clear()
                        selectedTemplates.addAll(templates)
                    },
                    onSelectNone = {
                        view.slightHapticFeedback()
                        selectedTemplates.clear()
                    },
                    onExport = {
                        view.slightHapticFeedback()
                        clipboardManager.setText(
                            AnnotatedString(
                                BackupUtil.exportTemplatesToJson(
                                    templates = selectedTemplates,
                                    shortcuts = emptyList(),
                                )
                            )
                        )
                        showExported(selectedTemplates.size)
                    },
                    onDelete = {
                        view.slightHapticFeedback()
                        showDeleteDialog = true
                    },
                )
            }
        },
    ) {
        item(key = "switch") {
            PreferenceSwitchWithContainer(
                title = stringResource(R.string.use_custom_command),
                isChecked = isCustomCommandEnabled,
                onClick = {
                    isCustomCommandEnabled = !isCustomCommandEnabled
                    PreferenceUtil.updateValue(CUSTOM_COMMAND, isCustomCommandEnabled)
                },
            )
        }
        item(key = "title") {
            PreferenceSubtitle(text = stringResource(R.string.custom_command_template))
        }
        items(items = templates, key = { it.id }) { commandTemplate ->
            TemplateItem(
                label = commandTemplate.name,
                template = commandTemplate.template,
                selected = selectedTemplateId == commandTemplate.id,
                isMultiSelectEnabled = isMultiSelectEnabled,
                onCheckedChange = {
                    if (selectedTemplates.contains(commandTemplate))
                        selectedTemplates.remove(commandTemplate)
                    else selectedTemplates.add(commandTemplate)
                },
                checked = selectedTemplates.contains(commandTemplate),
                onClick = { onNavigateToEditPage(commandTemplate.id) },
                onSelect = {
                    selectedTemplateId = commandTemplate.id
                    PreferenceUtil.encodeInt(TEMPLATE_ID, selectedTemplateId)
                },
                onLongClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                    isMultiSelectEnabled = true
                    selectedTemplates.add(commandTemplate)
                },
            )
        }
        if (!isMultiSelectEnabled) {
            item(key = "new") {
                PreferenceItem(
                    title = stringResource(R.string.new_template),
                    icon = Icons.Outlined.Add,
                    onClick = { onNavigateToEditPage(-1) },
                )
            }
            item(key = "shortcuts") {
                PreferenceItem(
                    title = stringResource(R.string.edit_shortcuts),
                    icon = Icons.Outlined.BookmarkAdd,
                    onClick = { showShortcutsDialog = true },
                )
            }
        }
    }

    if (showDeleteDialog) {
        SealDialog(
            onDismissRequest = { showDeleteDialog = false },
            icon = Icons.Outlined.Delete,
            isDanger = true,
            title = { Text(stringResource(R.string.remove_template)) },
            text = {
                Text(
                    stringResource(
                        R.string.remove_multiple_templates_msg,
                        pluralStringResource(
                            id = R.plurals.item_count,
                            count = selectedTemplates.size,
                            selectedTemplates.size,
                        ),
                    )
                )
            },
            dismissButton = { DismissButton { showDeleteDialog = false } },
            confirmButton = {
                DestructiveButton(stringResource(R.string.remove)) {
                    scope.launch {
                        withContext(Dispatchers.IO) {
                            DatabaseUtil.deleteTemplates(selectedTemplates)
                        }
                        isMultiSelectEnabled = false
                    }
                    showDeleteDialog = false
                }
            },
        )
    }

    if (showShortcutsDialog) OptionChipsDialog { showShortcutsDialog = false }

    val uriHandler = LocalUriHandler.current
    if (showHelpDialog) {
        HelpDialog(
            text = stringResource(R.string.custom_command_usage_msg),
            onDismissRequest = { showHelpDialog = false },
        ) {
            ConfirmButton(stringResource(R.string.learn_more)) {
                showHelpDialog = false
                uriHandler.openUri(YtdlpRepository)
            }
        }
    }

    LaunchedEffect(templates.size) {
        if (templates.isNotEmpty() && templates.find { it.id == selectedTemplateId } == null) {
            selectedTemplateId = templates.first().id
            PreferenceUtil.encodeInt(TEMPLATE_ID, selectedTemplateId)
        }
    }
}

/** What can be done with the picked templates. */
@Composable
private fun SelectionBar(
    selectedCount: Int,
    totalCount: Int,
    onSelectAll: () -> Unit,
    onSelectNone: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val state =
        when (selectedCount) {
            totalCount -> ToggleableState.On
            0 -> ToggleableState.Off
            else -> ToggleableState.Indeterminate
        }
    Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            modifier =
                Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                        )
                    )
                    .pageWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TriStateCheckbox(
                state = state,
                onClick = if (state == ToggleableState.On) onSelectNone else onSelectAll,
            )
            Text(
                text = stringResource(R.string.selected_item_count, selectedCount),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
            )
            IconButton(onClick = onExport, enabled = selectedCount > 0) {
                Icon(
                    imageVector = Icons.Outlined.ContentPasteGo,
                    contentDescription = stringResource(R.string.export_to_clipboard),
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(onClick = onDelete, enabled = selectedCount > 0) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.remove),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
