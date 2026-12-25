@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.junkfood.seal.ui.page.browser

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.util.makeToast
import java.net.URLEncoder
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

internal const val HOME_URL = "https://www.google.com"
private const val SEARCH_URL = "https://www.google.com/search?q="

/**
 * Shows a page's own fullscreen video (HTML5 fullscreen) inside the browser window.
 *
 * The status bar and navigation bar are NOT hidden: the video sits between them, so the clock and
 * battery stay visible while a video plays. Their icons switch to light while the black video
 * background is behind them, and are restored when fullscreen ends.
 */
private class VideoFullscreenHost(
    private val activity: Activity?,
    private val onFullscreenChanged: (Boolean) -> Unit,
) {
    private var customView: View? = null
    private var callback: WebChromeClient.CustomViewCallback? = null
    private var previousLightStatusBars: Boolean? = null

    fun show(view: View, cb: WebChromeClient.CustomViewCallback) {
        val window = activity?.window
        val decor = window?.decorView as? FrameLayout
        if (window == null || decor == null) {
            cb.onCustomViewHidden()
            return
        }
        // Only one fullscreen video at a time.
        hide()
        customView = view
        callback = cb
        view.setBackgroundColor(android.graphics.Color.BLACK)
        // Keep the video below the status bar and above the navigation bar, and out of the notch.
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars =
                insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        decor.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val controller = WindowInsetsControllerCompat(window, decor)
        previousLightStatusBars = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = false
        ViewCompat.requestApplyInsets(view)
        onFullscreenChanged(true)
    }

    fun hide() {
        val view = customView ?: return
        val window = activity?.window
        (window?.decorView as? FrameLayout)?.removeView(view)
        ViewCompat.setOnApplyWindowInsetsListener(view, null)
        if (window != null) {
            previousLightStatusBars?.let { WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = it }
        }
        previousLightStatusBars = null
        customView = null
        val done = callback
        callback = null
        onFullscreenChanged(false)
        done?.onCustomViewHidden()
    }
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

/** What is shown on top of the page. Only one of them is open at a time. */
private sealed interface Overlay {
    data object Downloads : Overlay

    data object Tabs : Overlay

    data object SavedPages : Overlay

    data object ClearData : Overlay

    data class LongPress(val target: LongPressTarget) : Overlay

    data class Popup(val popup: BrowserTab, val url: String) : Overlay

    data class OpenApp(val url: String) : Overlay

    data class ConfirmMedia(val media: SniffedMedia) : Overlay

    data class ConfirmFile(val file: FileToDownload) : Overlay
}

/**
 * In-app browser with tabs. Media that loads while a page is open is collected by [MediaSniffer]
 * and listed in the Downloads sheet. Other files that a page offers are saved as they are.
 *
 * Phones get a bottom bar; tablets and landscape get a side rail.
 *
 * [onDownloadPage] opens the download dialog of the app for a web page, which finds the videos of
 * the many sites that yt-dlp knows.
 */
@Composable
fun BrowserPage(onNavigateBack: () -> Unit, onDownloadPage: (String) -> Unit) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val downloader: DownloaderV2 = koinInject()
    val detected by MediaSniffer.items.collectAsStateWithLifecycle()
    val compact = LocalWindowWidthState.current == WindowWidthSizeClass.Compact

    var editedAddress by remember { mutableStateOf<String?>(null) }
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var isFinding by remember { mutableStateOf(false) }
    var inFullscreen by remember { mutableStateOf(false) }
    val fullscreen = remember { VideoFullscreenHost(context.findActivity()) { inFullscreen = it } }

    var filesResult by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val filePicker =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val data = result.data?.takeIf { result.resultCode == Activity.RESULT_OK }
            val files =
                data?.clipData?.let { clip -> List(clip.itemCount) { clip.getItemAt(it).uri } }
                    ?: listOfNotNull(data?.data)
            // The page can only ask again after it got an answer, also when nothing was picked.
            filesResult?.onReceiveValue(files.toTypedArray().takeIf { it.isNotEmpty() })
            filesResult = null
        }

    val host = remember {
        object : BrowserHost {
            override fun openTab(tab: BrowserTab) = BrowserSession.open(tab)

            override fun closeTab(tab: BrowserTab) = BrowserSession.close(tab)

            override fun askForPopup(popup: BrowserTab, url: String) {
                // Ads must not cover a sheet that the user is looking at.
                if (overlay == null) overlay = Overlay.Popup(popup, url) else popup.unload()
            }

            override fun askToOpenApp(url: String) {
                overlay = Overlay.OpenApp(url)
            }

            override fun showLongPress(target: LongPressTarget) {
                overlay = Overlay.LongPress(target)
            }

            override fun offerFile(file: FileToDownload) {
                // A page must not change a question just before the user answers it.
                if (overlay != null) return
                overlay =
                    when {
                        file.url.startsWith("blob:") -> {
                            context.makeToast(R.string.browser_blob_not_supported)
                            null
                        }
                        else -> file.asMedia()?.let(Overlay::ConfirmMedia) ?: Overlay.ConfirmFile(file)
                    }
            }

            override fun showFullscreen(view: View, callback: WebChromeClient.CustomViewCallback) =
                fullscreen.show(view, callback)

            override fun hideFullscreen() = fullscreen.hide()

            override fun pickFiles(
                params: WebChromeClient.FileChooserParams,
                result: ValueCallback<Array<Uri>>,
            ) {
                filesResult?.onReceiveValue(null)
                filesResult = result
                val intent =
                    params.createIntent().apply {
                        if (params.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE)
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                runCatching { filePicker.launch(intent) }
                    .onFailure {
                        filesResult = null
                        result.onReceiveValue(null)
                    }
            }
        }
    }

    remember { if (BrowserSession.current == null) BrowserSession.open(BrowserTab(HOME_URL)) }
    val tab = BrowserSession.current ?: return
    LaunchedEffect(tab) {
        editedAddress = null
        isFinding = false
        tab.load(context, host)
    }

    // A page that nobody sees must not keep the phone awake.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        BrowserSession.current?.webView?.onPause()
        if (overlay !is Overlay.Popup) BrowserSession.undecidedPopup = null
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { BrowserSession.current?.webView?.onResume() }
    DisposableEffect(Unit) {
        onDispose {
            fullscreen.hide()
            BrowserSession.unloadAll()
        }
    }

    fun stopFinding() {
        isFinding = false
        tab.webView?.clearMatches()
    }

    val canCloseTab = tab.opener != null && tab.opener in BrowserSession.tabs
    BackHandler(enabled = inFullscreen || isFinding || tab.canGoBack || canCloseTab) {
        when {
            inFullscreen -> fullscreen.hide()
            isFinding -> stopFinding()
            tab.canGoBack -> tab.webView?.goBack()
            else -> BrowserSession.close(tab)
        }
    }

    fun navigateTo(input: String) {
        val url = toLoadableUrl(input)
        tab.guessedUrl = url.takeIf { it.startsWith("https://") && !input.contains("://") }
        tab.url = url
        editedAddress = null
        focusManager.clearFocus()
        // With a hardware keyboard the focus would go straight back to the address.
        tab.webView?.requestFocus()
        keyboard?.hide()
        tab.webView?.loadUrl(url) ?: tab.load(context, host)
    }

    fun openInNewTab(url: String) {
        overlay = null
        BrowserSession.open(BrowserTab(url, opener = tab))
    }

    /** The browser stays open, so several files of a page can be downloaded one after the other. */
    fun showStarted() {
        overlay = null
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result =
                snackbar.showSnackbar(
                    message = context.getString(R.string.browser_download_started),
                    actionLabel = context.getString(R.string.browser_view),
                    // With a button it would stay forever.
                    duration = SnackbarDuration.Short,
                )
            if (result == SnackbarResult.ActionPerformed) onNavigateBack()
        }
    }

    val (onThisPage, onOtherPages) = 
        detected.partition {
            // A tapped "#chapter" is still the same page.
            it.pageUrl.substringBefore('#') == tab.pageUrl.substringBefore('#')
        }
    val navActions =
        listOf(
            BrowserNavAction(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                label = stringResource(R.string.browser_nav_back),
                enabled = tab.canGoBack,
                onClick = { tab.webView?.goBack() },
            ),
            BrowserNavAction(
                icon = Icons.AutoMirrored.Outlined.ArrowForward,
                label = stringResource(R.string.browser_nav_forward),
                enabled = tab.canGoForward,
                onClick = { tab.webView?.goForward() },
            ),
            BrowserNavAction(
                icon = Icons.Outlined.Home,
                label = stringResource(R.string.browser_nav_home),
                enabled = true,
                onClick = { navigateTo(HOME_URL) },
            ),
            BrowserNavAction(
                icon = Icons.Outlined.Tab,
                label = stringResource(R.string.browser_nav_tabs),
                enabled = true,
                badge = BrowserSession.tabs.size.takeIf { it > 1 } ?: 0,
                onClick = { overlay = Overlay.Tabs },
            ),
            BrowserNavAction(
                icon = Icons.Outlined.FileDownload,
                label = stringResource(R.string.browser_nav_downloads),
                enabled = true,
                // Small previews are not counted.
                badge = onThisPage.count { isMainMedia(it) },
                onClick = { overlay = Overlay.Downloads },
            ),
        )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            // Scaffold does not pad the top bar for the status bar, so the address bar does it here.
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                AddressBar(
                    value = editedAddress ?: tab.url,
                    loading = tab.progress < 100,
                    onValueChange = { editedAddress = it },
                    onFocusChanged = { if (!it) editedAddress = null },
                    onGo = { navigateTo(editedAddress ?: tab.url) },
                    onReloadOrStop = {
                        if (tab.progress < 100) tab.webView?.stopLoading() else tab.webView?.reload()
                    },
                    menu = { onClose ->
                        BrowserMenu(
                            tab = tab,
                            onClose = onClose,
                            onNewTab = { BrowserSession.open(BrowserTab(HOME_URL)) },
                            onSavedPages = { overlay = Overlay.SavedPages },
                            onFind = { isFinding = true },
                            onClearData = { overlay = Overlay.ClearData },
                        )
                    },
                )
                if (isFinding) FindBar(tab = tab, onClose = ::stopFinding)
                if (tab.progress < 100) {
                    LinearProgressIndicator(
                        progress = { tab.progress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        bottomBar = { if (compact) BrowserNavigationBar(navActions) },
    ) { inner ->
        Row(modifier = Modifier.fillMaxSize().padding(inner)) {
            // A small phone in landscape has no room for all of them, so "Downloads" comes first.
            if (!compact) BrowserNavigationRail(navActions.takeLast(1) + navActions.dropLast(1))
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                if (tab.hasCrashed) {
                    CrashedPage(onReload = { tab.load(context, host) })
                } else {
                    val shown = tab.webView
                    AndroidView(
                        factory = { FrameLayout(it) },
                        modifier = Modifier.fillMaxSize(),
                        update = { it.showOnly(shown) },
                        onRelease = { it.removeAllViews() },
                    )
                }
            }
        }
    }

    when (val shown = overlay) {
        null -> {}
        Overlay.Downloads ->
            BrowserSheet(onDismiss = { overlay = null }) {
                DetectedFilesContent(
                    onThisPage = onThisPage,
                    onOtherPages = onOtherPages,
                    pageTitle = tab.title.ifBlank { tab.url },
                    onDownloadPage =
                        { onDownloadPage(tab.pageUrl) }.takeIf { tab.pageUrl.startsWith("http") },
                    onOpen = { overlay = Overlay.ConfirmMedia(it) },
                    onCopyLink = {
                        clipboard.setText(AnnotatedString(it.url))
                        context.makeToast(R.string.link_copied)
                    },
                    onRemove = MediaSniffer::remove,
                    onClearAll = MediaSniffer::clear,
                    onClose = { overlay = null },
                )
            }
        Overlay.Tabs ->
            BrowserSheet(onDismiss = { overlay = null }) {
                TabsContent(
                    onNewTab = {
                        overlay = null
                        BrowserSession.open(BrowserTab(HOME_URL))
                    },
                    onShow = {
                        overlay = null
                        BrowserSession.show(it)
                    },
                )
            }
        Overlay.SavedPages ->
            BrowserSheet(onDismiss = { overlay = null }) {
                SavedPagesContent(
                    onOpen = {
                        overlay = null
                        navigateTo(it)
                    }
                )
            }
        Overlay.ClearData ->
            ClearDataDialog(onDismiss = { overlay = null }, onCleared = { tab.webView?.clearCache(true) })
        is Overlay.LongPress ->
            BrowserSheet(onDismiss = { overlay = null }) {
                val target = shown.target
                LongPressContent(
                    target = target,
                    onOpenInNewTab = ::openInNewTab,
                    onCopyLink = {
                        overlay = null
                        clipboard.setText(AnnotatedString(it))
                        context.makeToast(R.string.link_copied)
                    },
                    onDownloadLink = { link ->
                        overlay = null
                        scope.launch {
                            val file = findFileBehind(link, target.pageUrl, target.userAgent)
                            if (file != null) host.offerFile(file)
                            else if (checkNetworkForDownload(context)) {
                                startLinkDownload(downloader, target, link)
                                showStarted()
                            }
                        }
                    },
                    onDownloadImage = {
                        overlay = null
                        downloadImage(context, it, target.pageUrl, target.userAgent)
                    },
                )
            }
        is Overlay.Popup ->
            QuestionDialog(
                title = stringResource(R.string.browser_popup_title),
                text = shown.url,
                confirmText = stringResource(R.string.browser_popup_open),
                dismissText = stringResource(R.string.browser_popup_block),
                onConfirm = {
                    overlay = null
                    shown.popup.accept()
                    shown.popup.url = shown.url
                    BrowserSession.open(shown.popup)
                    shown.popup.webView?.loadUrl(shown.url)
                },
                onDismiss = {
                    overlay = null
                    shown.popup.unload()
                },
            )
        is Overlay.OpenApp ->
            QuestionDialog(
                title = stringResource(R.string.browser_open_app_title),
                text = shown.url,
                confirmText = stringResource(R.string.browser_popup_open),
                dismissText = stringResource(R.string.cancel),
                onConfirm = {
                    overlay = null
                    context.openInApp(shown.url)
                },
                onDismiss = { overlay = null },
            )
        is Overlay.ConfirmMedia ->
            SniffedDownloadDialog(
                media = shown.media,
                onConfirm = { name, audioOnly ->
                    if (checkNetworkForDownload(context)) {
                        enqueueSniffed(downloader, shown.media, name, audioOnly)
                        showStarted()
                    }
                },
                onDismiss = { overlay = null },
            )
        is Overlay.ConfirmFile ->
            FileDownloadDialog(
                file = shown.file,
                onConfirm = { name ->
                    overlay = null
                    downloadFile(context, shown.file, name)
                },
                onDismiss = { overlay = null },
            )
    }
}

