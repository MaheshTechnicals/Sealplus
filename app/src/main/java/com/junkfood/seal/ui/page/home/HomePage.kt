package com.junkfood.seal.ui.page.home

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.group
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.component.CenteredList
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DestructiveButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.EmptyState
import com.junkfood.seal.ui.component.FileGroup
import com.junkfood.seal.ui.component.OpenGroups
import com.junkfood.seal.ui.component.PageBar
import com.junkfood.seal.ui.component.PageInsets
import com.junkfood.seal.ui.component.PageMargin
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealDrawing
import com.junkfood.seal.ui.component.SectionHeader
import com.junkfood.seal.ui.component.mediaIcon
import com.junkfood.seal.ui.component.rememberOpenGroups
import com.junkfood.seal.ui.component.slideAway
import com.junkfood.seal.ui.component.toRows
import com.junkfood.seal.ui.page.downloadv2.UiAction
import com.junkfood.seal.ui.page.downloadv2.configure.Config
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialog
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.FormatPage
import com.junkfood.seal.ui.page.downloadv2.configure.PlaylistSelectionPage
import com.junkfood.seal.ui.page.downloadv2.configure.SubtitlePage
import com.junkfood.seal.ui.page.settings.network.ProxyPickerDialog
import com.junkfood.seal.ui.theme.sealColors
import com.junkfood.seal.util.BATTERY_POPUP_HIDDEN
import com.junkfood.seal.util.BatteryUtil
import com.junkfood.seal.util.CountryAccess
import com.junkfood.seal.util.DISABLE_PREVIEW
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getLong
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.PreferenceUtil.updateLong
import com.junkfood.seal.util.RECENT_CLEARED_ID
import com.junkfood.seal.util.SPONSOR_DIALOG_FREQUENCY
import com.junkfood.seal.util.SPONSOR_DIALOG_LAST_SHOWN
import com.junkfood.seal.util.SPONSOR_FREQ_OFF
import com.junkfood.seal.util.SPONSOR_FREQ_WEEKLY
import com.junkfood.seal.util.SiteAccess
import com.junkfood.seal.util.getErrorReport
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.matchUrlFromClipboard
import com.junkfood.seal.util.toHistoryEntries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

