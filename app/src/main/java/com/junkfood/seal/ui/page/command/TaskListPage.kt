package com.junkfood.seal.ui.page.command

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.NewLabel
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.Downloader
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.intState
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.DownloadButton
import com.junkfood.seal.ui.component.DownloadProgressBar
import com.junkfood.seal.ui.component.EmptyState
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.OutlinedButtonChip
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.PasteFromClipBoardButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SealModalBottomSheet
import com.junkfood.seal.ui.component.SealPage
import com.junkfood.seal.ui.component.SheetTitle
import com.junkfood.seal.ui.page.settings.command.CommandTemplateDialog
import com.junkfood.seal.ui.page.tools.ToolTextField
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.TEMPLATE_ID
import com.junkfood.seal.util.findURLsFromString
import kotlinx.coroutines.launch

/** The downloads that run with a command of the user. */
@Composable
fun TaskListPage(onNavigateBack: () -> Unit, onNavigateToDetail: (Int) -> Unit) {
    var isCreatingTask by remember { mutableStateOf(false) }

    SealPage(
        title = stringResource(R.string.custom_command),
        onNavigateBack = onNavigateBack,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { isCreatingTask = true },
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) {
                Icon(Icons.Outlined.Add, stringResource(R.string.new_task))
            }
        },
    ) {
        val tasks = Downloader.mutableTaskList.values.sortedBy { it.state.sortPriority() }
        if (tasks.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    text = stringResource(R.string.home_empty),
                    hint = stringResource(R.string.custom_command_desc),
                    modifier = Modifier.padding(top = 40.dp),
                )
            }
        }
        items(items = tasks, key = { it.toKey() }) { task ->
            TaskRow(
                task = task,
                onShowLog = { onNavigateToDetail(task.hashCode()) },
                modifier = Modifier.animateItem(),
            )
        }
        // The last row can move out from under the round button.
        item(key = "end") { Spacer(Modifier.height(72.dp)) }
    }

    if (isCreatingTask) NewTaskSheet(onDismissRequest = { isCreatingTask = false })
}

/** What still runs comes first, then what needs a look. */
private fun Downloader.CustomCommandTask.State.sortPriority(): Int =
    when (this) {
        is Downloader.CustomCommandTask.State.Running -> 0
        is Downloader.CustomCommandTask.State.Error -> 1
        Downloader.CustomCommandTask.State.Canceled -> 2
        Downloader.CustomCommandTask.State.Completed -> 3
    }

