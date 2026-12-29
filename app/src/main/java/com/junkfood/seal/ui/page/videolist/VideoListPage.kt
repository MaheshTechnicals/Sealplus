package com.junkfood.seal.ui.page.videolist

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.database.backup.BackupUtil
import com.junkfood.seal.database.backup.BackupUtil.BackupDestination.Clipboard
import com.junkfood.seal.database.backup.BackupUtil.BackupDestination.File
import com.junkfood.seal.database.backup.BackupUtil.toJsonString
import com.junkfood.seal.database.backup.BackupUtil.toURLListString
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.component.BackButton
import com.junkfood.seal.ui.component.CenteredList
import com.junkfood.seal.ui.component.EmptyState
import com.junkfood.seal.ui.component.FileGroup
import com.junkfood.seal.ui.component.FileGroupItem
import com.junkfood.seal.ui.component.MediaListItem
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.PageBar
import com.junkfood.seal.ui.component.PageInsets
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SealSearchBar
import com.junkfood.seal.ui.component.SealTopBar
import com.junkfood.seal.ui.component.VideoFilterChip
import com.junkfood.seal.ui.component.mediaIcon
import com.junkfood.seal.ui.component.pageWidth
import com.junkfood.seal.ui.component.rememberOpenGroups
import com.junkfood.seal.ui.component.toRows
import com.junkfood.seal.ui.page.home.entryTitle
import com.junkfood.seal.ui.page.home.groupNote
import com.junkfood.seal.ui.page.security.LockScreen
import com.junkfood.seal.util.AUDIO_REGEX
import com.junkfood.seal.util.AuthenticationManager
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.SUBTITLE_REGEX
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.shortSizeText
import com.junkfood.seal.util.toHistoryEntries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel

fun DownloadedVideoInfo.filterByType(
    videoFilter: Boolean = false,
    audioFilter: Boolean = true,
): Boolean {
    return if (!(videoFilter || audioFilter)) true
    else if (audioFilter) this.videoPath.contains(Regex(AUDIO_REGEX))
    else !this.videoPath.contains(Regex(AUDIO_REGEX)) && !this.videoPath.contains(Regex(SUBTITLE_REGEX))
}

fun DownloadedVideoInfo.filterSort(
    viewState: VideoListViewModel.VideoListViewState,
    filterSet: Set<String>,
): Boolean {
    return filterByType(videoFilter = viewState.videoFilter, audioFilter = viewState.audioFilter) &&
        // A site whose last item was removed has no chip any more, so it must not filter.
        filterByExtractor(viewState.activeExtractor?.takeIf { it in filterSet })
}

fun DownloadedVideoInfo.filterByExtractor(extractor: String?): Boolean {
    return extractor.isNullOrEmpty() || (this.extractor == extractor)
}

