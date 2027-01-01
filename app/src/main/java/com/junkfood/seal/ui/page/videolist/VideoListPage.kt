package com.junkfood.seal.ui.page.videolist

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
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
import com.junkfood.seal.ui.component.MessageBarHost
import com.junkfood.seal.ui.component.MoreMenu
import com.junkfood.seal.ui.component.PageBar
import com.junkfood.seal.ui.component.PageInsets
import com.junkfood.seal.ui.component.SealMenuItem
import com.junkfood.seal.ui.component.SealSearchBar
import com.junkfood.seal.ui.component.SealTopBar
import com.junkfood.seal.ui.component.VideoFilterChip
import com.junkfood.seal.ui.component.rememberOpenGroups
import com.junkfood.seal.ui.component.toRows
import com.junkfood.seal.ui.page.security.LockScreen
import com.junkfood.seal.util.AuthenticationManager
import com.junkfood.seal.util.FileKind
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.toHistoryEntries
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel

/** The kinds of files that Downloads can show alone. */
enum class TypeFilter(val textId: Int, val matches: (path: String) -> Boolean) {
    Audio(R.string.audio, { FileKind.of(it) == FileKind.Audio }),
    Video(R.string.video, { FileKind.of(it) == FileKind.Video }),
    Files(R.string.files, { FileKind.of(it).isPlainFile }),
}

fun DownloadedVideoInfo.filterSort(
    viewState: VideoListViewModel.VideoListViewState,
    filterSet: Set<String>,
): Boolean {
    return viewState.typeFilter?.matches(videoPath) != false &&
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

    val historyState = rememberHistoryListState()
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
    LaunchedEffect(viewState) { historyState.clearSelection() }
    LaunchedEffect(visibleList) { historyState.keepOnly(visibleList) }

    // The best match is at the top, also when the list was scrolled down before.
    LaunchedEffect(viewState.searchText) {
        if (viewState.searchText.isNotEmpty()) lazyListState.scrollToItem(0)
    }

    BackHandler(historyState.isSelecting || viewState.isSearching) {
        if (historyState.isSelecting) historyState.isSelecting = false
        else viewModel.toggleSearch(false)
    }

    LaunchedEffect(historyState.shownFile, historyState.isSelecting) {
        if (historyState.shownFile != null || historyState.isSelecting) softKeyboardController?.hide()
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
                                historyState.isSelecting = !historyState.isSelecting
                            }
                        ) {
                            if (historyState.isSelecting)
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
        bottomBar = { HistorySelectionBar(historyState, visibleList, fileSizeMap) },
        snackbarHost = { MessageBarHost(hostState = hostState) },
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
                    // Most people only download videos and music.
                    types =
                        if (fullVideoList.any { TypeFilter.Files.matches(it.videoPath) }) TypeFilter.entries
                        else TypeFilter.entries - TypeFilter.Files,
                    sites = filterSet,
                    onTypeClick = viewModel::clickTypeFilter,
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
                HistoryRow(entry, index, openGroups, historyState, fileSizeMap)
            }
        }
    }

    HistoryDialogs(
        state = historyState,
        fileSizes = fileSizeMap,
        onRemove = viewModel::deleteDownloadHistory,
        onHide = viewModel::hideItem,
    )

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
        val list = historyState.selectedOf(visibleList).ifEmpty { visibleList }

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
    types: List<TypeFilter>,
    sites: Set<String>,
    onTypeClick: (TypeFilter) -> Unit,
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
        types.forEach { type ->
            VideoFilterChip(
                selected = viewState.typeFilter == type,
                onClick = { onTypeClick(type) },
                label = stringResource(type.textId),
            )
        }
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

internal fun List<DownloadedVideoInfo>.backupToString(type: BackupUtil.BackupType): String {
    return when (type) {
        BackupUtil.BackupType.DownloadHistory -> reversed().toJsonString()
        BackupUtil.BackupType.URLList -> toURLListString()
        else -> throw IllegalArgumentException()
    }
}