@Composable
private fun QuestionDialog(
    title: String,
    text: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    SealDialog(
        onDismissRequest = onDismiss,
        confirmButton = { ConfirmButton(text = confirmText, onClick = onConfirm) },
        dismissButton = { DismissButton(text = dismissText, onClick = onDismiss) },
        title = { Text(text = title) },
        text = { Text(text = text, maxLines = 3, overflow = TextOverflow.Ellipsis) },
    )
}

private fun FrameLayout.showOnly(view: WebView?) {
    if (view != null && view.parent === this) return
    removeAllViews()
    if (view == null) return
    (view.parent as? ViewGroup)?.removeView(view)
    addView(view)
}

/** Opens a link that only another app understands. The page cannot choose a hidden part of an app. */
private fun Context.openInApp(url: String) {
    runCatching {
            val intent =
                Intent.parseUri(url, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            startActivity(intent)
        }
        .onFailure { makeToast(R.string.browser_no_app) }
}

/** Turns what the user typed into a URL. Text that is not a URL becomes a Google search. */
internal fun toLoadableUrl(input: String): String {
    val text = input.trim()
    if (text.isEmpty()) return HOME_URL
    if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(text)) return text
    val looksLikeHost =
        !text.contains(' ') && (text.contains('.') || Regex("^localhost(:\\d+)?(/|$)").containsMatchIn(text))
    return if (looksLikeHost) "https://$text"
    else SEARCH_URL + URLEncoder.encode(text, "UTF-8")
}