/** Every file that was downloaded, except for the hidden ones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoListPage(
    viewModel: VideoListViewModel = koinViewModel(),
    onNavigateToHiddenContent: () -> Unit,
) {
    val viewState by viewModel.stateFlow.collectAsStateWithLifecycle()
    // Null until it is read, so that a full list does not start as "nothing here".
    val loadedList by viewModel.videoListFlow.collectAsStateWithLifecycle(initialValue = null)
    val fullVideoList = loadedList.orEmpty()
    val searchedVideoList by
        viewModel.searchedVideoListFlow.collectAsStateWithLifecycle(emptyList())
    val videoList = if (viewState.isSearching) searchedVideoList else fullVideoList
    DisposableEffect(viewModel) { onDispose { viewModel.clearFilters() } }
    val filterSet by viewModel.filterSetFlow.collectAsStateWithLifecycle(emptySet<String>())
    val fileSizeMap by
        viewModel.fileSizeMapFlow.collectAsStateWithLifecycle(initialValue = emptyMap())

    val scope = rememberCoroutineScope()
    val softKeyboardController = LocalSoftwareKeyboardController.current
    val view = LocalView.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val hostState = remember { SnackbarHostState() }
    val lazyListState = rememberLazyListState()

    var shownInfo by remember { mutableStateOf<DownloadedVideoInfo?>(null) }
    var itemsToRemove by remember { mutableStateOf(emptyList<DownloadedVideoInfo>()) }
    var isSelectEnabled by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var isUnlocking by remember { mutableStateOf(false) }

    val visibleList =
        remember(videoList, viewState, filterSet) {
            videoList.filter { it.filterSort(viewState, filterSet) }
        }

    val entries = remember(visibleList) { visibleList.toHistoryEntries() }
    val openGroups = rememberOpenGroups()
    val rows by
        remember(entries) {
            derivedStateOf {
                entries.toRows(openGroups, { it.key.takeIf { _ -> it.isGroup } }, { it.items.size })
            }
        }

    // A finished download changes the list but must not clear the selection.
    val selectedItemIds = remember(viewState) { mutableStateListOf<Int>() }

    LaunchedEffect(videoList) { selectedItemIds.retainAll(videoList.map { it.id }.toSet()) }

    LaunchedEffect(isSelectEnabled) {
        if (!isSelectEnabled) {
            delay(200)
            selectedItemIds.clear()
        }
    }

    // The best match is at the top, also when the list was scrolled down before.
    LaunchedEffect(viewState.searchText) {
        if (viewState.searchText.isNotEmpty()) lazyListState.scrollToItem(0)
    }

    BackHandler(isSelectEnabled || viewState.isSearching) {
        if (isSelectEnabled) isSelectEnabled = false else viewModel.toggleSearch(false)
    }

    LaunchedEffect(shownInfo, isSelectEnabled) {
        if (shownInfo != null || isSelectEnabled) softKeyboardController?.hide()
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = PageInsets,
        topBar = {
            DownloadsTopBar(
                isSearching = viewState.isSearching,
                searchText = viewState.searchText,
                onSearchTextChange = viewModel::updateSearchText,
                onStopSearching = { viewModel.toggleSearch(false) },
                scrollBehavior = scrollBehavior,
                actions = {
                    if (fullVideoList.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                view.slightHapticFeedback()
                                viewModel.toggleSearch(true)
                            }
                        ) {
                            Icon(Icons.Outlined.Search, stringResource(R.string.search))
                        }
                        IconButton(
                            onClick = {
                                view.slightHapticFeedback()
                                isSelectEnabled = !isSelectEnabled
                            }
                        ) {
                            if (isSelectEnabled)
                                Icon(Icons.Outlined.Close, stringResource(R.string.cancel))
                            else
                                Icon(
                                    Icons.Outlined.Checklist,
                                    stringResource(R.string.multiselect_mode),
                                )
                        }
                    }
                },
                menu = {
                    MoreMenu { close ->
                        if (visibleList.isNotEmpty()) {
                            SealMenuItem(
                                stringResource(R.string.export_backup),
                                Icons.AutoMirrored.Outlined.DriveFileMove,
                            ) {
                                close()
                                showExportDialog = true
                            }
                        }
                        SealMenuItem(
                            stringResource(R.string.import_backup),
                            Icons.Outlined.Restore,
                        ) {
                            close()
                            showImportDialog = true
                        }
                        SealMenuItem(
                            stringResource(R.string.hidden_content),
                            Icons.Outlined.VisibilityOff,
                        ) {
                            close()
                            if (
                                AuthenticationManager.isSecurityEnabled() &&
                                    AuthenticationManager.isPinSet()
                            )
                                isUnlocking = true
                            else context.makeToast(R.string.hidden_content_requires_app_lock)
                        }
                    }
                },
            )
        },
        bottomBar = {
            AnimatedVisibility(
                visible = isSelectEnabled,
                enter = expandVertically(expandFrom = Alignment.Top),
                exit = shrinkVertically(shrinkTowards = Alignment.Top),
            ) {
                val checkBoxState by
                    remember(selectedItemIds, visibleList) {
                        derivedStateOf {
                            when (selectedItemIds.size) {
                                0 -> ToggleableState.Off
                                visibleList.size -> ToggleableState.On
                                else -> ToggleableState.Indeterminate
                            }
                        }
                    }
                SelectionBar(
                    count = selectedItemIds.size,
                    fileSize = selectedItemIds.sumOf { fileSizeMap[it] ?: 0L },
                    checkBoxState = checkBoxState,
                    onToggleAll = {
                        view.slightHapticFeedback()
                        if (checkBoxState == ToggleableState.On) selectedItemIds.clear()
                        else
                            visibleList.forEach {
                                if (it.id !in selectedItemIds) selectedItemIds.add(it.id)
                            }
                    },
                    onShare = {
                        view.slightHapticFeedback()
                        val paths =
                            visibleList.filter { it.id in selectedItemIds }.map { it.videoPath }
                        scope.launch { context.shareFiles(paths) }
                    },
                    onDelete = {
                        view.slightHapticFeedback()
                        itemsToRemove = videoList.filter { it.id in selectedItemIds }
                    },
                )
            }
        },
        snackbarHost = { SnackbarHost(hostState = hostState) },
    ) { innerPadding ->
        // An empty list would forget how far it was scrolled when the user was here before.
        if (loadedList == null) return@Scaffold
        CenteredList(padding = innerPadding, state = lazyListState) {
            if (fullVideoList.isEmpty()) {
                item(key = "empty") {
                    Box(
                        modifier = Modifier.fillParentMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(text = stringResource(R.string.no_downloaded_media))
                    }
                }
                return@CenteredList
            }
            item(key = "filters") {
                FilterChips(
                    viewState = viewState,
                    sites = filterSet,
                    onAudioClick = viewModel::clickAudioFilter,
                    onVideoClick = viewModel::clickVideoFilter,
                    onSiteClick = viewModel::clickExtractorFilter,
                )
            }
            if (visibleList.isEmpty()) {
                item(key = "no results") {
                    EmptyState(
                        text = stringResource(R.string.no_results_found),
                        modifier = Modifier.padding(top = 24.dp),
                    )
                }
            }
            items(
                items = rows,
                key = { (entry, index) -> if (index < 0) entry.key else entry.key + entry.items[index].id },
                contentType = { (entry, index) -> entry.isGroup to (index >= 0) },
            ) { (entry, index) ->
                val open = { info: DownloadedVideoInfo ->
                    FileUtil.openFile(path = info.videoPath) {
                        context.makeToast(R.string.file_unavailable)
                    }
                    Unit
                }
                val select = { info: DownloadedVideoInfo ->
                    if (!selectedItemIds.remove(info.id)) selectedItemIds.add(info.id)
                    Unit
                }
                val startSelection = { infos: List<DownloadedVideoInfo> ->
                    isSelectEnabled = true
                    selectedItemIds.addAll(infos.map { it.id } - selectedItemIds.toSet())
                    Unit
                }
                val actions = @Composable { info: DownloadedVideoInfo ->
                    IconButton(
                        onClick = {
                            view.slightHapticFeedback()
                            shownInfo = info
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
                if (index >= 0) {
                    val info = entry.items[index]
                    FileGroupItem(
                        title = if (entry.isSubtitles) entry.names[index] else info.videoTitle,
                        path = info.videoPath,
                        fileSize = fileSizeMap[info.id],
                        isLast = index == entry.items.lastIndex,
                        onClick = { open(info) },
                        modifier = openGroups.partAnimation(this, entry.key, index, entry.items.size),
                        thumbnailUrl = info.thumbnailUrl.takeUnless { entry.isSameVideo },
                        isSelectEnabled = isSelectEnabled,
                        isSelected = info.id in selectedItemIds,
                        onSelect = { select(info) },
                        onLongClick = { startSelection(listOf(info)) },
                        actions = { actions(info) },
                    )
                    return@items
                }
                if (!entry.isGroup) {
                    val info = entry.items.single()
                    MediaListItem(
                        title = info.videoTitle,
                        author = info.videoAuthor,
                        thumbnailUrl = info.thumbnailUrl,
                        videoPath = info.videoPath,
                        videoFileSize = fileSizeMap[info.id],
                        modifier = openGroups.rowAnimation(this),
                        isSelectEnabled = isSelectEnabled,
                        isSelected = info.id in selectedItemIds,
                        onSelect = { select(info) },
                        onClick = { open(info) },
                        onLongClick = { startSelection(listOf(info)) },
                        actions = { actions(info) },
                    )
                    return@items
                }
                val selectedCount = entry.items.count { it.id in selectedItemIds }
                val size = entry.items.sumOf { fileSizeMap[it.id] ?: 0L }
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
                    selection =
                        when {
                            !isSelectEnabled -> null
                            selectedCount == 0 -> ToggleableState.Off
                            selectedCount == entry.items.size -> ToggleableState.On
                            else -> ToggleableState.Indeterminate
                        },
                    onSelectAll = {
                        val ids = entry.items.map { it.id }
                        if (selectedCount == ids.size) selectedItemIds.removeAll(ids)
                        else selectedItemIds.addAll(ids - selectedItemIds.toSet())
                    },
                    onLongClick = { startSelection(entry.items) },
                )
            }
        }
    }

    shownInfo?.let { info ->
        VideoDetailDrawer(
            info = info,
            isFileAvailable = fileSizeMap[info.id] != 0L,
            onDismissRequest = { shownInfo = null },
            onDelete = { itemsToRemove = listOf(info) },
        )
    }

    if (itemsToRemove.isNotEmpty()) {
        RemoveItemDialog(
            items = itemsToRemove,
            fileSize = itemsToRemove.sumOf { fileSizeMap[it.id] ?: 0L },
            onRemoveConfirm = { deleteFile ->
                viewModel.deleteDownloadHistory(itemsToRemove, deleteFile = deleteFile)
                isSelectEnabled = false
            },
            onDismissRequest = { itemsToRemove = emptyList() },
        )
    }

    if (isUnlocking) {
        HiddenContentLock(
            onUnlocked = {
                isUnlocking = false
                onNavigateToHiddenContent()
            },
            onDismissRequest = { isUnlocking = false },
        )
    }

    // Saved, because the activity can be recreated while the file picker is open. The text itself
    // can be too large to save, so it is built when the file is chosen.
    var exportType by rememberSaveable { mutableStateOf(BackupUtil.BackupType.DownloadHistory) }
    var exportIds by rememberSaveable { mutableStateOf(intArrayOf()) }

    val exportLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/plain")
        ) { uri ->
            uri?.let { viewModel.exportBackupToUri(context, it, exportIds, exportType) }
        }

    if (showExportDialog) {
        val list =
            if (selectedItemIds.isNotEmpty()) {
                videoList.filter { selectedItemIds.contains(it.id) }
            } else {
                visibleList
            }

        ExportDialog(onDismissRequest = { showExportDialog = false }, itemCount = list.size) {
            type,
            destination ->
            when (destination) {
                // Android refuses clipboard texts of about 1 MB and more.
                Clipboard ->
                    runCatching {
                            clipboardManager.setText(AnnotatedString(list.backupToString(type)))
                        }
                        .onFailure { context.makeToast(R.string.export_failed) }
                File -> {
                    exportType = type
                    exportIds = list.map { it.id }.toIntArray()
                    exportLauncher.launch(
                        BackupUtil.getDownloadHistoryExportFilename(context = context)
                    )
                }
            }
            view.slightHapticFeedback()
            showExportDialog = false
        }
    }

    val importLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.GetContent()) { uri ->
            uri?.let {
                viewModel.importBackupFromUri(context, uri) {
                    viewModel.showImportedSnackbar(hostState, context, it)
                }
            }
        }

    if (showImportDialog) {
        ImportDialog(onDismissRequest = { showImportDialog = false }) { destination ->
            scope.launch {
                when (destination) {
                    Clipboard -> {
                        clipboardManager.getText()?.text?.let { str ->
                            viewModel.importBackupFromText(str) {
                                viewModel.showImportedSnackbar(hostState, context, it)
                            }
                        }
                    }

                    File -> {
                        importLauncher.launch("text/plain")
                    }
                }
            }
            view.slightHapticFeedback()
            showImportDialog = false
        }
    }
}

/**
 * The bar of the page. The field for a search takes the place of the title, so the list below stays
 * where it is.
 *
 * @param actions only shown next to the title
 * @param menu always shown
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadsTopBar(
    isSearching: Boolean,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    onStopSearching: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior,
    actions: @Composable RowScope.() -> Unit,
    menu: @Composable () -> Unit,
) {
    AnimatedContent(
        targetState = isSearching,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
        label = "bar",
    ) { isSearchShown ->
        if (isSearchShown) {
            PageBar(
                title = {
                    SealSearchBar(
                        text = searchText,
                        placeholderText = stringResource(R.string.search_in_downloads),
                        onValueChange = onSearchTextChange,
                    )
                },
                navigationIcon = { BackButton(onStopSearching) },
                actions = { menu() },
                scrollBehavior = scrollBehavior,
            )
        } else {
            SealTopBar(
                title = stringResource(R.string.downloads_history),
                scrollBehavior = scrollBehavior,
            ) {
                actions()
                menu()
            }
        }
    }
}

/** Only songs, only videos, or only what is from one site. */
@Composable
private fun FilterChips(
    viewState: VideoListViewModel.VideoListViewState,
    sites: Set<String>,
    onAudioClick: () -> Unit,
    onVideoClick: () -> Unit,
    onSiteClick: (String) -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup()
                .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VideoFilterChip(
            selected = viewState.audioFilter,
            onClick = onAudioClick,
            label = stringResource(R.string.audio),
        )
        VideoFilterChip(
            selected = viewState.videoFilter,
            onClick = onVideoClick,
            label = stringResource(R.string.video),
        )
        if (sites.size > 1) {
            VerticalDivider(
                modifier = Modifier.height(20.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
            sites.forEach { site ->
                VideoFilterChip(
                    selected = viewState.activeExtractor == site,
                    onClick = { onSiteClick(site) },
                    label = site,
                )
            }
        }
    }
}

/** How much is chosen, and what can be done with it. */
@Composable
private fun SelectionBar(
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

/** Asks for the PIN before the hidden files. It has its own window, to cover the navigation too. */
@Composable
private fun HiddenContentLock(onUnlocked: () -> Unit, onDismissRequest: () -> Unit) {
    // The context of a dialog is not the activity, and only an activity can ask for a fingerprint.
    val activityContext = LocalContext.current
    Dialog(
        // Also called by "Back".
        onDismissRequest = onDismissRequest,
        properties =
            DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // The bars of the system are above this window. It does not know the theme of the app.
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        val isLight = MaterialTheme.colorScheme.background.luminance() > 0.5f
        SideEffect {
            if (window != null) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = isLight
                    isAppearanceLightNavigationBars = isLight
                }
            }
        }
        CompositionLocalProvider(LocalContext provides activityContext) {
            LockScreen(
                onUnlocked = onUnlocked,
                useBiometric = AuthenticationManager.useBiometric(),
            )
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

internal fun List<DownloadedVideoInfo>.backupToString(type: BackupUtil.BackupType): String {
    return when (type) {
        BackupUtil.BackupType.DownloadHistory -> reversed().toJsonString()
        BackupUtil.BackupType.URLList -> toURLListString()
        else -> throw IllegalArgumentException()
    }
}
