package com.junkfood.seal.ui.page.videolist

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.component.FileGroup
import com.junkfood.seal.ui.component.FileGroupItem
import com.junkfood.seal.ui.component.MediaListItem
import com.junkfood.seal.ui.component.OpenGroups
import com.junkfood.seal.ui.component.mediaIcon
import com.junkfood.seal.ui.component.pageWidth
import com.junkfood.seal.ui.page.home.GroupPart
import com.junkfood.seal.ui.page.home.entryTitle
import com.junkfood.seal.ui.page.home.groupNote
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.HistoryEntry
import com.junkfood.seal.util.explainUnopened
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.shortSizeText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * What the user does with the files in a list of downloads. Home and Downloads share everything in
 * this file, so that both work in the same way.
 */
@Stable
internal class HistoryListState {
    /** Each file has a check box, and a tap chooses it. */
    var isSelecting by mutableStateOf(false)

    /** The one whose details are open. */
    var shownFile by mutableStateOf<DownloadedVideoInfo?>(null)

    /** Those that the user is asked about. */
    var filesToRemove by mutableStateOf(emptyList<DownloadedVideoInfo>())

    private val selectedIds = mutableStateMapOf<Int, Unit>()

    fun isSelected(file: DownloadedVideoInfo): Boolean = file.id in selectedIds

    fun selectedOf(files: List<DownloadedVideoInfo>): List<DownloadedVideoInfo> = files.filter(::isSelected)

    fun stateOf(files: List<DownloadedVideoInfo>): ToggleableState =
        when (files.count(::isSelected)) {
            0 -> ToggleableState.Off
            files.size -> ToggleableState.On
            else -> ToggleableState.Indeterminate
        }

    fun startSelecting(files: List<DownloadedVideoInfo>) {
        isSelecting = true
        files.forEach { selectedIds[it.id] = Unit }
    }

    /** Chooses all of [files], or none of them when all were chosen. */
    fun toggle(files: List<DownloadedVideoInfo>) {
        if (stateOf(files) == ToggleableState.On) files.forEach { selectedIds.remove(it.id) }
        else files.forEach { selectedIds[it.id] = Unit }
    }

    /** Nothing may stay chosen that the user cannot see any more. */
    fun keepOnly(files: List<DownloadedVideoInfo>) {
        selectedIds.keys.retainAll(files.mapTo(HashSet()) { it.id })
    }

    fun clearSelection() = selectedIds.clear()
}

@Composable
internal fun rememberHistoryListState(): HistoryListState {
    val state = remember { HistoryListState() }
    LaunchedEffect(state.isSelecting) {
        if (!state.isSelecting) {
            // Not before the bar is gone. It would count down to 0 while it leaves.
            delay(200)
            state.clearSelection()
        }
    }
    return state
}

/**
 * A row of the history: a file, or files that belong together.
 *
 * @param index which file of the group, or less than 0 for the row of [entry] itself
 * @param fileSizes by the id of the file. See [MediaListItem]
 */
@Composable
internal fun LazyItemScope.HistoryRow(
    entry: HistoryEntry,
    index: Int,
    openGroups: OpenGroups,
    state: HistoryListState,
    fileSizes: Map<Int, Long>,
) {
    if (index >= 0) {
        val file = entry.items[index]
        HistoryFile(
            file = file,
            state = state,
            fileSize = fileSizes[file.id],
            modifier = openGroups.partAnimation(this, entry.key, index, entry.items.size),
            part =
                GroupPart(
                    isLast = index == entry.items.lastIndex,
                    title = if (entry.isSubtitles) entry.names[index] else null,
                    isSameVideo = entry.isSameVideo,
                ),
        )
        return
    }
    if (!entry.isGroup) {
        val file = entry.items.single()
        HistoryFile(file, state, fileSizes[file.id], openGroups.rowAnimation(this))
        return
    }
    val view = LocalView.current
    val context = LocalContext.current
    val size = entry.items.sumOf { fileSizes[it.id] ?: 0L }
    FileGroup(
        title = entryTitle(entry),
        note =
            if (entry.isSubtitles || size == 0L) groupNote(entry)
            else groupNote(entry) + " · " + shortSizeText(context, size),
        thumbnailUrl = entry.items.first().thumbnailUrl,
        icon = mediaIcon(entry.items.first().videoPath),
        group = openGroups[entry.key],
        onToggle = {
            view.slightHapticFeedback()
            openGroups.toggle(entry.key)
        },
        modifier = openGroups.rowAnimation(this),
        tagId = entry.group?.kind?.textId,
        selection = if (state.isSelecting) state.stateOf(entry.items) else null,
        onSelectAll = { state.toggle(entry.items) },
        onLongClick = { state.startSelecting(entry.items) },
    )
}

/**
 * A downloaded file. A tap opens it, and a long press starts choosing several.
 *
 * @param part when it is shown inside of a group
 */