/** Where a link becomes a download, and what became of the last ones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomePage(
    onNavigateToDownloads: () -> Unit,
    onNavigateToSupport: () -> Unit,
    onNavigateToBrowser: () -> Unit,
    onNavigateToBatchUrlImport: () -> Unit,
    onNavigateToVideoInfoDownload: () -> Unit,
    onNavigateToThumbnailDownload: () -> Unit,
    onNavigateToCommentDownload: () -> Unit,
    onDownloadSubtitles: () -> Unit,
    onNavigateToCookieGeneratorPage: (String) -> Unit,
    dialogViewModel: DownloadDialogViewModel,
    downloader: DownloaderV2 = koinInject(),
) {
    val view = LocalView.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()

    var showExitDialog by remember { mutableStateOf(false) }
    var urlText by rememberSaveable { mutableStateOf("") }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Pre-fill URL from share intent and auto-open the download dialog.
    // The original code only filled the text field without opening the dialog, causing the
    // "nothing appears" bug when a URL was shared to the app — the URL silently appeared in
    // the input box with no feedback and no dialog. Match the behavior of DownloadPageV2
    // which calls postAction(Action.ShowSheet(...)) on share.
    val sharedUrl by dialogViewModel.sharedUrlFlow.collectAsState()
    LaunchedEffect(sharedUrl) {
        if (sharedUrl.isNotBlank()) {
            urlText = sharedUrl
            dialogViewModel.consumeSharedUrl()
            // Auto-open the dialog with the shared URL so the user immediately sees it,
            // rather than having to find and tap the text field.
            dialogViewModel.postAction(Action.ShowSheet(listOf(sharedUrl)))
        }
    }
    
    // The activity, not the navigation entry: the entry also resumes on every return to Home.
    val lifecycleOwner =
        activity as? LifecycleOwner ?: androidx.lifecycle.compose.LocalLifecycleOwner.current
    
    // State to track lifecycle and force refresh
    var lifecycleRefreshTrigger by remember { mutableStateOf(0) }
    
    // Monitor lifecycle events to trigger refresh when screen resumes
    DisposableEffect(lifecycleOwner) {
        // addObserver() repeats the events up to the current state. Those are not a real resume.
        var isReplay = true
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && !isReplay) {
                lifecycleRefreshTrigger++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        isReplay = false
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    
    // Permission states
    var showNotificationPermissionDialog by remember { mutableStateOf(false) }
    var showBatteryOptimizationDialog by remember { mutableStateOf(false) }
    // Saved, so the dialogs do not come back each time the user returns to Home.
    var permissionsChecked by rememberSaveable { mutableStateOf(false) }
    var showSponsorDialog by remember { mutableStateOf(false) }
    
    // Check notification permission
    val hasNotificationPermission = remember(lifecycleRefreshTrigger) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true // Not needed below Android 13
        }
    }
    
    // Check battery optimization
    // The dialog is shown once. The foreground service keeps downloads running on most phones, and
    // for those that stop it anyway (Xiaomi, Oppo, Vivo...) Settings always offers the same option.
    //
    // This is a directly settable mutableStateOf (not a remember(key) derived value) because we
    // need to refresh it from TWO independent triggers: (1) lifecycleRefreshTrigger on every
    // ON_RESUME, and (2) the battery settings activity-result callback below. #2 exists because
    // on some OEM ROMs, the OS does not commit/propagate the new battery-optimization
    // whitelist state instantly — there can be a short delay between the user picking "No
    // restrictions" in the settings screen and PowerManager.isIgnoringBatteryOptimizations()
    // actually reflecting it. Reading it at the exact instant ON_RESUME fires (right as the
    // user presses back) can race that propagation and read the stale "still restricted" value,
    // which is exactly why the dialog kept reappearing even after the user had correctly fixed
    // the setting. Re-checking again after a short delay closes that race.
    var isBatteryOptimizationDisabled by remember {
        mutableStateOf(BatteryUtil.isIgnoringBatteryOptimizations(context))
    }
    val shouldPromptBatteryDialog = {
        !isBatteryOptimizationDisabled && !BATTERY_POPUP_HIDDEN.getBoolean()
    }
    val closeBatteryDialog = {
        showBatteryOptimizationDialog = false
        BATTERY_POPUP_HIDDEN.updateBoolean(true)
    }

    LaunchedEffect(lifecycleRefreshTrigger) {
        isBatteryOptimizationDisabled = BatteryUtil.isIgnoringBatteryOptimizations(context)
    }
    
    // Notification permission launcher - tries system permission first
    // Notification settings launcher - opens app notification settings
    val notificationSettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { /* Permission state will be checked on resume */ }
    
    // Battery optimization launcher. The activity-result callback fires right when the user
    // returns from the OS battery settings screen (whether via back press or completing a
    // system dialog) — we re-check immediately AND again after a short delay (see the NOTE
    // above the isBatteryOptimizationDisabled declaration) to avoid racing a delayed OS-side
    // whitelist update on some OEM ROMs.
    val batteryOptimizationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        isBatteryOptimizationDisabled = BatteryUtil.isIgnoringBatteryOptimizations(context)
        scope.launch {
            delay(500L)
            isBatteryOptimizationDisabled = BatteryUtil.isIgnoringBatteryOptimizations(context)
        }
    }

    
    // Check permissions on first load
    LaunchedEffect(Unit) {
        if (!permissionsChecked) {
            permissionsChecked = true
            if (!hasNotificationPermission) {
                showNotificationPermissionDialog = true
            } else if (shouldPromptBatteryDialog()) {
                showBatteryOptimizationDialog = true
            }
        }
        // Sponsor support dialog — delay slightly so permissions dialogs get priority
        delay(600L)
        val frequency = SPONSOR_DIALOG_FREQUENCY.getInt()
        if (frequency != SPONSOR_FREQ_OFF) {
            val lastShown = SPONSOR_DIALOG_LAST_SHOWN.getLong()
            val intervalMs = if (frequency == SPONSOR_FREQ_WEEKLY)
                7L * 24 * 60 * 60 * 1000
            else
                30L * 24 * 60 * 60 * 1000
            val now = System.currentTimeMillis()
            if (lastShown == 0L || now - lastShown >= intervalMs) {
                showSponsorDialog = true
            }
        }
    }
    
    // Shows the battery dialog after the user grants the notification permission in the system
    // settings. The counter is 0 until the first real resume, so returning to Home from another
    // page does not count.
    LaunchedEffect(lifecycleRefreshTrigger) {
        if (lifecycleRefreshTrigger > 0 &&
            permissionsChecked &&
            !showNotificationPermissionDialog &&
            hasNotificationPermission &&
            shouldPromptBatteryDialog()
        ) {
            showBatteryOptimizationDialog = true
        }
    }
    
    // LaunchedEffect follows the composition, not the Android lifecycle, so changes made while the
    // app is in the background are not missed. On other pages Home is not composed; it reads the
    // list again when it comes back.
    var recentDownloads by remember { mutableStateOf(emptyList<DownloadedVideoInfo>()) }
    // Before that, "nothing here yet" would flash up each time.
    var isHistoryLoaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        DatabaseUtil.getVisibleDownloadHistoryFlow().collect { list ->
            recentDownloads = list
            isHistoryLoaded = true
        }
    }

    // Tracks IDs that have been hidden this session for instant optimistic UI removal
    var localHiddenIds by remember { mutableStateOf(setOf<Int>()) }

    // Purge stale IDs from localHiddenIds once the DB confirms their removal,
    // so a later re-insertion doesn't get incorrectly suppressed.
    LaunchedEffect(recentDownloads) {
        val currentIds = recentDownloads.map { it.id }.toSet()
        localHiddenIds = localHiddenIds.intersect(currentIds)
    }
    
    // Get active downloads with proper state observation for real-time updates.
    // SnapshotStateMap is a stable reference; derivedStateOf tracks snapshot reads internally.
    val taskStateMap = downloader.getTaskStateMap()

    // Build the set of URLs that are being downloaded right now so we can suppress those entries
    // from the "completed" database section and avoid dual-listing. A canceled, failed or paused
    // task does not hide an earlier finished download of the same link.
    val activeTaskUrls by remember {
        derivedStateOf {
            taskStateMap
                .filter { (_, state) ->
                    when (state.downloadState) {
                        is Task.DownloadState.Running,
                        is Task.DownloadState.FetchingInfo,
                        Task.DownloadState.ReadyWithInfo,
                        Task.DownloadState.Idle -> true
                        else -> false
                    }
                }
                .keys
                .map { it.url }
                .toSet()
        }
    }

    // A finished download is in the queue until its file is in the history.
    val savedPaths = remember(recentDownloads) { recentDownloads.mapTo(HashSet()) { it.videoPath } }
    val filesOfGroups =
        remember(recentDownloads, localHiddenIds) {
            recentDownloads.filter { it.group != null && it.id !in localHiddenIds }.groupBy { it.groupId }
        }

    // Filter active downloads:
    //   • Always show non-completed tasks (running, queued, paused, canceled, error)
    //   • Show completed tasks only if they haven't yet appeared in the recent-downloads DB section
    // Sort order (strict, stable):
    //   1. Running / FetchingInfo   — actively working right now
    //   2. ReadyWithInfo            — info fetched, waiting for a download slot (more advanced than Idle)
    //   3. Idle                     — just queued, nothing started yet
    //   4. Paused                   — user paused
    //   5. Canceled / Error         — terminal but user-visible
    //   6. Completed                — transition state before DB write, shown below
    // Within each group: newer tasks (higher timeCreated) appear first.
    // IMPORTANT: savedPaths is a plain Set (not snapshot state), so
    // derivedStateOf cannot track it. We pass it as a key to remember() so the
    // derivedStateOf object is recreated (and re-evaluated) whenever the DB-backed
    // identifiers set changes — e.g. when a completed task is flushed to the DB.
    val activeDownloads by remember(savedPaths) {
        derivedStateOf {
            taskStateMap
                .filter { (task, state) ->
                    val ds = state.downloadState
                    when {
                        ds is Task.DownloadState.Completed -> {
                            // Not by the link: the same video can be downloaded more than once.
                            ds.filePath !in savedPaths
                        }
                        else -> true
                    }
                }
                .toList()
                .sortedWith(
                    compareBy<Pair<Task, Task.State>> { (_, state) ->
                        downloadStateSortPriority(state.downloadState)
                    }.thenBy { (task, state) ->
                        // Waiting tasks in the order they will start, all others newest first.
                        val isWaiting =
                            state.downloadState == Task.DownloadState.Idle ||
                                state.downloadState == Task.DownloadState.ReadyWithInfo
                        if (isWaiting) task.timeCreated else -task.timeCreated
                    }
                )
        }
    }

    // Get recent 5 downloads, files that belong together count as one (remove duplicates by video URL and path to prevent duplicate cards)
    var clearedId by remember { mutableIntStateOf(RECENT_CLEARED_ID.getInt(0)) }
    // A playlist stays in the queue, with what is done of it, until all of it is done.
    val groupsInQueue by
        remember(savedPaths) {
            derivedStateOf { activeDownloads.mapNotNullTo(HashSet()) { (task, _) -> task.group?.id } }
        }
    val recentFiveDownloads = remember(recentDownloads, clearedId, groupsInQueue) {
        recentDownloads
            .filter { it.id > clearedId && it.groupId !in groupsInQueue }
            .distinctBy { it.videoUrl + it.videoPath } // Use both URL and path to ensure uniqueness
            .reversed()
            .toHistoryEntries()
            .take(5)
            .flatMap { it.items }
    }

    // Exclude recent-DB entries whose URL is being downloaded right now so items
    // don't appear in both sections simultaneously during the Running → Completed transition.
    // Also exclude optimistically hidden items so the card vanishes before the DB Flow re-emits.
    val recentFiveDownloadsFiltered = remember(recentFiveDownloads, activeTaskUrls, localHiddenIds) {
        recentFiveDownloads.filter { it.videoUrl !in activeTaskUrls && it.id !in localHiddenIds }
    }
    val recentEntries = remember(recentFiveDownloadsFiltered) { recentFiveDownloadsFiltered.toHistoryEntries() }
    val openGroups = rememberOpenGroups()
    val recentRows by
        remember(recentEntries) {
            derivedStateOf {
                recentEntries.toRows(openGroups, { it.key.takeIf { _ -> it.isGroup } }, { it.items.size })
            }
        }
    val queueEntries by
        remember(savedPaths, filesOfGroups) {
            derivedStateOf { activeDownloads.toQueueEntries(filesOfGroups) }
        }
    // Apart from the entries, because it changes in each frame while a group opens.
    val queueRows by
        remember(savedPaths, filesOfGroups) {
            derivedStateOf {
                queueEntries.toRows(
                    openGroups,
                    { (it as? QueueEntry.Group)?.group?.id },
                    { (it as QueueEntry.Group).partCount },
                )
            }
        }

    // What "Clear" removes from the queue. Everything that can still continue stays.
    val clearableTasks by remember(savedPaths) {
        derivedStateOf {
            activeDownloads
                .filter { (_, state) ->
                    state.downloadState is Task.DownloadState.Canceled ||
                        state.downloadState is Task.DownloadState.Error ||
                        state.downloadState is Task.DownloadState.Completed
                }
                .map { (task, _) -> task }
        }
    }
    var showClearDialog by remember { mutableStateOf(false) }

    // "Disable preview": no thumbnails on the cards of running downloads. Read once per visit.
    val showThumbnails = remember { !DISABLE_PREVIEW.getBoolean() }

    // The one of detailsItems whose details are open. A swipe goes to the next one.
    var detailsIndex by remember { mutableStateOf<Int?>(null) }
    var detailsItems by remember { mutableStateOf(emptyList<DownloadedVideoInfo>()) }
    
    BackHandler { showExitDialog = true }

    if (showNotificationPermissionDialog) {
        val close = {
            showNotificationPermissionDialog = false
            if (shouldPromptBatteryDialog()) showBatteryOptimizationDialog = true
        }
        SealDialog(
            onDismissRequest = close,
            title = { Text(stringResource(R.string.notification_permission_required)) },
            text = { Text(stringResource(R.string.notification_permission_desc)) },
            confirmButton = {
                ConfirmButton(text = stringResource(R.string.grant_permission)) {
                    showNotificationPermissionDialog = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationSettingsLauncher.launch(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        )
                    }
                }
            },
            dismissButton = { DismissButton(text = stringResource(R.string.skip), onClick = close) },
        )
    }

    // Closing it in any way means it is not shown again.
    if (showBatteryOptimizationDialog) {
        SealDialog(
            onDismissRequest = { closeBatteryDialog() },
            title = { Text(stringResource(R.string.battery_configuration)) },
            text = {
                val howTo = remember {
                    BatteryUtil.getBatterySettingsDescResId(BatteryUtil.getManufacturer())
                }
                Text(
                    stringResource(R.string.battery_configuration_desc) +
                        "\n\n" +
                        stringResource(howTo)
                )
            },
            confirmButton = {
                ConfirmButton(text = stringResource(R.string.open_settings)) {
                    closeBatteryDialog()
                    // Some phones have such a page, but do not let other apps open it.
                    runCatching {
                            batteryOptimizationLauncher.launch(
                                BatteryUtil.buildBatterySettingsIntent(context)
                            )
                        }
                        .recoverCatching {
                            Log.w(TAG, "The phone's own battery page: ${it.message}")
                            batteryOptimizationLauncher.launch(
                                BatteryUtil.buildStandardBatteryIntent(context)
                            )
                        }
                        .onFailure { Log.e(TAG, "The standard battery page: ${it.message}") }
                }
            },
            dismissButton = {
                DismissButton(text = stringResource(R.string.skip)) { closeBatteryDialog() }
            },
        )
    }

    if (showSponsorDialog) {
        SponsorSupportDialog(
            onDismiss = {
                showSponsorDialog = false
                SPONSOR_DIALOG_LAST_SHOWN.updateLong(System.currentTimeMillis())
            },
            onSupport = {
                showSponsorDialog = false
                SPONSOR_DIALOG_LAST_SHOWN.updateLong(System.currentTimeMillis())
                onNavigateToSupport()
            },
        )
    }

    if (showExitDialog) {
        SealDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(stringResource(R.string.exit_app_title)) },
            text = { Text(stringResource(R.string.exit_app_message)) },
            confirmButton = {
                ConfirmButton(text = stringResource(R.string.exit)) {
                    showExitDialog = false
                    activity?.finish()
                }
            },
            dismissButton = { DismissButton { showExitDialog = false } },
        )
    }

    fun download() {
        if (urlText.isBlank()) {
            context.makeToast(R.string.url_empty)
            return
        }
        view.slightHapticFeedback()
        // Keep the text when the download is refused, for example without a network.
        if (dialogViewModel.startDownload(listOf(urlFromInput(urlText)))) urlText = ""
        keyboardController?.hide()
    }

    val recentRow: @Composable (DownloadedVideoInfo, GroupPart?, Modifier) -> Unit =
        { info, part, modifier ->
            RecentDownload(
                downloadInfo = info,
                part = part,
                onShowDetails = {
                    detailsItems =
                        recentFiveDownloadsFiltered.takeIf { list -> list.any { it.id == info.id } }
                            ?: listOf(info)
                    detailsIndex = detailsItems.indexOfFirst { it.id == info.id }
                },
                onHide = { hidden ->
                    localHiddenIds = localHiddenIds + hidden.id
                    // Must finish after leaving Home: the file is moved first, then
                    // the new path is saved.
                    App.applicationScope.launch(Dispatchers.IO) {
                        // Android can refuse it. Then the row has to come back.
                        if (!DatabaseUtil.hideItem(hidden)) {
                            withContext(Dispatchers.Main) {
                                localHiddenIds = localHiddenIds - hidden.id
                            }
                        }
                    }
                },
                onDelete = { deleted ->
                    localHiddenIds = localHiddenIds + deleted.id
                    scope.launch(Dispatchers.IO) {
                        DatabaseUtil.deleteInfoList(
                            infoList = listOf(deleted),
                            deleteFile = false,
                        )
                    }
                },
                modifier = modifier,
                refreshKey = lifecycleRefreshTrigger,
            )
        }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = PageInsets,
        topBar = {
            PageBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        SealDrawing(size = 30.dp, color = MaterialTheme.sealColors.action)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Seal Plus",
                                modifier = Modifier.alignByBaseline(),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                            )
                            // Without "-debug" and the like.
                            val version = App.packageInfo.versionName?.substringBefore('-')
                            Text(
                                text = "v$version",
                                modifier = Modifier.alignByBaseline(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToBrowser) {
                        Icon(Icons.Outlined.Language, stringResource(R.string.browser_title))
                    }
                    IconButton(onClick = onNavigateToSupport) {
                        Icon(Icons.Outlined.VolunteerActivism, stringResource(R.string.sponsor))
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        CenteredList(padding) {
            item(key = "link") {
                LinkField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    onPaste = {
                        // Shows its own message, also when there is no link.
                        val url =
                            context.matchUrlFromClipboard(clipboardManager.getText()?.text ?: "")
                        if (url.isNotEmpty()) urlText = url
                    },
                    onDownload = ::download,
                    modifier = Modifier.padding(horizontal = PageMargin).padding(top = 8.dp),
                )
            }
            item(key = "tools") {
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = PageMargin, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToolChip(R.string.tool_batch, Icons.Outlined.PlaylistAdd, onNavigateToBatchUrlImport)
                    ToolChip(R.string.subtitle, Icons.Outlined.Subtitles, onDownloadSubtitles)
                    ToolChip(R.string.thumbnail, Icons.Outlined.Image, onNavigateToThumbnailDownload)
                    ToolChip(R.string.tool_video_info, Icons.Outlined.Info, onNavigateToVideoInfoDownload)
                    ToolChip(
                        R.string.tool_comments,
                        Icons.Outlined.ChatBubbleOutline,
                        onNavigateToCommentDownload,
                    )
                }
            }

            if (isHistoryLoaded && activeDownloads.isEmpty() && recentFiveDownloadsFiltered.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        text = stringResource(R.string.home_empty),
                        hint = stringResource(R.string.home_empty_hint),
                        modifier = Modifier.padding(top = 40.dp),
                    )
                }
            }

            if (activeDownloads.isNotEmpty()) {
                item(key = "queue header") {
                    SectionHeader(
                        text = stringResource(R.string.queue_status),
                        count =
                            activeDownloads
                                .count { (_, state) ->
                                    when (state.downloadState) {
                                        is Task.DownloadState.Completed,
                                        is Task.DownloadState.Canceled,
                                        is Task.DownloadState.Error -> false
                                        else -> true
                                    }
                                }
                                .takeIf { it > 0 },
                        modifier = Modifier.padding(top = 10.dp).animateItem(),
                    ) {
                        val failed =
                            activeDownloads.filter { (_, state) ->
                                state.downloadState is Task.DownloadState.Canceled ||
                                    state.downloadState is Task.DownloadState.Error
                            }
                        if (failed.isNotEmpty()) {
                            HeaderAction(Icons.Outlined.Refresh, R.string.retry_all) {
                                view.slightHapticFeedback()
                                failed.forEach { (task, _) -> downloader.restart(task) }
                            }
                        }
                        if (clearableTasks.isNotEmpty()) {
                            HeaderAction(Icons.Outlined.DeleteSweep, R.string.clear) {
                                view.slightHapticFeedback()
                                showClearDialog = true
                            }
                        }
                    }
                }
                items(
                    items = queueRows,
                    key = { (entry, index) ->
                        when (entry) {
                            is QueueEntry.Single -> entry.task.id
                            is QueueEntry.Group ->
                                if (index < 0) entry.group.id else entry.group.id + entry.part(index).key
                        }
                    },
                    contentType = { (entry, index) -> entry::class to (index >= 0) },
                ) { (entry, index) ->
                    when {
                        entry is QueueEntry.Single ->
                            QueuedDownload(
                                task = entry.task,
                                state = entry.state,
                                showThumbnail = showThumbnails,
                                downloader = downloader,
                                onSignIn = onNavigateToCookieGeneratorPage,
                                modifier = openGroups.rowAnimation(this),
                            )
                        entry is QueueEntry.Group && index < 0 ->
                            QueuedGroup(
                                entry = entry,
                                groups = openGroups,
                                showThumbnail = showThumbnails,
                                downloader = downloader,
                                modifier = openGroups.rowAnimation(this),
                            )
                        entry is QueueEntry.Group -> {
                            val modifier =
                                openGroups.partAnimation(this, entry.group.id, index, entry.partCount)
                            val place = GroupPart(isLast = index == entry.partCount - 1)
                            when (val part = entry.part(index)) {
                                QueueEntry.Part.Buttons ->
                                    QueuedGroupButtons(
                                        summary = entry.summary,
                                        onAction = { downloader.act(it, entry) },
                                        modifier = modifier,
                                    )
                                is QueueEntry.Part.Download ->
                                    QueuedDownload(
                                        task = part.task,
                                        state = part.state,
                                        showThumbnail = showThumbnails,
                                        downloader = downloader,
                                        onSignIn = onNavigateToCookieGeneratorPage,
                                        modifier = modifier,
                                        part = place,
                                    )
                                is QueueEntry.Part.File -> recentRow(part.info, place, modifier)
                            }
                        }
                    }
                }
            }

            if (recentFiveDownloadsFiltered.isNotEmpty()) {
                item(key = "recent header") {
                    SectionHeader(
                        text = stringResource(R.string.recent_downloads),
                        modifier = Modifier.padding(top = 10.dp).animateItem(),
                    ) {
                        TextButton(onClick = onNavigateToDownloads) {
                            Text(stringResource(R.string.show_all))
                        }
                        if (clearableTasks.isEmpty()) {
                            HeaderAction(Icons.Outlined.DeleteSweep, R.string.clear) {
                                view.slightHapticFeedback()
                                showClearDialog = true
                            }
                        }
                    }
                }
                items(
                    items = recentRows,
                    key = { (entry, index) ->
                        if (index < 0) entry.key else entry.key + entry.items[index].id
                    },
                    contentType = { (entry, index) -> entry.isGroup to (index >= 0) },
                ) { (entry, index) ->
                    when {
                        index >= 0 ->
                            recentRow(
                                entry.items[index],
                                GroupPart(
                                    isLast = index == entry.items.lastIndex,
                                    title = if (entry.isSubtitles) entry.names[index] else null,
                                    isSameVideo = entry.isSameVideo,
                                ),
                                openGroups.partAnimation(this, entry.key, index, entry.items.size),
                            )
                        entry.isGroup ->
                            FileGroup(
                                title = entryTitle(entry),
                                note = groupNote(entry),
                                thumbnailUrl = entry.items.first().thumbnailUrl,
                                icon = mediaIcon(entry.items.first().videoPath),
                                group = openGroups[entry.key],
                                onToggle = {
                                    view.slightHapticFeedback()
                                    openGroups.toggle(entry.key)
                                },
                                tagId = entry.group?.kind?.textId,
                                modifier = openGroups.rowAnimation(this),
                            )
                        else -> recentRow(entry.items.single(), null, openGroups.rowAnimation(this))
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        SealDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.clear_recent)) },
            text = { Text(stringResource(R.string.clear_recent_desc)) },
            confirmButton = {
                ConfirmButton(text = stringResource(R.string.clear)) {
                    showClearDialog = false
                    clearableTasks.forEach { downloader.remove(it) }
                    // Only this list starts again. The history page keeps every entry.
                    clearedId = recentDownloads.maxOfOrNull { it.id } ?: clearedId
                    RECENT_CLEARED_ID.updateInt(clearedId)
                }
            },
            dismissButton = { DismissButton { showClearDialog = false } },
        )
    }

    detailsIndex?.let { index ->
        // The list can become shorter while its details are open.
        val items = detailsItems.filter { item -> recentDownloads.any { it.id == item.id } }
        if (items.isEmpty()) detailsIndex = null
        else {
            DownloadDetailsSheet(
                items = items.map { it.toDetails() },
                initialIndex = index.coerceAtMost(items.lastIndex),
                onDismiss = { detailsIndex = null },
            )
        }
    }

    // Download Dialog
    var preferences by remember {
        mutableStateOf(DownloadUtil.DownloadPreferences.createFromPreferences())
    }
    val sheetValue by dialogViewModel.sheetValueFlow.collectAsStateWithLifecycle()
    val dialogState by dialogViewModel.sheetStateFlow.collectAsStateWithLifecycle()
    val selectionState = dialogViewModel.selectionStateFlow.collectAsStateWithLifecycle().value
    
    var showDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    
    LaunchedEffect(sheetValue) {
        if (sheetValue == DownloadDialogViewModel.SheetValue.Expanded) {
            // Presets can change on other pages and in Quick Download, so read them on every open.
            preferences = DownloadUtil.DownloadPreferences.createFromPreferences()
            showDialog = true
        } else {
            sheetState.slideAway()
            showDialog = false
        }
    }
    
    if (showDialog) {
        // Remembered because Config() reads preferences, and inside the if so that every open
        // starts from the saved choice.
        val dialogConfig = remember { Config() }
        val openSignIn = { url: String ->
            // An open sheet would bring the app back to Home.
            dialogViewModel.postAction(Action.HideSheet)
            onNavigateToCookieGeneratorPage(url)
        }
        DownloadDialog(
            state = dialogState,
            sheetState = sheetState,
            config = dialogConfig,
            preferences = preferences,
            onPreferencesUpdate = { preferences = it },
            onActionPost = { dialogViewModel.postAction(it) },
            onNavigateToCookieGeneratorPage = openSignIn,
            onSignIn = openSignIn,
        )
    }
    
    when (selectionState) {
        is DownloadDialogViewModel.SelectionState.FormatSelection ->
            FormatPage(
                state = selectionState,
                onDismissRequest = { dialogViewModel.postAction(Action.Reset) },
            )
        
        is DownloadDialogViewModel.SelectionState.PlaylistSelection ->
            // A shared link can bring another playlist while this one is open. The ticks of the old
            // one do not belong to it.
            key(selectionState) {
                PlaylistSelectionPage(
                    state = selectionState,
                    onDismissRequest = { dialogViewModel.postAction(Action.Reset) },
                )
            }
        
        is DownloadDialogViewModel.SelectionState.SubtitleSelection ->
            SubtitlePage(
                state = selectionState,
                onDismissRequest = { dialogViewModel.postAction(Action.Reset) },
            )

        DownloadDialogViewModel.SelectionState.Idle -> {}
    }
}


