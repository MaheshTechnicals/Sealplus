package com.junkfood.seal.ui.page.home

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExitToApp
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.Stage
import com.junkfood.seal.ui.common.HapticFeedback.slightHapticFeedback
import com.junkfood.seal.ui.common.LocalDarkTheme
import com.junkfood.seal.ui.common.LocalGradientDarkMode
import com.junkfood.seal.ui.common.ThemedIconColors
import com.junkfood.seal.ui.page.downloadv2.UiAction
import com.junkfood.seal.ui.page.downloadv2.configure.Config
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialog
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel.Action
import com.junkfood.seal.ui.page.downloadv2.configure.FormatPage
import com.junkfood.seal.ui.page.downloadv2.configure.PlaylistSelectionPage
import com.junkfood.seal.ui.page.downloadv2.configure.SubtitlePage
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.theme.GradientDarkColors
import com.junkfood.seal.util.DISABLE_PREVIEW
import com.junkfood.seal.util.DatabaseUtil
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import java.io.File
import com.junkfood.seal.util.toFileSizeText
import com.junkfood.seal.util.getErrorReport
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.matchUrlFromClipboard
import com.junkfood.seal.util.SPONSOR_DIALOG_FREQUENCY
import com.junkfood.seal.util.SPONSOR_DIALOG_LAST_SHOWN
import com.junkfood.seal.util.SPONSOR_FREQ_OFF
import com.junkfood.seal.util.SPONSOR_FREQ_WEEKLY
import com.junkfood.seal.util.BATTERY_POPUP_HIDDEN
import com.junkfood.seal.util.BatteryUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateInt
import com.junkfood.seal.util.RECENT_CLEARED_ID
import com.junkfood.seal.util.PreferenceUtil.getLong
import com.junkfood.seal.util.PreferenceUtil.updateLong
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.key
import com.junkfood.seal.util.NETWORK_TYPE_RESTRICTION
import com.junkfood.seal.util.NETWORK_WIFI_ONLY
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.shortSizeText
import com.junkfood.seal.ui.page.settings.network.ProxyPickerDialog
import com.junkfood.seal.util.CountryAccess
import com.junkfood.seal.util.SiteAccess
import com.junkfood.seal.util.toDurationText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewHomePage(
    modifier: Modifier = Modifier,
    onMenuOpen: () -> Unit = {},
    onNavigateToDownloads: () -> Unit = {},
    onNavigateToBrowser: () -> Unit = {},
    onNavigateToSupport: () -> Unit = {},
    onNavigateToBatchUrlImport: () -> Unit = {},
    onNavigateToVideoInfoDownload: () -> Unit = {},
    onNavigateToThumbnailDownload: () -> Unit = {},
    onNavigateToCommentDownload: () -> Unit = {},
    onNavigateToCookieGeneratorPage: (String) -> Unit = {},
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
    LaunchedEffect(Unit) {
        DatabaseUtil.getVisibleDownloadHistoryFlow().collect { list ->
            recentDownloads = list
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
    
    // Get recent 5 downloads (remove duplicates by video URL and path to prevent duplicate cards)
    var clearedId by remember { mutableIntStateOf(RECENT_CLEARED_ID.getInt(0)) }
    val recentFiveDownloads = remember(recentDownloads, clearedId) {
        recentDownloads
            .filter { it.id > clearedId }
            .distinctBy { it.videoUrl + it.videoPath } // Use both URL and path to ensure uniqueness
            .takeLast(5)
            .reversed()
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

    // Create a comprehensive set of identifiers from recent downloads to avoid duplicates
    val recentDownloadIdentifiers = remember(recentFiveDownloads) {
        recentFiveDownloads.flatMap { download ->
            listOf(
                download.videoUrl,
                download.videoPath,
                "${download.videoUrl}|${download.videoPath}"
            )
        }.toSet()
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
    // IMPORTANT: recentDownloadIdentifiers is a plain Set (not snapshot state), so
    // derivedStateOf cannot track it. We pass it as a key to remember() so the
    // derivedStateOf object is recreated (and re-evaluated) whenever the DB-backed
    // identifiers set changes — e.g. when a completed task is flushed to the DB.
    val activeDownloads by remember(recentDownloadIdentifiers) {
        derivedStateOf {
            taskStateMap
                .filter { (task, state) ->
                    val ds = state.downloadState
                    when {
                        ds is Task.DownloadState.Completed -> {
                            // Not by the link: the same video can be downloaded more than once.
                            ds.filePath !in recentDownloadIdentifiers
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

    // Exclude recent-DB entries whose URL is being downloaded right now so items
    // don't appear in both sections simultaneously during the Running → Completed transition.
    // Also exclude optimistically hidden items so the card vanishes before the DB Flow re-emits.
    val recentFiveDownloadsFiltered = remember(recentFiveDownloads, activeTaskUrls, localHiddenIds) {
        recentFiveDownloads.filter { it.videoUrl !in activeTaskUrls && it.id !in localHiddenIds }
    }

    // What "Clear" removes from the queue. Everything that can still continue stays.
    val clearableTasks by remember(recentDownloadIdentifiers) {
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

    // Hoisted state for the Spotify-style swipeable download-details sheet: holds the index
    // (within recentFiveDownloadsFiltered) of the card whose details are being viewed, or null
    // when the sheet is closed. Kept as an index (not the item itself) so left/right swipes
    // inside the sheet can move to adjacent list entries.
    var detailsDialogIndex by remember { mutableStateOf<Int?>(null) }
    
    // Handle back press to show exit confirmation
    BackHandler {
        showExitDialog = true
    }
    
    // Notification Permission Dialog
    if (showNotificationPermissionDialog) {
        AlertDialog(
            onDismissRequest = { 
                showNotificationPermissionDialog = false
                if (shouldPromptBatteryDialog()) {
                    showBatteryOptimizationDialog = true
                }
            },
            icon = { 
                Icon(
                    imageVector = Icons.Outlined.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { 
                Text(
                    text = stringResource(R.string.notification_permission_required),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { 
                Text(
                    text = stringResource(R.string.notification_permission_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showNotificationPermissionDialog = false
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            // Open notification settings directly
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            }
                            notificationSettingsLauncher.launch(intent)
                        }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.grant_permission),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { 
                        showNotificationPermissionDialog = false
                        if (shouldPromptBatteryDialog()) {
                            showBatteryOptimizationDialog = true
                        }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.skip),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        )
    }
    
    // Battery Optimization Dialog — closing it in any way means it is not shown again.
    if (showBatteryOptimizationDialog) {
        AlertDialog(
            onDismissRequest = {
                closeBatteryDialog()
            },
            icon = { 
                Icon(
                    imageVector = Icons.Outlined.BatteryChargingFull,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = { 
                Text(
                    text = stringResource(R.string.battery_configuration),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            },
            text = { 
                Column {
                    Text(
                        text = stringResource(R.string.battery_configuration_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val batteryDescResId = remember {
                        BatteryUtil.getBatterySettingsDescResId(BatteryUtil.getManufacturer())
                    }
                    Text(
                        text = stringResource(batteryDescResId),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        closeBatteryDialog()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            // Wrap in try-catch: on some OEM ROMs (e.g. HarmonyOS 4.x) an
                            // intent may pass resolveActivity() but still throw a
                            // SecurityException or ActivityNotFoundException when launched
                            // due to a restricted permission requirement. Fall back to the
                            // standard Android battery settings in that case.
                            runCatching {
                                val intent = BatteryUtil.buildBatterySettingsIntent(context)
                                batteryOptimizationLauncher.launch(intent)
                            }.onFailure { oemErr ->
                                Log.w("NewHomePage", "OEM battery intent failed, using fallback: ${oemErr.message}")
                                runCatching {
                                    batteryOptimizationLauncher.launch(
                                        BatteryUtil.buildStandardBatteryIntent(context)
                                    )
                                }.onFailure { fallbackErr ->
                                    // ACTION_APPLICATION_DETAILS_SETTINGS should always be
                                    // resolvable; if even this fails, log and do nothing.
                                    Log.e("NewHomePage", "Fallback battery intent also failed: ${fallbackErr.message}")
                                }
                            }
                        }
                    }
                ) {
                    Text(
                        text = stringResource(R.string.open_settings),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        closeBatteryDialog()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.skip),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        )
    }

    // Sponsor support dialog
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

    // Exit confirmation dialog
    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            icon = { Icon(Icons.Outlined.ExitToApp, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary) },
            title = { Text(stringResource(R.string.exit_app_title)) },
            text = { Text(stringResource(R.string.exit_app_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showExitDialog = false
                        activity?.finish()
                    }
                ) {
                    Text(stringResource(R.string.exit))
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) {
                    Text(stringResource(R.string.dismiss))
                }
            }
        )
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = stringResource(R.string.home),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onMenuOpen) {
                        Icon(
                            imageVector = Icons.Outlined.Menu,
                            contentDescription = stringResource(R.string.show_navigation_drawer),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToBrowser) {
                        Icon(
                            imageVector = Icons.Outlined.Language,
                            contentDescription = stringResource(R.string.browser_title),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onNavigateToSupport) {
                        Icon(
                            imageVector = Icons.Outlined.AttachMoney,
                            contentDescription = stringResource(R.string.sponsor),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    IconButton(onClick = onNavigateToDownloads) {
                        Icon(
                            imageVector = Icons.Outlined.FileDownload,
                            contentDescription = stringResource(R.string.downloads_history),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Seal+ Branding with animated glowing "+"
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Seal",
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        AnimatedGlowingPlus()
                    }
                }
            }

            // Quick-access row for the 4 More Tools — icon-only, no labels/section header per
            // design intent, so it reads as a native strip of shortcuts rather than a separate
            // "section" bolted onto the home screen.
            item {
                QuickToolsRow(
                    onThumbnailDownload = onNavigateToThumbnailDownload,
                    onVideoInfoDownload = onNavigateToVideoInfoDownload,
                    onCommentDownload = onNavigateToCommentDownload,
                    onBatchUrlImport = onNavigateToBatchUrlImport,
                )
            }
            
            // URL Input Field with Download Button
            item {
                URLInputField(
                    value = urlText,
                    onValueChange = { urlText = it },
                    onDownloadClick = {
                        if (urlText.isNotBlank()) {
                            view.slightHapticFeedback()
                            // Keep the text when the download is refused, e.g. without network.
                            if (dialogViewModel.startDownload(listOf(urlFromInput(urlText)))) {
                                urlText = ""
                            }
                            keyboardController?.hide()
                        } else {
                            context.makeToast(R.string.url_empty)
                        }
                    },
                    onPasteClick = {
                        // Shows its own message, also when there is no link.
                        val url =
                            context.matchUrlFromClipboard(clipboardManager.getText()?.text ?: "")
                        if (url.isNotEmpty()) urlText = url
                    }
                )
            }
            
            // Recent Downloads Section - combines both active and completed.
            // Use activeDownloads (not taskStateMap) so the header hides correctly when all
            // tasks are Completed and already present in the DB-backed section.
            if (activeDownloads.isNotEmpty() || recentFiveDownloadsFiltered.isNotEmpty()) {
                item {
                    // Retry All lives here too, so canceled/failed tasks can be restarted from
                    // the home screen without opening the Downloads page.
                    val hasRetryableTasks by remember {
                        derivedStateOf {
                            taskStateMap.values.any {
                                it.downloadState is Task.DownloadState.Canceled ||
                                    it.downloadState is Task.DownloadState.Error
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.recent_downloads),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (hasRetryableTasks) {
                            IconButton(
                                onClick = {
                                    view.slightHapticFeedback()
                                    // Restart every task in a Canceled or Error state.
                                    taskStateMap.entries
                                        .filter { (_, state) ->
                                            state.downloadState is Task.DownloadState.Canceled ||
                                                state.downloadState is Task.DownloadState.Error
                                        }
                                        .map { it.key }
                                        .forEach { downloader.restart(it) }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Replay,
                                    contentDescription = stringResource(R.string.retry_all),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        if (clearableTasks.isNotEmpty() || recentFiveDownloadsFiltered.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    view.slightHapticFeedback()
                                    showClearDialog = true
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteSweep,
                                    contentDescription = stringResource(R.string.clear),
                                    tint = MaterialTheme.colorScheme.tertiary,
                                )
                            }
                        }
                    }
                }
            }
            
            // Show active downloads first
            if (activeDownloads.isNotEmpty()) {
                items(
                    items = activeDownloads,
                    key = { (task, _) -> task.id }
                ) { (task, state) ->
                    var showDetailsDialog by remember { mutableStateOf(false) }
                    // Combine task+state into a single holder to avoid a TOCTOU window where
                    // two separate state writes could cause a recomposition between them —
                    // detailsTask set but detailsState still null → NPE in DownloadDetailsDialog.
                    var detailsInfo by remember { mutableStateOf<Pair<Task, Task.State>?>(null) }
                    var showActiveDeleteDialog by remember { mutableStateOf(false) }
                    var showProxyDialog by remember { mutableStateOf(false) }
                    
                    ActiveDownloadCard(
                        task = task,
                        state = state,
                        showThumbnail = showThumbnails,
                        onAction = { action ->
                            view.slightHapticFeedback()
                            when (action) {
                                UiAction.Pause -> downloader.pause(task)
                                UiAction.Cancel -> downloader.cancel(task)
                                UiAction.Delete -> showActiveDeleteDialog = true
                                UiAction.Resume -> downloader.resume(task)
                                UiAction.Retry -> downloader.restart(task)
                                UiAction.ChooseProxy -> showProxyDialog = true
                                is UiAction.CopyErrorReport -> {
                                    clipboardManager.setText(
                                        AnnotatedString(getErrorReport(action.throwable, task.url))
                                    )
                                    context.makeToast(R.string.error_copied)
                                }
                                is UiAction.CopyVideoURL -> {
                                    clipboardManager.setText(AnnotatedString(task.url))
                                    context.makeToast(R.string.link_copied)
                                }
                                UiAction.ShowDetails -> {
                                    detailsInfo = task to state
                                    showDetailsDialog = true
                                }
                                is UiAction.OpenFile -> {
                                    action.filePath?.let {
                                        FileUtil.openFile(path = it) { 
                                            context.makeToast(R.string.file_unavailable) 
                                        }
                                    }
                                }
                                is UiAction.OpenThumbnailURL -> {
                                    uriHandler.openUri(action.url)
                                }
                                is UiAction.OpenVideoURL -> {
                                    uriHandler.openUri(action.url)
                                }
                                is UiAction.ShareFile -> {
                                    val shareTitle = context.getString(R.string.share)
                                    FileUtil.createIntentForSharingFile(action.filePath)?.let {
                                        context.startActivity(Intent.createChooser(it, shareTitle))
                                    } ?: context.makeToast(R.string.file_unavailable)
                                }
                            }
                        }
                    )
                    
                    val detailsSnapshot = detailsInfo
                    if (showDetailsDialog && detailsSnapshot != null) {
                        DownloadDetailsDialog(
                            task = detailsSnapshot.first,
                            state = detailsSnapshot.second,
                            onDismiss = { showDetailsDialog = false }
                        )
                    }

                    if (showProxyDialog) {
                        ProxyPickerDialog(
                            selectedId = CountryAccess.proxyFor(task.url)?.id,
                            errorMessage =
                                (state.downloadState as? Task.DownloadState.Error)?.throwable?.message,
                            onPick = { proxy ->
                                showProxyDialog = false
                                CountryAccess.choose(task.url, proxy?.id)
                                CountryAccess.copyWay(task.url, state.videoInfo?.originalUrl)
                                CountryAccess.copyWay(task.url, state.videoInfo?.webpageUrl)
                                downloader.restart(task)
                            },
                            onDismiss = { showProxyDialog = false },
                        )
                    }

                    if (showActiveDeleteDialog) {
                        val deleteTitle = state.viewState.title.ifBlank { task.url }
                        SealDialog(
                            onDismissRequest = { showActiveDeleteDialog = false },
                            title = { Text(text = stringResource(R.string.delete_info)) },
                            icon = {
                                Icon(
                                    Icons.Outlined.Delete,
                                    null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            },
                            text = {
                                Text(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                                    text = stringResource(R.string.delete_task_msg, deleteTitle),
                                )
                            },
                            confirmButton = {
                                ConfirmButton {
                                    showActiveDeleteDialog = false
                                    downloader.remove(task)
                                }
                            },
                            dismissButton = { DismissButton { showActiveDeleteDialog = false } },
                        )
                    }
                }
            }
            
            // Show recent completed downloads
            if (recentFiveDownloadsFiltered.isNotEmpty()) {
                items(
                    items = recentFiveDownloadsFiltered,
                    key = { it.id }
                ) { downloadInfo ->
                    var showRecentDeleteDialog by remember { mutableStateOf(false) }

                    // rememberUpdatedState ensures the lambdas below always call the LATEST
                    // version of these closures without creating a new lambda instance on every
                    // recomposition. This is critical: during an active download, taskStateMap
                    // updates every ~200ms which triggers recomposition of this item. Without
                    // rememberUpdatedState, each recomposition creates new lambda objects →
                    // RecentDownloadCard sees its parameters as changed → fully recomposes →
                    // the open DropdownMenu loses its composition state and dismisses.
                    // With rememberUpdatedState, the lambda references passed to RecentDownloadCard
                    // are stable across recompositions, so the card only recomposes when
                    // downloadInfo itself actually changes.
                    val currentDownloadInfo by rememberUpdatedState(downloadInfo)
                    val currentList by rememberUpdatedState(recentFiveDownloadsFiltered)
                    val currentLocalHiddenIds by rememberUpdatedState(localHiddenIds)
                    
                    val stableOnClick: () -> Unit = remember {
                        {
                            FileUtil.openFile(currentDownloadInfo.videoPath) {
                                context.makeToast(R.string.file_unavailable)
                            }
                            Unit
                        }
                    }
                    val stableOnShare: () -> Unit = remember {
                        {
                            view.slightHapticFeedback()
                            val shareTitle = context.getString(R.string.share)
                            FileUtil.createIntentForSharingFile(currentDownloadInfo.videoPath)?.let {
                                context.startActivity(Intent.createChooser(it, shareTitle))
                            } ?: context.makeToast(R.string.file_unavailable)
                            Unit
                        }
                    }
                    val stableOnCopyLink: () -> Unit = remember {
                        {
                            view.slightHapticFeedback()
                            clipboardManager.setText(AnnotatedString(currentDownloadInfo.videoUrl))
                            context.makeToast(R.string.link_copied)
                        }
                    }
                    val stableOnShowDetails: () -> Unit = remember {
                        {
                            view.slightHapticFeedback()
                            val idx = currentList.indexOfFirst { it.id == currentDownloadInfo.id }
                            detailsDialogIndex = if (idx >= 0) idx else 0
                        }
                    }
                    val stableOnDelete: () -> Unit = remember {
                        {
                            view.slightHapticFeedback()
                            showRecentDeleteDialog = true
                        }
                    }
                    val stableOnHide: () -> Unit = remember {
                        {
                            view.slightHapticFeedback()
                            val info = currentDownloadInfo
                            localHiddenIds = currentLocalHiddenIds + info.id
                            // Must finish after leaving Home: the file is moved first, then the
                            // new path is saved.
                            App.applicationScope.launch(Dispatchers.IO) {
                                // Android can refuse it. Then the card has to come back.
                                if (!DatabaseUtil.hideItem(info)) {
                                    withContext(Dispatchers.Main) {
                                        localHiddenIds = localHiddenIds - info.id
                                    }
                                }
                            }
                            Unit
                        }
                    }
                    
                    RecentDownloadCard(
                        downloadInfo = downloadInfo,
                        refreshKey = lifecycleRefreshTrigger,
                        onClick = stableOnClick,
                        onShare = stableOnShare,
                        onCopyLink = stableOnCopyLink,
                        onShowDetails = stableOnShowDetails,
                        onDelete = stableOnDelete,
                        onHide = stableOnHide,
                    )
                    
                    if (showRecentDeleteDialog) {
                        SealDialog(
                            onDismissRequest = { showRecentDeleteDialog = false },
                            title = { Text(text = stringResource(R.string.delete_info)) },
                            icon = {
                                Icon(
                                    Icons.Outlined.Delete,
                                    null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            },
                            text = {
                                Text(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                                    text = stringResource(R.string.delete_info_msg).format(downloadInfo.videoTitle),
                                )
                            },
                            confirmButton = {
                                ConfirmButton {
                                    showRecentDeleteDialog = false
                                    // Use currentDownloadInfo and currentLocalHiddenIds
                                    // (from rememberUpdatedState) so we always act on the
                                    // latest item data — not a stale snapshot captured
                                    // when this lambda was first composed.
                                    val info = currentDownloadInfo
                                    localHiddenIds = currentLocalHiddenIds + info.id
                                    scope.launch(Dispatchers.IO) {
                                        DatabaseUtil.deleteInfoList(
                                            infoList = listOf(info),
                                            deleteFile = false
                                        )
                                    }
                                }
                            },
                            dismissButton = { DismissButton { showRecentDeleteDialog = false } },
                        )
                    }
                }
            }
            
            // Bottom spacing
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showClearDialog) {
        SealDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(text = stringResource(R.string.clear_recent)) },
            icon = {
                Icon(
                    Icons.Outlined.DeleteSweep,
                    null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
            },
            text = {
                Text(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                    text = stringResource(R.string.clear_recent_desc),
                )
            },
            confirmButton = {
                ConfirmButton {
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

    // Spotify-style swipeable details sheet for recent downloads. A single sheet instance is
    // shared across all cards; detailsDialogIndex tracks which item (by position in
    // recentFiveDownloadsFiltered) is currently shown, so left/right swipes just move the index.
    detailsDialogIndex?.let { index ->
        // The underlying list is a live Flow and can shrink while the sheet is open (e.g. the
        // user deletes/hides the item they're viewing). Clamp to the last valid index, or close
        // the sheet entirely if nothing is left to show.
        if (recentFiveDownloadsFiltered.isEmpty()) {
            detailsDialogIndex = null
        } else {
            val safeIndex = index.coerceIn(0, recentFiveDownloadsFiltered.lastIndex)
            RecentDownloadDetailsDialog(
                downloadInfoList = recentFiveDownloadsFiltered,
                initialIndex = safeIndex,
                onDismiss = { detailsDialogIndex = null }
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
            launch { sheetState.hide(); showDialog = false }
        }
    }
    
    if (showDialog) {
        // Remembered because Config() reads preferences, and inside the if so that every open
        // starts from the saved choice.
        val dialogConfig = remember { Config() }
        DownloadDialog(
            state = dialogState,
            sheetState = sheetState,
            config = dialogConfig,
            preferences = preferences,
            onPreferencesUpdate = { preferences = it },
            onActionPost = { dialogViewModel.postAction(it) },
            onNavigateToCookieGeneratorPage = { url ->
                // An open sheet would bring the app back to Home.
                dialogViewModel.postAction(Action.HideSheet)
                onNavigateToCookieGeneratorPage(url)
            },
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

@Composable
fun URLInputField(
    value: String,
    onValueChange: (String) -> Unit,
    onDownloadClick: () -> Unit,
    onPasteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalDarkTheme.current.isDarkTheme()
    val isGradientDark = LocalGradientDarkMode.current
    val fullPlaceholder = stringResource(R.string.enter_url_to_download)

    // Typewriter animation: reveal characters one by one
    var displayedLength by remember { mutableStateOf(0) }
    
    LaunchedEffect(Unit) {
        displayedLength = 0
        for (i in 1..fullPlaceholder.length) {
            delay(50L)
            displayedLength = i
        }
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp),
        placeholder = { GradientPlaceholder(text = fullPlaceholder.take(displayedLength)) },
        singleLine = true,
        shape = RoundedCornerShape(32.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDownloadClick() }),
        trailingIcon = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (value.isEmpty()) {
                    IconButton(onClick = onPasteClick) {
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = stringResource(R.string.paste),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                
                FilledIconButton(
                    onClick = onDownloadClick,
                    modifier = Modifier
                        .size(48.dp)
                        .padding(end = 4.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isGradientDark && isDarkTheme) {
                            GradientDarkColors.GradientPrimaryStart
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.FileDownload,
                        contentDescription = stringResource(R.string.download),
                        tint = Color.White
                    )
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = if (isGradientDark && isDarkTheme) {
                GradientDarkColors.GradientPrimaryStart
            } else {
                MaterialTheme.colorScheme.primary
            },
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
        )
    )
}

/** Text with a moving gradient. The position is read while drawing, so nothing recomposes. */
@Composable
private fun GradientPlaceholder(text: String) {
    val gradientShift = rememberInfiniteTransition(label = "placeholderGradient").animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "placeholderShift"
    )

    val gradientColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primary,
    )

    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            // Own layer, so SrcIn below paints only the letters.
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.linearGradient(
                        colors = gradientColors,
                        start = Offset(gradientShift.value, 0f),
                        end = Offset(gradientShift.value + 400f, 0f),
                        tileMode = TileMode.Mirror
                    ),
                    blendMode = BlendMode.SrcIn
                )
            }
    )
}

/** Size and date of a downloaded file. */
private data class FileFacts(val sizeBytes: Long, val lastModified: Long)

/** Null when the file is gone. Files on the SD card are content URIs. Call off the main thread. */
private fun readFileFacts(context: Context, path: String): FileFacts? =
    if (path.startsWith("content://")) {
        DocumentFile.fromSingleUri(context, Uri.parse(path))
            ?.takeIf { it.exists() }
            ?.let { FileFacts(it.length(), it.lastModified()) }
    } else {
        File(path).takeIf { it.exists() }?.let { FileFacts(it.length(), it.lastModified()) }
    }

@Composable
fun RecentDownloadCard(
    downloadInfo: DownloadedVideoInfo,
    onClick: () -> Unit,
    onShare: () -> Unit,
    onCopyLink: () -> Unit,
    onShowDetails: () -> Unit,
    onDelete: () -> Unit,
    onHide: () -> Unit = {},
    refreshKey: Int = 0,
    modifier: Modifier = Modifier
) {
    val isDarkTheme = LocalDarkTheme.current.isDarkTheme()
    val isGradientDark = LocalGradientDarkMode.current
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    // Use produceState so fileExists is re-checked on every recomposition trigger (refreshKey
    // changes on ON_RESUME), and also whenever the video path itself changes. True until known,
    // so an existing file does not flash as missing.
    val fileExists by produceState(initialValue = true, key1 = downloadInfo.videoPath, key2 = refreshKey) {
        value = withContext(Dispatchers.IO) { readFileFacts(context, downloadInfo.videoPath) != null }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (fileExists) 1f else 0.55f)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isGradientDark && isDarkTheme) {
                GradientDarkColors.SurfaceVariant
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Thumbnail
            AsyncImage(
                model = downloadInfo.thumbnailUrl,
                contentDescription = null,
                modifier = Modifier
                    .size(60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentScale = ContentScale.Crop
            )
            
            // Content
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = downloadInfo.videoTitle,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (fileExists) {
                        Text(
                            text = stringResource(R.string.completed),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isGradientDark && isDarkTheme) {
                                Color(0xFF4ADE80)
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = "100%",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.BrokenImage,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = stringResource(R.string.file_unavailable),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            
            // More button with dropdown menu
            Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                IconButton(onClick = { showMenu = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = stringResource(R.string.show_more_actions),
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
                
                DropdownMenu(
                    expanded = showMenu,
                    onDismissRequest = { showMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.details)) },
                        onClick = {
                            onShowDetails()
                            showMenu = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.share)) },
                        onClick = {
                            onShare()
                            showMenu = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.copy_link)) },
                        onClick = {
                            onCopyLink()
                            showMenu = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.hide)) },
                        onClick = {
                            onHide()
                            showMenu = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete)) },
                        onClick = {
                            onDelete()
                            showMenu = false
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveDownloadCard(
    task: Task,
    state: Task.State,
    onAction: (UiAction) -> Unit,
    modifier: Modifier = Modifier,
    showThumbnail: Boolean = true,
) {
    val isDarkTheme = LocalDarkTheme.current.isDarkTheme()
    val isGradientDark = LocalGradientDarkMode.current
    var showMenu by remember { mutableStateOf(false) }
    
    val downloadState = state.downloadState
    val progress = when (downloadState) {
        is Task.DownloadState.Running -> downloadState.progress
        is Task.DownloadState.Paused -> downloadState.progress ?: -1f
        is Task.DownloadState.Canceled -> downloadState.progress ?: -1f
        else -> 0f
    }
    
    // Nothing starts without the right network, and "Queue" alone would not say why.
    val isWaiting =
        downloadState == Task.DownloadState.Idle || downloadState == Task.DownloadState.ReadyWithInfo
    val isNetworkMissing by
        produceState(initialValue = false, isWaiting) {
            while (isWaiting) {
                value =
                    withContext(Dispatchers.IO) { !PreferenceUtil.isNetworkAvailableForDownload() }
                delay(3_000)
            }
            value = false
        }
    val isPausedByNetwork =
        (downloadState as? Task.DownloadState.Paused)?.reason == Task.PauseReason.Network

    val statusText = when {
        isNetworkMissing || isPausedByNetwork ->
            stringResource(
                if (NETWORK_TYPE_RESTRICTION.getInt() == NETWORK_WIFI_ONLY)
                    R.string.status_waiting_for_wifi
                else R.string.status_waiting_for_network
            )
        downloadState is Task.DownloadState.Running ->
            stringResource(downloadState.stage.textId) +
                downloadState.attempt?.let { " ($it)" }.orEmpty()
        downloadState is Task.DownloadState.Paused -> stringResource(R.string.status_paused)
        downloadState is Task.DownloadState.Canceled -> stringResource(R.string.status_canceled)
        downloadState is Task.DownloadState.Error -> stringResource(R.string.download_error)
        downloadState is Task.DownloadState.Completed -> stringResource(R.string.completed)
        downloadState is Task.DownloadState.FetchingInfo -> stringResource(R.string.fetching_info)
        // Waiting for a download slot to open.
        else -> stringResource(R.string.queue_status)
    }

    val percentText = when (downloadState) {
        is Task.DownloadState.Running,
        is Task.DownloadState.Paused -> "${(progress * 100).toInt()}%".takeIf { progress >= 0 }
        is Task.DownloadState.Completed -> "100%"
        else -> null
    }

    // Darker on a light card, where bright yellow or green cannot be read.
    val pausedColor = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFF92400E)
    val failedColor = if (isDarkTheme) Color(0xFFF87171) else Color(0xFFB91C1C)
    val finishedColor = if (isDarkTheme) Color(0xFF4ADE80) else Color(0xFF166534)
    val statusColor = when (downloadState) {
        is Task.DownloadState.Running -> if (isGradientDark && isDarkTheme) {
            GradientDarkColors.GradientPrimaryStart
        } else {
            MaterialTheme.colorScheme.primary
        }
        is Task.DownloadState.Paused -> pausedColor
        is Task.DownloadState.Canceled -> failedColor
        is Task.DownloadState.Error -> failedColor
        is Task.DownloadState.Completed -> finishedColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    // "252 of 560 MB", and below it "8.2 MB/s · 01:20 left".
    val detail = (downloadState as? Task.DownloadState.Running)?.detail
    val context = LocalContext.current
    val amountText =
        detail?.total?.let {
            stringResource(
                R.string.amount_of_total,
                shortSizeText(context, detail.done ?: 0),
                (if (detail.isTotalEstimate) "~" else "") + shortSizeText(context, it),
            )
        } ?: detail?.recordedBytes?.let { shortSizeText(context, it) }
    val speedEtaText =
        listOfNotNull(
                detail?.speed?.takeIf { it > 0 }?.let { shortSizeText(context, it) + "/s" },
                detail?.secondsLeft?.takeIf { it > 0 }?.let {
                    stringResource(R.string.time_left, it.toDurationText())
                },
                detail?.recordedSeconds?.toDurationText(),
            )
            .joinToString(separator = "  •  ")
            .ifEmpty { null }

    val errorMessage = (downloadState as? Task.DownloadState.Error)?.throwable?.message
    val isWorking =
        downloadState is Task.DownloadState.Running || downloadState is Task.DownloadState.FetchingInfo
    val proxyFlag =
        // The way can change while the link is read.
        remember(isWorking, downloadState) {
            if (isWorking) CountryAccess.proxyFor(task.url)?.flag else null
        }
    val need = remember(errorMessage) { SiteAccess.needOf(errorMessage, task.url) }
    val errorText =
        when (need) {
            SiteAccess.Need.VideoPassword -> R.string.needs_video_password to R.string.needs_input_hint
            SiteAccess.Need.Login -> R.string.needs_login to R.string.needs_input_hint
            SiteAccess.Need.OtherCountry ->
                R.string.needs_other_country to R.string.needs_other_country_hint
            SiteAccess.Need.WorkingProxy ->
                R.string.needs_working_proxy to R.string.needs_working_proxy_hint
            SiteAccess.Need.OtherProxy -> R.string.needs_other_proxy to R.string.needs_other_proxy_desc
            null -> null
        }?.let { (what, hint) -> stringResource(what) + ". " + stringResource(hint) }
            ?: remember(errorMessage) { errorSummary(errorMessage) }
    // A live stream cannot be paused, only ended.
    val isRecording = (downloadState as? Task.DownloadState.Running)?.stage == Stage.Live
    val pauseIcon = if (isRecording) Icons.Outlined.Stop else Icons.Outlined.Pause
    val pauseText = stringResource(if (isRecording) R.string.stop_and_save else R.string.pause)
    
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isGradientDark && isDarkTheme) {
                GradientDarkColors.SurfaceVariant
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Thumbnail
                // Page thumbnail (set when the download starts) before the site info arrives.
                (state.viewState.thumbnailUrl?.takeIf { it.isNotBlank() } ?: state.videoInfo?.thumbnail)?.takeIf { showThumbnail }?.let { thumbnailUrl ->
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentScale = ContentScale.Crop
                    )
                } ?: Box(
                    modifier = Modifier
                        .size(60.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VideoLibrary,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                
                // Content
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 12.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = state.viewState.title,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    Row {
                        Text(
                            // "Downloading video 45%", but "Downloading video…" without a number.
                            text = if (percentText != null) statusText.trimEnd('…', '.') else statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            autoSize = TextAutoSize.StepBased(10.sp, 12.sp, 0.5.sp),
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        // Never cut off or wrapped, however long the text before it is.
                        if (percentText != null) {
                            Text(
                                text = " $percentText",
                                style = MaterialTheme.typography.bodySmall,
                                color = statusColor,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                        // The country whose proxy is used.
                        proxyFlag?.let {
                            Text(text = "  $it", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                    }

                    if (errorText != null) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (amountText != null) {
                        Text(
                            text = amountText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Speed + ETA line — only shown during active download
                    if (speedEtaText != null) {
                        Text(
                            text = speedEtaText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                
                if (need?.isAboutProxy == true) {
                    IconButton(
                        onClick = { onAction(UiAction.ChooseProxy) },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Public,
                            contentDescription = stringResource(R.string.proxy_choose),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Pause/Resume action button
                if (downloadState is Task.DownloadState.Running) {
                    IconButton(
                        onClick = { onAction(UiAction.Pause) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = pauseIcon,
                            contentDescription = pauseText,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                
                if (downloadState is Task.DownloadState.Paused) {
                    IconButton(
                        onClick = { onAction(UiAction.Resume) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PlayArrow,
                            contentDescription = stringResource(R.string.resume),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                
                // More button with dropdown menu
                Box(modifier = Modifier.wrapContentSize(Alignment.TopEnd)) {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = stringResource(R.string.show_more_actions),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        val downloadState = state.downloadState
                        
                        // Pause option for running downloads
                        if (downloadState is Task.DownloadState.Running) {
                            DropdownMenuItem(
                                text = { Text(pauseText) },
                                onClick = {
                                    onAction(UiAction.Pause)
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = pauseIcon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            )
                        }
                        
                        // Resume option for paused downloads
                        if (downloadState is Task.DownloadState.Paused) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.resume)) },
                                onClick = {
                                    onAction(UiAction.Resume)
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            )
                        }
                        
                        // Retry option for canceled or failed downloads
                        if (downloadState is Task.DownloadState.Canceled || downloadState is Task.DownloadState.Error) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.retry)) },
                                onClick = {
                                    onAction(UiAction.Retry)
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            )
                        }
                        
                        if (downloadState is Task.DownloadState.Error) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.copy_error_report)) },
                                onClick = {
                                    onAction(UiAction.CopyErrorReport(downloadState.throwable))
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            )
                        }
                        
                        // Cancel option for running/fetching/paused/queued downloads.
                        // Idle and ReadyWithInfo are queued states — DownloaderV2.cancelImpl()
                        // handles them correctly but the UI must expose the action.
                        if (downloadState is Task.DownloadState.Running ||
                            downloadState is Task.DownloadState.FetchingInfo ||
                            downloadState is Task.DownloadState.Paused ||
                            downloadState == Task.DownloadState.Idle ||
                            downloadState == Task.DownloadState.ReadyWithInfo) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.cancel)) },
                                onClick = {
                                    onAction(UiAction.Cancel)
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Cancel,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            )
                        }
                        
                        // Copy link option
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.copy_link)) },
                            onClick = {
                                onAction(UiAction.CopyVideoURL)
                                showMenu = false
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        )
                        
                        // Details option (only for completed downloads)
                        if (downloadState is Task.DownloadState.Completed) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.details)) },
                                onClick = {
                                    onAction(UiAction.ShowDetails)
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            )
                        }
                        
                        // Delete option
                        if (downloadState is Task.DownloadState.Completed || downloadState is Task.DownloadState.Error || downloadState is Task.DownloadState.Canceled) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete)) },
                                onClick = {
                                    onAction(UiAction.Delete)
                                    showMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Delete,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            )
                        }
                    }
                }
            }
            
            // Progress bar for active and paused downloads
            if (downloadState is Task.DownloadState.Running || downloadState is Task.DownloadState.Paused) {
                val barColor = when (downloadState) {
                    is Task.DownloadState.Paused -> pausedColor
                    else -> if (isGradientDark && isDarkTheme) GradientDarkColors.GradientPrimaryStart
                            else MaterialTheme.colorScheme.primary
                }
                // The card has the colour of a normal track, which would be invisible.
                val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                if (progress >= 0 || downloadState is Task.DownloadState.Paused) {
                    LinearProgressIndicator(
                        progress = { progress.coerceAtLeast(0f) },
                        modifier = Modifier.fillMaxWidth(),
                        color = barColor,
                        trackColor = trackColor,
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = barColor,
                        trackColor = trackColor,
                    )
                }
            }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadDetailsDialog(
    task: Task,
    state: Task.State,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showFilePathDialog by remember { mutableStateOf(false) }
    
    BackHandler {
        onDismiss()
    }
    
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp)
        ) {
            // Header with gradient background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
                    .padding(24.dp)
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.download_details),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = state.viewState.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            
            // Thumbnail Card
            state.videoInfo?.thumbnail?.let { thumbnailUrl ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentScale = ContentScale.Crop
                    )
                }
            }
            
            // Media Information Section
            Text(
                text = stringResource(R.string.media_info),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                color = MaterialTheme.colorScheme.primary
            )
            
            // Grid Layout for Details
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Row 1: File Format and File Size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // The file that is there, not one of the parts it was made of.
                    val fileExtension =
                        (state.downloadState as? Task.DownloadState.Completed)
                            ?.filePath
                            ?.substringAfterLast('.', "")
                            ?.takeIf { it.length in 2..4 }
                    (fileExtension ?: state.viewState.videoFormats?.firstOrNull()?.ext)?.let { ext ->
                        if (ext.isNotBlank()) {
                            DetailCard(
                                icon = Icons.Outlined.VideoFile,
                                label = stringResource(R.string.file_format),
                                value = ext.uppercase(),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    
                    val fileSize = state.viewState.fileSizeApprox
                    // For a part of the video, the size of the whole video is wrong.
                    if (fileSize > 0 && task.preferences.videoClips.isEmpty()) {
                        DetailCard(
                            icon = Icons.Outlined.Storage,
                            label = stringResource(R.string.file_size),
                            value = fileSize.toFileSizeText(isEstimate = true),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                
                // Row 2: Creator and Platform
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.viewState.uploader.isNotBlank()) {
                        DetailCard(
                            icon = Icons.Outlined.Person,
                            label = stringResource(R.string.video_creator_label),
                            value = state.viewState.uploader,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    if (state.viewState.extractorKey.isNotBlank()) {
                        DetailCard(
                            icon = Icons.Outlined.Language,
                            label = stringResource(R.string.platform),
                            value = state.viewState.extractorKey,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                
                // Row 3: File Path and Download Date
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.downloadState is Task.DownloadState.Completed) {
                        state.downloadState.filePath?.let { path ->
                            DetailCard(
                                icon = Icons.Outlined.Folder,
                                label = stringResource(R.string.file_path),
                                value = path,
                                modifier = Modifier.weight(1f),
                                onClick = { showFilePathDialog = true }
                            )
                        }
                    }
                    
                    DetailCard(
                        icon = Icons.Outlined.CalendarToday,
                        label = stringResource(R.string.download_date),
                        value = java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
                            .format(java.util.Date(task.timeCreated)),
                        modifier = Modifier.weight(1f)
                    )
                }
                
                // Source URL Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            clipboardManager.setText(AnnotatedString(state.viewState.url))
                            context.makeToast(R.string.link_copied)
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.source_url),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        SelectionContainer {
                            Text(
                                text = state.viewState.url,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
    
    // File Path Dialog
    if (showFilePathDialog && state.downloadState is Task.DownloadState.Completed) {
        state.downloadState.filePath?.let { path ->
            AlertDialog(
                onDismissRequest = { showFilePathDialog = false },
                title = {
                    Text(
                        text = stringResource(R.string.file_path),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    SelectionContainer {
                        Text(
                            text = path,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showFilePathDialog = false }) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            )
        }
    }
}

/**
 * Spotify-style swipeable download-details sheet. Wraps a [HorizontalPager] over
 * [downloadInfoList] so the user can swipe left/right to move between the details of
 * adjacent recent-download cards without closing and reopening the sheet. When the list
 * has only one item, the pager still mounts but swiping is disabled (no-op, no crash).
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun RecentDownloadDetailsDialog(
    downloadInfoList: List<DownloadedVideoInfo>,
    initialIndex: Int,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val safeInitialIndex = initialIndex.coerceIn(0, (downloadInfoList.size - 1).coerceAtLeast(0))
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        initialPage = safeInitialIndex
    ) { downloadInfoList.size }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current

    // BUG FIX — continuous up/down flicker after releasing a swipe-up gesture:
    //
    // The sheet's own drag-to-expand/dismiss gesture and each page's inner verticalScroll
    // both live on the same vertical axis. Once a swipe-up reaches the top/bottom of the
    // scrollable content, any velocity/delta the inner scroll can't consume is normally
    // handed UP to the ModalBottomSheet's drag handler (that's how nested scroll works by
    // default: children consume first, parents get the "pre" pass and any leftovers).
    // Because the sheet height is a fixed 85% of the screen, its resting/expanded anchor sits
    // very close to the content's natural bounds on most devices — so that tiny leftover
    // delta/velocity is just enough to nudge the sheet, which nudges the scroll state back,
    // which nudges the sheet again... an unstable feedback loop that never settles. That is
    // the repeating up/down flicker: it does not stop on its own once triggered by a
    // swipe-and-release.
    //
    // Fix: swallow all scroll deltas AND fling velocity in a NestedScrollConnection placed
    // between the pager/content and the ModalBottomSheet, so nothing above this point ever
    // sees "leftover" scroll to react to. The sheet still drags normally from its own drag
    // handle / empty areas — this only isolates the content's internal scrolling.
    val swallowNestedScroll = remember {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset = available

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity =
                available
        }
    }

    BackHandler {
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(swallowNestedScroll),
        ) {
            // Page indicator dots — only shown when there's more than one item to swipe between.
            if (downloadInfoList.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    repeat(downloadInfoList.size) { dotIndex ->
                        val isSelected = dotIndex == pagerState.currentPage
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .size(if (isSelected) 8.dp else 6.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                )
                        )
                    }
                }
            }

            // IMPORTANT: use a FIXED height here (not heightIn(max=...)). Each page's intrinsic
            // content height differs (some items have extra detail rows, longer URLs, etc.).
            // With only a max-height constraint, HorizontalPager re-measures its own height to
            // match whichever page is being settled on during a drag, and that continuous
            // height renegotiation while the inner verticalScroll is also tracking its own
            // bounds is what produced the up/down flicker when scrolling a page to its end.
            // Giving every page the exact same fixed height removes that feedback loop entirely.
            val pagerHeight = (configuration.screenHeightDp * 0.85f).dp
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(pagerHeight),
                // Disable swipe gestures entirely when there's nothing to swipe to — keeps a
                // single-item list on its one and only details page with no dead gesture area.
                userScrollEnabled = downloadInfoList.size > 1,
                // Stay on the same video when a finished download shifts the list.
                key = { downloadInfoList[it].id },
            ) { page ->
                RecentDownloadDetailsContent(
                    downloadInfo = downloadInfoList[page],
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun RecentDownloadDetailsContent(
    downloadInfo: DownloadedVideoInfo,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var showFilePathDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp)
    ) {
            // Header with gradient background
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
                    .padding(24.dp)
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.download_details),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = downloadInfo.videoTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
            
            // Thumbnail Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                AsyncImage(
                    model = downloadInfo.thumbnailUrl,
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentScale = ContentScale.Crop
                )
            }
            
            // Media Information Section
            Text(
                text = stringResource(R.string.media_info),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                color = MaterialTheme.colorScheme.primary
            )
            
            // Grid Layout for Details
            val fileFacts = produceState<FileFacts?>(initialValue = null, key1 = downloadInfo.videoPath) {
                value = withContext(Dispatchers.IO) { readFileFacts(context, downloadInfo.videoPath) }
            }.value
            val fileExtension = downloadInfo.videoPath.substringAfterLast(".", "")
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Row 1: File Format and File Size
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (fileExtension.isNotEmpty()) {
                        DetailCard(
                            icon = Icons.Outlined.VideoFile,
                            label = stringResource(R.string.file_format),
                            value = fileExtension.uppercase(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    if (fileFacts != null) {
                        DetailCard(
                            icon = Icons.Outlined.Storage,
                            label = stringResource(R.string.file_size),
                            value = fileFacts.sizeBytes.toFileSizeText(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                
                // Row 2: Resolution and Platform
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Extract resolution from video file.
                    // Uses produceState + Dispatchers.IO so the blocking MediaMetadataRetriever
                    // call never runs on the main thread (avoids ANR / frame drops on large
                    // files or slow storage). try/finally guarantees release() even if
                    // setDataSource() throws (minSdk=24, AutoCloseable added in API 29).
                    val resolution by produceState(initialValue = "N/A", key1 = downloadInfo.videoPath) {
                        value = withContext(Dispatchers.IO) {
                            val retriever = android.media.MediaMetadataRetriever()
                            try {
                                val path = downloadInfo.videoPath
                                if (path.startsWith("content://")) {
                                    retriever.setDataSource(context, Uri.parse(path))
                                } else {
                                    retriever.setDataSource(path)
                                }
                                val width = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                                val height = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                                if (width != null && height != null) "${width}x${height}" else "N/A"
                            } catch (e: Exception) {
                                "N/A"
                            } finally {
                                retriever.release()
                            }
                        }
                    }
                    
                    if (resolution != "N/A") {
                        DetailCard(
                            icon = Icons.Outlined.HighQuality,
                            label = stringResource(R.string.resolution),
                            value = resolution,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    
                    DetailCard(
                        icon = Icons.Outlined.Language,
                        label = stringResource(R.string.platform),
                        value = downloadInfo.extractor,
                        modifier = Modifier.weight(1f)
                    )
                }
                
                // Row 3: File Path and Download Date
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DetailCard(
                        icon = Icons.Outlined.Folder,
                        label = stringResource(R.string.file_path),
                        value = downloadInfo.videoPath,
                        modifier = Modifier.weight(1f),
                        onClick = { showFilePathDialog = true }
                    )
                    
                    val downloadDate = if (fileFacts != null) {
                        java.text.SimpleDateFormat("MMM dd, yyyy", java.util.Locale.getDefault())
                            .format(java.util.Date(fileFacts.lastModified))
                    } else {
                        "N/A"
                    }
                    DetailCard(
                        icon = Icons.Outlined.CalendarToday,
                        label = stringResource(R.string.download_date),
                        value = downloadDate,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Row 4: Download Time and Average Speed
                if (downloadInfo.downloadTimeMillis > 0L || downloadInfo.averageSpeedBytesPerSec > 0L) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (downloadInfo.downloadTimeMillis > 0L) {
                            DetailCard(
                                icon = Icons.Outlined.Timer,
                                label = stringResource(R.string.download_time),
                                value = formatDownloadTime(downloadInfo.downloadTimeMillis),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (downloadInfo.averageSpeedBytesPerSec > 0L) {
                            DetailCard(
                                icon = Icons.Outlined.Speed,
                                label = stringResource(R.string.average_speed),
                                value = formatAverageSpeed(downloadInfo.averageSpeedBytesPerSec),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Source URL Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            clipboardManager.setText(AnnotatedString(downloadInfo.videoUrl))
                            context.makeToast(R.string.link_copied)
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(R.string.source_url),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        SelectionContainer {
                            Text(
                                text = downloadInfo.videoUrl,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
    }

    // File Path Dialog
    if (showFilePathDialog) {
        AlertDialog(
            onDismissRequest = { showFilePathDialog = false },
            title = {
                Text(
                    text = stringResource(R.string.file_path),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                SelectionContainer {
                    Text(
                        text = downloadInfo.videoPath,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFilePathDialog = false }) {
                    Text(stringResource(android.R.string.ok))
                }
            }
        )
    }
}

private fun formatDownloadTime(millis: Long): String {
    val totalSeconds = millis / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        hours > 0 -> "${hours}h ${minutes}m ${seconds}s"
        minutes > 0 -> "${minutes}m ${seconds}s"
        else -> "${seconds}s"
    }
}

private fun formatAverageSpeed(bytesPerSec: Long): String {
    val mb = 1024L * 1024L
    val kb = 1024L
    return when {
        bytesPerSec >= mb -> "%.1f MB/s".format(bytesPerSec.toDouble() / mb)
        bytesPerSec >= kb -> "${bytesPerSec / kb} KB/s"
        else -> "$bytesPerSec B/s"
    }
}

@Composable
private fun DetailCard(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.then(
            if (onClick != null) {
                Modifier.clickable { onClick() }
            } else Modifier
        ),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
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

/**
 * Animated glowing "+" text with continuously cycling gradient colors
 * and a pulsing glow effect that matches the app theme.
 */
@Composable
fun AnimatedGlowingPlus() {
    val infiniteTransition = rememberInfiniteTransition(label = "plusGlow")

    // Animate the gradient offset to make colors flow continuously
    val gradientShift = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1500f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gradientShift"
    )

    // Animate glow intensity (pulsing alpha for the shadow)
    val glowAlpha = infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    val gradientColors = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.primary,
    )

    val glowColor = MaterialTheme.colorScheme.primary
    val style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold)
    val textMeasurer = rememberTextMeasurer()
    val plus = remember(textMeasurer, style) { textMeasurer.measure("+", style) }
    val size = with(LocalDensity.current) { DpSize(plus.size.width.toDp(), plus.size.height.toDp()) }

    // Drawn by hand so the animation values are read while drawing. As parameters of Text they
    // would recompose and lay out this part of Home on every frame.
    Spacer(
        modifier = Modifier
            .size(size)
            .semantics { contentDescription = "+" }
            .drawBehind {
                val shift = gradientShift.value
                val glow = glowAlpha.value
                drawText(
                    textLayoutResult = plus,
                    brush = Brush.linearGradient(
                        colors = gradientColors,
                        start = Offset(shift, 0f),
                        end = Offset(shift + 500f, 500f),
                        tileMode = TileMode.Mirror
                    ),
                    shadow = Shadow(
                        color = glowColor.copy(alpha = glow * 0.6f),
                        offset = Offset.Zero,
                        blurRadius = 16f * glow
                    )
                )
            }
    )
}

/**
 * Quick-access row for the 4 More Tools (Batch URL Import, Thumbnail Download, Video Info
 * Download, Comment Download), placed between the "Seal+" branding and the URL input field.
 *
 * Icon-only by design — no labels/section header — so it reads as a native strip of shortcuts
 * baked into the home screen rather than a bolted-on section. Colors reuse the same
 * primary/secondary/tertiary role-color language already used for icons in the nav drawer and
 * the More Tools page ([ThemedIconColors]), so the row feels like part of the existing UI
 * instead of a new visual style.
 */
private data class QuickTool(
    val icon: ImageVector,
    val labelRes: Int,
    val tint: @Composable () -> Color,
    val onClick: () -> Unit,
)

@Composable
private fun QuickToolsRow(
    onThumbnailDownload: () -> Unit,
    onVideoInfoDownload: () -> Unit,
    onCommentDownload: () -> Unit,
    onBatchUrlImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tools = remember(
        onBatchUrlImport,
        onThumbnailDownload,
        onVideoInfoDownload,
        onCommentDownload,
    ) {
        listOf(
            QuickTool(
                icon = Icons.Outlined.PlaylistAdd,
                labelRes = R.string.batch_url_import,
                tint = { ThemedIconColors.primary },
                onClick = onBatchUrlImport,
            ),
            QuickTool(
                icon = Icons.Outlined.Image,
                labelRes = R.string.thumbnail_download,
                tint = { ThemedIconColors.secondary },
                onClick = onThumbnailDownload,
            ),
            QuickTool(
                icon = Icons.Outlined.Description,
                labelRes = R.string.video_info_download,
                tint = { ThemedIconColors.tertiary },
                onClick = onVideoInfoDownload,
            ),
            QuickTool(
                icon = Icons.Outlined.Chat,
                labelRes = R.string.comment_download,
                tint = { ThemedIconColors.primary },
                onClick = onCommentDownload,
            ),
        )
    }

    // Gentle entrance animation (fade + rise), matching the staggered-card language used
    // elsewhere in the app (e.g. MoreToolsPage's ToolCard) instead of appearing abruptly.
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        tools.forEachIndexed { index, tool ->
            QuickToolIcon(
                tool = tool,
                visible = visible,
                animationDelayMs = index * 60,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickToolIcon(
    tool: QuickTool,
    visible: Boolean,
    animationDelayMs: Int,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(
            durationMillis = 380,
            delayMillis = animationDelayMs,
            easing = FastOutSlowInEasing,
        ),
        label = "quickTool_alpha",
    )
    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 12.dp,
        animationSpec = tween(
            durationMillis = 380,
            delayMillis = animationDelayMs,
            easing = FastOutSlowInEasing,
        ),
        label = "quickTool_offset",
    )
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "quickTool_scale",
    )

    val tint = tool.tint()

    Box(
        modifier = Modifier
            .graphicsLayer(alpha = alpha)
            .offset(y = offsetY)
            .scale(scale)
            // Sized to match the same icon-badge scale used for icons in the nav drawer /
            // More Tools page (44dp container / 22dp glyph) instead of the earlier oversized
            // 56dp/26dp, so this row reads proportionate on every screen size from small
            // phones to tablets rather than dominating the space between the title and search
            // bar.
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(tint.copy(alpha = 0.12f))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    view.slightHapticFeedback()
                    tool.onClick()
                },
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = tool.icon,
            contentDescription = stringResource(tool.labelRes),
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
    }
}
