package com.junkfood.seal.ui.page.tools

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.component.DestructiveButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.EmptyState
import com.junkfood.seal.ui.component.MediaThumbnail
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SectionHeader
import com.junkfood.seal.util.makeToast

/** What a row shows of a saved entry. */
internal data class SavedEntry(
    val thumbnailUrl: String,
    val title: String,
    val meta: String,
    val url: String,
    val duration: String? = null,
)

/** Which saved entries are picked, and which ones the user is asked about before they go. */
@Stable
internal class SavedEntriesState {
    var isSelecting by mutableStateOf(false)
        private set

    val selectedIds = mutableStateListOf<Int>()

    var idsToDelete by mutableStateOf(emptySet<Int>())

    fun startSelecting(id: Int) {
        isSelecting = true
        if (id !in selectedIds) selectedIds.add(id)
    }

    fun toggle(id: Int) {
        if (!selectedIds.remove(id)) selectedIds.add(id)
    }

    fun stopSelecting() {
        isSelecting = false
        selectedIds.clear()
    }
}

/** @param isEmpty there is nothing left to pick from */
@Composable
internal fun rememberSavedEntriesState(isEmpty: Boolean): SavedEntriesState {
    val state = remember { SavedEntriesState() }
    LaunchedEffect(isEmpty) { if (isEmpty) state.stopSelecting() }
    BackHandler(state.isSelecting) { state.stopSelecting() }
    return state
}

/** The list of what a tool has saved. A long press starts to pick several entries. */
internal fun <T> LazyListScope.savedEntries(
    entries: List<T>,
    state: SavedEntriesState,
    titleId: Int,
    emptyTextId: Int,
    emptyHintId: Int,
    idOf: (T) -> Int,
    onOpen: (Int) -> Unit,
    describe: @Composable (T) -> SavedEntry,
) {
    item(key = "saved header") {
        SectionHeader(
            text = stringResource(titleId),
            // As high as with the buttons, so that nothing moves when they appear.
            modifier = Modifier.animateItem().padding(top = 20.dp).heightIn(min = 48.dp),
            count = entries.size.takeIf { it > 0 },
        ) {
            if (state.isSelecting) {
                if (state.selectedIds.isNotEmpty()) {
                    IconButton(onClick = { state.idsToDelete = state.selectedIds.toSet() }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = stringResource(R.string.delete_selected),
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                TextButton(onClick = { state.stopSelecting() }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
    if (entries.isEmpty()) {
        item(key = "saved empty") {
            EmptyState(
                text = stringResource(emptyTextId),
                hint = stringResource(emptyHintId),
                modifier = Modifier.animateItem(),
            )
        }
    }
    items(items = entries, key = { idOf(it) }) { entry ->
        val id = idOf(entry)
        SavedEntryRow(
            entry = describe(entry),
            isSelecting = state.isSelecting,
            isSelected = id in state.selectedIds,
            onOpen = { onOpen(id) },
            onToggle = { state.toggle(id) },
            onStartSelecting = { state.startSelecting(id) },
            onDelete = { state.idsToDelete = setOf(id) },
            modifier = Modifier.animateItem(),
        )
    }
}

@Composable
private fun SavedEntryRow(
    entry: SavedEntry,
    isSelecting: Boolean,
    isSelected: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onStartSelecting: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    VideoRow(
        thumbnailUrl = entry.thumbnailUrl,
        title = entry.title,
        duration = entry.duration,
        modifier =
            modifier
                .background(
                    if (isSelected) MaterialTheme.colorScheme.surfaceContainer
                    else Color.Transparent
                )
                .then(
                    if (isSelecting) {
                        Modifier.toggleable(
                            value = isSelected,
                            role = Role.Checkbox,
                            onValueChange = { onToggle() },
                        )
                    } else {
                        Modifier.combinedClickable(
                            onClick = onOpen,
                            onLongClickLabel = stringResource(R.string.multiselect_mode),
                            onLongClick = onStartSelecting,
                        )
                    }
                ),
        trailing = {
            if (isSelecting) {
                // As wide as the button of the menu.
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = null,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            } else {
                MoreMenu { close ->
                    if (entry.url.isNotBlank()) {
                        SealMenuItem(stringResource(R.string.copy_link), Icons.Outlined.Link) {
                            close()
                            clipboardManager.setText(AnnotatedString(entry.url))
                            context.makeToast(R.string.link_copied)
                        }
                    }
                    SealMenuItem(
                        stringResource(R.string.delete),
                        Icons.Outlined.Delete,
                        isDestructive = true,
                    ) {
                        close()
                        onDelete()
                    }
                }
            }
        },
    ) {
        if (entry.meta.isNotEmpty()) MetaLine(entry.meta)
    }
}

/** Asks before saved entries are deleted. [textId] is a plural with the number of them. */
@Composable
internal fun DeleteSavedEntriesDialog(
    state: SavedEntriesState,
    titleId: Int,
    textId: Int,
    onDelete: (Set<Int>) -> Unit,
) {
    val ids = state.idsToDelete
    if (ids.isEmpty()) return
    val close = { state.idsToDelete = emptySet() }
    SealDialog(
        onDismissRequest = close,
        icon = Icons.Outlined.Delete,
        isDanger = true,
        title = { Text(stringResource(titleId)) },
        text = { Text(pluralStringResource(textId, ids.size, ids.size)) },
        confirmButton = {
            DestructiveButton(stringResource(R.string.delete)) {
                onDelete(ids)
                state.stopSelecting()
                close()
            }
        },
        dismissButton = { DismissButton(onClick = close) },
    )
}

/** A video with its picture. [info] is what is below the title. */
@Composable
internal fun VideoRow(
    thumbnailUrl: String?,
    title: String,
    modifier: Modifier = Modifier,
    duration: String? = null,
    trailing: @Composable () -> Unit = {},
    info: @Composable ColumnScope.() -> Unit,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(start = PageMargin, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MediaThumbnail(model = thumbnailUrl, label = duration)
        Column(
            modifier = Modifier.weight(1f).padding(start = 14.dp, end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title.ifBlank { stringResource(R.string.untitled_video) },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            info()
        }
        trailing()
    }
}

@Composable
internal fun MetaLine(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}