private const val TAG = "HomePage"

/** The field for a link, with the button that the whole app is about. */
@Composable
private fun LinkField(
    value: String,
    onValueChange: (String) -> Unit,
    onPaste: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val placeholder = stringResource(R.string.enter_url_to_download)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(54.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f).semantics { contentDescription = placeholder },
            singleLine = true,
            textStyle =
                MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.sealColors.action),
            keyboardOptions =
                KeyboardOptions(
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
            keyboardActions = KeyboardActions(onGo = { onDownload() }),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    field()
                }
            },
        )
        if (value.isEmpty()) {
            IconButton(onClick = onPaste) {
                Icon(
                    Icons.Outlined.ContentPaste,
                    stringResource(R.string.paste),
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            IconButton(onClick = { onValueChange("") }) {
                Icon(
                    Icons.Outlined.Close,
                    stringResource(R.string.clear),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        FilledIconButton(
            onClick = onDownload,
            modifier = Modifier.size(42.dp),
            shape = MaterialTheme.shapes.small,
            colors =
                IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.sealColors.action,
                    contentColor = MaterialTheme.sealColors.onAction,
                ),
        ) {
            Icon(
                Icons.Outlined.FileDownload,
                stringResource(R.string.start_download),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun ToolChip(textId: Int, icon: ImageVector, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(stringResource(textId)) },
        leadingIcon = {
            Icon(icon, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
        },
        colors =
            AssistChipDefaults.assistChipColors(
                labelColor = MaterialTheme.colorScheme.onSurface,
                leadingIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        border =
            AssistChipDefaults.assistChipBorder(
                enabled = true,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
            ),
    )
}

@Composable
private fun HeaderAction(icon: ImageVector, textId: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(textId),
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A finished download on Home, with what its menu does. */
@Composable
private fun RecentDownload(
    downloadInfo: DownloadedVideoInfo,
    part: GroupPart?,
    onShowDetails: () -> Unit,
    onHide: (DownloadedVideoInfo) -> Unit,
    onDelete: (DownloadedVideoInfo) -> Unit,
    modifier: Modifier,
    refreshKey: Int,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val clipboardManager = LocalClipboardManager.current
    var isDeleting by remember { mutableStateOf(false) }

    // The progress of a running download draws this page several times a second. With the same
    // functions every time, the rows and an open menu stay as they are.
    val info by rememberUpdatedState(downloadInfo)
    val showDetails by rememberUpdatedState(onShowDetails)
    val hide by rememberUpdatedState(onHide)
    val onClick = remember {
        {
            FileUtil.openFile(info.videoPath) { context.makeToast(R.string.file_unavailable) }
            Unit
        }
    }
    val onShare = remember {
        {
            view.slightHapticFeedback()
            FileUtil.createIntentForSharingFile(info.videoPath)?.let {
                val title = context.getString(R.string.share)
                context.startActivity(Intent.createChooser(it, title))
            } ?: context.makeToast(R.string.file_unavailable)
            Unit
        }
    }
    val onCopyLink = remember {
        {
            view.slightHapticFeedback()
            clipboardManager.setText(AnnotatedString(info.videoUrl))
            context.makeToast(R.string.link_copied)
        }
    }
    val onDetailsClick = remember {
        {
            view.slightHapticFeedback()
            showDetails()
        }
    }
    val onDeleteClick = remember {
        {
            view.slightHapticFeedback()
            isDeleting = true
        }
    }
    val onHideClick = remember {
        {
            view.slightHapticFeedback()
            hide(info)
        }
    }
    FinishedDownloadRow(
        downloadInfo = downloadInfo,
        onClick = onClick,
        onShare = onShare,
        onCopyLink = onCopyLink,
        onShowDetails = onDetailsClick,
        onDelete = onDeleteClick,
        onHide = onHideClick,
        modifier = modifier,
        refreshKey = refreshKey,
        part = part,
    )
    if (isDeleting) {
        DeleteDialog(
            text = stringResource(R.string.delete_info_msg).format(info.videoTitle),
            onDismiss = { isDeleting = false },
        ) {
            isDeleting = false
            onDelete(info)
        }
    }
}

@Composable
private fun DeleteDialog(text: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    SealDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_info)) },
        text = { Text(text) },
        confirmButton = { DestructiveButton(stringResource(R.string.delete), onDelete) },
        dismissButton = { DismissButton(onClick = onDismiss) },
    )
}

/** A playlist or a batch in the queue. */
@Composable
private fun QueuedGroup(
    entry: QueueEntry.Group,
    groups: OpenGroups,
    showThumbnail: Boolean,
    downloader: DownloaderV2,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    QueuedGroupRow(
        entry = entry,
        group = groups[entry.group.id],
        onToggle = {
            view.slightHapticFeedback()
            groups.toggle(entry.group.id)
        },
        onAction = {
            view.slightHapticFeedback()
            downloader.act(it, entry)
        },
        modifier = modifier,
        showThumbnail = showThumbnail,
    )
}

/** Does the same with all downloads of a group. */
private fun DownloaderV2.act(action: GroupAction, entry: QueueEntry.Group) {
    val tasks = entry.tasks.map { (task, _) -> task }
    fun tasksIn(isWanted: (Task.DownloadState) -> Boolean) =
        entry.tasks.filter { (_, state) -> isWanted(state.downloadState) }.map { (task, _) -> task }
    when (action) {
        GroupAction.Pause -> pauseAll(tasks)
        GroupAction.Resume -> tasksIn { it is Task.DownloadState.Paused }.forEach { resume(it) }
        GroupAction.Retry ->
            tasksIn { it is Task.DownloadState.Error || it is Task.DownloadState.Canceled }.forEach { restart(it) }
        // Paused first. Otherwise the next one would start for each canceled one.
        GroupAction.Cancel -> {
            pauseAll(tasks)
            tasks.forEach { cancel(it) }
        }
        GroupAction.Remove -> tasks.forEach { remove(it) }
    }
}

/** A row of the queue together with everything that it can open. */
@Composable
private fun QueuedDownload(
    task: Task,
    state: Task.State,
    showThumbnail: Boolean,
    downloader: DownloaderV2,
    onSignIn: (String) -> Unit,
    modifier: Modifier = Modifier,
    part: GroupPart? = null,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current
    var details by remember { mutableStateOf<DownloadDetails?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    var isChoosingProxy by remember { mutableStateOf(false) }

    QueuedDownloadRow(
        task = task,
        state = state,
        showThumbnail = showThumbnail,
        modifier = modifier,
        part = part,
        onAction = { action ->
            view.slightHapticFeedback()
            when (action) {
                UiAction.Pause -> downloader.pause(task)
                UiAction.Cancel -> downloader.cancel(task)
                UiAction.Delete -> isDeleting = true
                UiAction.Resume -> downloader.resume(task)
                UiAction.Retry -> downloader.restart(task)
                UiAction.ChooseProxy -> isChoosingProxy = true
                UiAction.SignIn -> SiteAccess.signInPageOf(task.url)?.let(onSignIn)
                is UiAction.CopyErrorReport -> {
                    clipboardManager.setText(
                        AnnotatedString(getErrorReport(action.throwable, task.url))
                    )
                    context.makeToast(R.string.error_copied)
                }
                UiAction.CopyVideoURL -> {
                    clipboardManager.setText(AnnotatedString(task.url))
                    context.makeToast(R.string.link_copied)
                }
                UiAction.ShowDetails -> details = task.toDetails(state)
                is UiAction.OpenFile ->
                    action.filePath?.let {
                        FileUtil.openFile(path = it) { context.makeToast(R.string.file_unavailable) }
                    }
                is UiAction.OpenThumbnailURL -> uriHandler.openUri(action.url)
                is UiAction.OpenVideoURL -> uriHandler.openUri(action.url)
                is UiAction.ShareFile ->
                    FileUtil.createIntentForSharingFile(action.filePath)?.let {
                        val title = context.getString(R.string.share)
                        context.startActivity(Intent.createChooser(it, title))
                    } ?: context.makeToast(R.string.file_unavailable)
            }
        },
    )

    details?.let { DownloadDetailsSheet(items = listOf(it), onDismiss = { details = null }) }

    if (isChoosingProxy) {
        ProxyPickerDialog(
            selectedId = CountryAccess.proxyFor(task.url)?.id,
            errorMessage = (state.downloadState as? Task.DownloadState.Error)?.throwable?.message,
            onPick = { proxy ->
                isChoosingProxy = false
                CountryAccess.choose(task.url, proxy?.id)
                CountryAccess.copyWay(task.url, state.videoInfo?.originalUrl)
                CountryAccess.copyWay(task.url, state.videoInfo?.webpageUrl)
                downloader.restart(task)
            },
            onDismiss = { isChoosingProxy = false },
        )
    }

    if (isDeleting) {
        DeleteDialog(
            text = stringResource(R.string.delete_task_msg, state.viewState.title.ifBlank { task.url }),
            onDismiss = { isDeleting = false },
        ) {
            isDeleting = false
            downloader.remove(task)
        }
    }
}

/**
 * Returns a numeric sort priority for a [Task.DownloadState] so that the
 * Recent Downloads list always shows items in the order:
 *
 *   Running                (0)    →  actively downloading NOW
 *   FetchingInfo           (1)    →  actively fetching metadata NOW
 *   ReadyWithInfo          (2)    →  info fetched, waiting for a download slot
 *   Idle                   (3)    →  just queued, nothing started yet
 *   Paused                 (4)    →  user-paused
 *   Canceled               (5)    →  user-canceled
 *   Error                  (6)    →  failed
 *   Completed              (7)    →  transition state before DB flush
 *
 * Lower number = shown closer to the top of the list.
 */
private fun downloadStateSortPriority(state: Task.DownloadState): Int = when (state) {
    is Task.DownloadState.Running       -> 0  // actively downloading right now
    is Task.DownloadState.FetchingInfo  -> 1  // actively fetching metadata right now
    Task.DownloadState.ReadyWithInfo    -> 2  // info fetched, waiting for a download slot — more advanced than Idle
    Task.DownloadState.Idle             -> 3  // just queued, nothing started yet
    is Task.DownloadState.Paused        -> 4  // user-paused
    is Task.DownloadState.Canceled      -> 5  // user-canceled
    is Task.DownloadState.Error         -> 6  // failed
    is Task.DownloadState.Completed     -> 7  // done, transitioning to DB section
}