/** The command, its link, and what yt-dlp said last. A tap opens the whole log. */
@Composable
private fun TaskRow(
    task: Downloader.CustomCommandTask,
    onShowLog: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboardManager = LocalClipboardManager.current
    val state = task.state
    val isRunning = state is Downloader.CustomCommandTask.State.Running
    val isFailed = state is Downloader.CustomCommandTask.State.Error
    // Not every command says how far it is.
    val progress =
        (state as? Downloader.CustomCommandTask.State.Running)?.progress?.takeIf { it > 0 }

    Column(
        modifier =
            modifier
                .clickable(
                    onClickLabel = stringResource(R.string.show_logs),
                    onClick = onShowLog,
                )
                .fillMaxWidth()
                .padding(vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = PageMargin, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = task.template.name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = task.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        stringResource(
                            when {
                                isRunning -> R.string.status_downloading
                                isFailed -> R.string.status_error
                                state is Downloader.CustomCommandTask.State.Canceled ->
                                    R.string.status_canceled
                                else -> R.string.status_completed
                            }
                        ) + progress?.let { " ${it.toInt()}%" }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color =
                        when {
                            isFailed -> MaterialTheme.colorScheme.error
                            isRunning -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
            }
            if (isRunning) {
                TaskAction(Icons.Outlined.Close, R.string.cancel) { task.onCancel() }
            } else if (state !is Downloader.CustomCommandTask.State.Completed) {
                TaskAction(Icons.Outlined.Refresh, R.string.restart) { task.onRestart() }
            }
            MoreMenu { close ->
                SealMenuItem(stringResource(R.string.show_logs), Icons.Outlined.Article) {
                    close()
                    onShowLog()
                }
                SealMenuItem(stringResource(R.string.copy_log), Icons.Outlined.ContentCopy) {
                    close()
                    task.onCopyLog(clipboardManager)
                }
                if (isFailed) {
                    SealMenuItem(
                        stringResource(R.string.copy_error_report),
                        Icons.Outlined.ErrorOutline,
                    ) {
                        close()
                        task.onCopyError(clipboardManager)
                    }
                }
            }
        }
        if (isRunning) {
            DownloadProgressBar(
                progress = progress?.let { it / 100f } ?: -1f,
                modifier = Modifier.padding(horizontal = PageMargin).padding(top = 10.dp),
            )
        }
        if (task.currentLine.isNotBlank()) {
            Text(
                text = task.currentLine,
                modifier = Modifier.padding(horizontal = PageMargin).padding(top = 6.dp),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TaskAction(icon: ImageVector, textId: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(textId),
            modifier = Modifier.size(22.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewTaskSheet(onDismissRequest: () -> Unit) {
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var url by remember { mutableStateOf("") }
    var showTemplateSelectionDialog by remember { mutableStateOf(false) }
    var showTemplateCreatorDialog by remember { mutableStateOf(false) }
    var showTemplateEditorDialog by remember { mutableStateOf(false) }

    val templates by PreferenceUtil.templateListStateFlow.collectAsStateWithLifecycle()
    // The chosen one is a preference, which cannot be observed. The dialogs change it.
    val template =
        remember(
            templates,
            showTemplateCreatorDialog,
            showTemplateSelectionDialog,
            showTemplateEditorDialog,
        ) {
            PreferenceUtil.getTemplate()
        }

    LaunchedEffect(Unit) {
        url =
            findURLsFromString(clipboardManager.getText()?.text.orEmpty(), true).joinToString("\n")
    }

    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismissRequest() }
    }

    SealModalBottomSheet(onDismissRequest = onDismissRequest, sheetState = sheetState) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            TaskCreatorContent(
                url = url,
                onUrlChange = { url = it },
                template = template,
                onSelectTemplate = { showTemplateSelectionDialog = true },
                onEditTemplate = { showTemplateEditorDialog = true },
                onNewTemplate = { showTemplateCreatorDialog = true },
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = ::close,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 1)
                }
                DownloadButton(
                    text = stringResource(R.string.start),
                    onClick = {
                        view.slightHapticFeedback()
                        Downloader.executeCommandWithUrl(url)
                        close()
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }

    if (showTemplateSelectionDialog) {
        TemplatePickerDialog { showTemplateSelectionDialog = false }
    }
    if (showTemplateCreatorDialog) {
        CommandTemplateDialog(
            onDismissRequest = { showTemplateCreatorDialog = false },
            confirmationCallback = { TEMPLATE_ID.updateInt(it) },
        )
    }
    if (showTemplateEditorDialog) {
        CommandTemplateDialog(
            commandTemplate = template,
            onDismissRequest = { showTemplateEditorDialog = false },
        )
    }
}

@Composable
private fun TaskCreatorContent(
    url: String,
    onUrlChange: (String) -> Unit,
    template: CommandTemplate,
    onSelectTemplate: () -> Unit,
    onEditTemplate: () -> Unit,
    onNewTemplate: () -> Unit,
) {
    SheetTitle(stringResource(R.string.new_task))
    Text(
        text = stringResource(R.string.custom_command_desc),
        modifier = Modifier.padding(bottom = 16.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    ToolTextField(
        value = url,
        onValueChange = onUrlChange,
        placeholder = stringResource(R.string.video_url),
        singleLine = false,
        minLines = 3,
        maxLines = 3,
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
    ) {
        if (url.isEmpty()) PasteFromClipBoardButton(onUrlChange)
        else ClearButton { onUrlChange("") }
    }
    FlowRow(
        modifier = Modifier.padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButtonChip(
            icon = Icons.Outlined.Code,
            label = template.name,
            onClick = onSelectTemplate,
        )
        OutlinedButtonChip(
            icon = Icons.Outlined.Edit,
            label = stringResource(R.string.edit_template, template.name),
            onClick = onEditTemplate,
        )
        OutlinedButtonChip(
            icon = Icons.Outlined.NewLabel,
            label = stringResource(R.string.new_template),
            onClick = onNewTemplate,
        )
    }
}

@Composable
fun TemplatePickerDialog(onDismissRequest: () -> Unit = {}) {
    val templateList by PreferenceUtil.templateListStateFlow.collectAsStateWithLifecycle()
    var selectedId by TEMPLATE_ID.intState
    val listState =
        rememberLazyListState(
            initialFirstVisibleItemIndex =
                templateList.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
        )

    SealDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = { DismissButton(onClick = onDismissRequest) },
        title = { Text(stringResource(R.string.template_selection)) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 450.dp), state = listState) {
                items(templateList) {
                    TemplateChoice(template = it, isSelected = it.id == selectedId) {
                        selectedId = it.id
                        TEMPLATE_ID.updateInt(it.id)
                        onDismissRequest()
                    }
                }
            }
        },
        isList = true,
    )
}

@Composable
private fun TemplateChoice(template: CommandTemplate, isSelected: Boolean, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier.selectable(
                    selected = isSelected,
                    role = Role.RadioButton,
                    onClick = onClick,
                )
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(
            selected = isSelected,
            onClick = null,
            modifier = Modifier.padding(end = 16.dp),
        )
        Column {
            Text(
                text = template.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = template.template.replace("\n", " "),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