@Composable
internal fun HistoryFile(
    file: DownloadedVideoInfo,
    state: HistoryListState,
    fileSize: Long?,
    modifier: Modifier = Modifier,
    part: GroupPart? = null,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val onClick = {
        FileUtil.openFile(path = file.videoPath) { context.explainUnopened(it) }
        Unit
    }
    val onSelect = { state.toggle(listOf(file)) }
    val onLongClick = { state.startSelecting(listOf(file)) }
    val actions =
        @Composable {
            IconButton(
                onClick = {
                    view.slightHapticFeedback()
                    state.shownFile = file
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = stringResource(R.string.show_more_actions),
                    modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    if (part != null) {
        FileGroupItem(
            title = part.title ?: file.videoTitle,
            path = file.videoPath,
            fileSize = fileSize,
            isLast = part.isLast,
            onClick = onClick,
            modifier = modifier,
            thumbnailUrl = file.thumbnailUrl.takeUnless { part.isSameVideo },
            isSelectEnabled = state.isSelecting,
            isSelected = state.isSelected(file),
            onSelect = onSelect,
            onLongClick = onLongClick,
            actions = actions,
        )
    } else {
        MediaListItem(
            title = file.videoTitle,
            author = file.videoAuthor,
            thumbnailUrl = file.thumbnailUrl,
            videoPath = file.videoPath,
            videoFileSize = fileSize,
            onClick = onClick,
            modifier = modifier,
            isSelectEnabled = state.isSelecting,
            isSelected = state.isSelected(file),
            onSelect = onSelect,
            onLongClick = onLongClick,
            actions = actions,
        )
    }
}

/** At the bottom of the page while the user chooses some of [files]. */
@Composable
internal fun HistorySelectionBar(
    state: HistoryListState,
    files: List<DownloadedVideoInfo>,
    fileSizes: Map<Int, Long>,
) {
    AnimatedVisibility(
        visible = state.isSelecting,
        enter = expandVertically(expandFrom = Alignment.Top),
        exit = shrinkVertically(shrinkTowards = Alignment.Top),
    ) {
        val view = LocalView.current
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val selected by remember(state, files) { derivedStateOf { state.selectedOf(files) } }
        SelectionBarContent(
            count = selected.size,
            fileSize = selected.sumOf { fileSizes[it.id] ?: 0L },
            checkBoxState = state.stateOf(files),
            onToggleAll = {
                view.slightHapticFeedback()
                state.toggle(files)
            },
            onShare = {
                view.slightHapticFeedback()
                val paths = selected.map { it.videoPath }
                scope.launch { context.shareFiles(paths) }
            },
            onDelete = {
                view.slightHapticFeedback()
                state.filesToRemove = selected
            },
        )
    }
}

/**
 * The details of a file, and the question before files are removed.
 *
 * @param onRemove gets true when the files have to be deleted too
 */
@Composable
internal fun HistoryDialogs(
    state: HistoryListState,
    fileSizes: Map<Int, Long>,
    onRemove: (files: List<DownloadedVideoInfo>, deleteFile: Boolean) -> Unit,
    onHide: (DownloadedVideoInfo) -> Unit,
) {
    state.shownFile?.let { file ->
        VideoDetailDrawer(
            info = file,
            isFileAvailable = fileSizes[file.id] != 0L,
            onDismissRequest = { state.shownFile = null },
            onHide = { onHide(file) },
            onDelete = { state.filesToRemove = listOf(file) },
        )
    }
    val files = state.filesToRemove
    if (files.isNotEmpty()) {
        RemoveItemDialog(
            items = files,
            fileSize = files.sumOf { fileSizes[it.id] ?: 0L },
            onRemoveConfirm = { deleteFile ->
                onRemove(files, deleteFile)
                state.isSelecting = false
            },
            onDismissRequest = { state.filesToRemove = emptyList() },
        )
    }
}

/** How much is chosen, and what can be done with it. */
@Composable
private fun SelectionBarContent(
    count: Int,
    fileSize: Long,
    checkBoxState: ToggleableState,
    onToggleAll: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val selectAllText = stringResource(R.string.select_all)
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier =
                Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    .pageWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TriStateCheckbox(
                state = checkBoxState,
                onClick = onToggleAll,
                modifier = Modifier.semantics { contentDescription = selectAllText },
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(
                    text = stringResource(R.string.selected_item_count).format(count),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                )
                if (fileSize > 0) {
                    Text(
                        text = shortSizeText(context, fileSize),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            IconButton(onClick = onShare, enabled = count > 0) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = stringResource(R.string.share),
                    modifier = Modifier.size(22.dp),
                )
            }
            IconButton(
                onClick = onDelete,
                enabled = count > 0,
                colors =
                    IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.remove),
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/** Offers all files at [paths] to another app at once. Those that are gone are left out. */
private suspend fun Context.shareFiles(paths: List<String>) {
    val files =
        withContext(Dispatchers.IO) { paths.mapNotNull(FileUtil::createIntentForSharingFile) }
    val uris = files.mapNotNull { it.data }
    if (uris.isEmpty()) {
        makeToast(R.string.file_unavailable)
        return
    }
    val intent =
        files.singleOrNull()
            ?: Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                val mimeType = commonMimeType(files.mapNotNull { it.type })
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                // The other app may only read what is listed here.
                clipData =
                    ClipData(null, arrayOf(mimeType), ClipData.Item(uris.first())).apply {
                        uris.drop(1).forEach { addItem(ClipData.Item(it)) }
                    }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
    runCatching { startActivity(Intent.createChooser(intent, getString(R.string.share))) }
}

/** "video/mp4" when all [types] are that, "video" with any ending for several kinds of video. */
private fun commonMimeType(types: List<String>): String =
    types.distinct().singleOrNull()
        ?: types.map { it.substringBefore('/') }.distinct().singleOrNull()?.let { "$it/*" }
        ?: "*/*"
