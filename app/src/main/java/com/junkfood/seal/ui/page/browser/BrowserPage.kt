@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.junkfood.seal.ui.page.browser

import android.webkit.CookieManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.ui.common.LocalWindowWidthState
import com.junkfood.seal.ui.component.MessageBarHost
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.page.proxy.ProxyPickerDialog
import com.junkfood.seal.util.LocalNetwork
import com.junkfood.seal.util.ProxySwitch
import com.junkfood.seal.util.makeToast
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

internal const val HOME_URL = "https://www.google.com"
private const val SEARCH_URL = "https://www.google.com/search?q="

/** What is shown on top of the page. Only one of them is open at a time. */
private sealed interface Overlay {
    data object Downloads : Overlay

    data object Tabs : Overlay

    data object CloseAllTabs : Overlay

    data object SavedPages : Overlay

    data object ClearData : Overlay

    data object ChooseProxy : Overlay

    data class LongPress(val target: LongPressTarget) : Overlay

    data class Popup(val popup: BrowserTab, val url: String) : Overlay

    /** @property file when the page offers it as a file of its own */
    data class ConfirmMedia(val media: SniffedMedia, val file: FileToDownload? = null) : Overlay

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
 *
 * With [signInUrl], the browser is only open to sign in to that site, for its cookies. The user
 * says with "Done" that this is finished, see [onSignedIn].
 */
@Composable
fun BrowserPage(
    onNavigateBack: () -> Unit,
    onGoHome: () -> Unit = onNavigateBack,
    onDownloadPage: (String) -> Unit,
    signInUrl: String? = null,
    onSignedIn: () -> Unit = {},
) {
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
    // A page must not cover a sheet that the user is looking at.
    val prompts = rememberPagePrompts(isBusy = { overlay != null })

    val host = remember {
        object : BrowserHost, PagePrompts by prompts {
            override fun openTab(tab: BrowserTab) = BrowserSession.open(tab)

            override fun closeTab(tab: BrowserTab) = BrowserSession.close(tab)

            override fun askForPopup(popup: BrowserTab, url: String) {
                // Ads must not cover a sheet that the user is looking at.
                if (overlay == null) overlay = Overlay.Popup(popup, url) else popup.unload()
            }

            override fun offerProxy(tab: BrowserTab) {
                if (tab !== BrowserSession.current || !BrowserProxy.isSupported) return
                val isOn = ProxySwitch.active != null
                // Perhaps it is the proxy that does not answer. The page opens again with another one.
                if (isOn) ProxySwitch.check()
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result =
                        snackbar.showSnackbar(
                            message = context.getString(R.string.browser_site_blocked),
                            actionLabel =
                                context.getString(
                                    if (isOn) R.string.proxy_choose else R.string.browser_use_proxy
                                ),
                            duration = SnackbarDuration.Long,
                        )
                    if (result == SnackbarResult.ActionPerformed && overlay == null)
                        overlay = Overlay.ChooseProxy
                }
            }

            override fun askForHomeNetwork(tab: BrowserTab, url: String) {
                LocalNetwork.askAgain()
                scope.launch {
                    if (LocalNetwork.ask()) tab.webView?.loadUrl(url)
                    else context.makeToast(R.string.needs_home_network)
                }
            }

            override fun showLongPress(target: LongPressTarget) {
                overlay = Overlay.LongPress(target)
            }

            override fun offerFile(file: FileToDownload) {
                // A page must not change a question just before the user answers it.
                if (overlay != null || prompts.question != null) return
                overlay = file.asMedia()?.let { Overlay.ConfirmMedia(it, file) } ?: Overlay.ConfirmFile(file)
            }
        }
    }

    val proxy by ProxySwitch.activeFlow.collectAsStateWithLifecycle(ProxySwitch.active)
    // No page is loaded before the proxy is set. The first one would see the address of the user.
    var isReady by remember { mutableStateOf(false) }
    LaunchedEffect(proxy?.address) {
        if (proxy != null && !BrowserProxy.isSupported) context.makeToast(R.string.browser_no_proxy)
        BrowserProxy.use(proxy)
        if (isReady) BrowserSession.current?.openAgain() else isReady = true
    }
    val signInTab = remember {
        signInUrl?.let {
            // Douyin's login page sends mobile browsers straight to the download page of its app
            // (issue #27).
            BrowserTab(toLoadableUrl(it), isDesktop = it.contains("douyin.com", ignoreCase = true))
                .apply { isTemporary = true }
        }
    }
    remember {
        if (signInTab != null) BrowserSession.open(signInTab)
        else if (BrowserSession.current == null) BrowserSession.open(BrowserTab(HOME_URL))
    }
    val tab = BrowserSession.current ?: return
    LaunchedEffect(tab, isReady) {
        editedAddress = null
        isFinding = false
        if (isReady) tab.load(context, host)
    }

    // A page that nobody sees must not keep the phone awake.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        BrowserSession.current?.webView?.onPause()
        if (overlay !is Overlay.Popup) BrowserSession.undecidedPopup = null
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { BrowserSession.current?.webView?.onResume() }
    DisposableEffect(Unit) {
        onDispose {
            prompts.hideFullscreen()
            CookieManager.getInstance().flush()
            if (signInTab != null) BrowserSession.closeWithPopups(signInTab)
            BrowserSession.leave()
            BrowserStore.saveTabs(BrowserSession.savedTabs)
        }
    }
    // Android can end the app at any moment.
    LaunchedEffect(Unit) {
        snapshotFlow { BrowserSession.savedTabs }.collectLatest { tabs ->
            delay(1_000)
            withContext(Dispatchers.IO) { BrowserStore.saveTabs(tabs) }
        }
    }

    fun stopFinding() {
        isFinding = false
        tab.webView?.clearMatches()
    }

    val hasOpener = tab.opener != null && tab.opener in BrowserSession.tabs
    BackHandler(enabled = prompts.isFullscreen || isFinding || tab.canGoBack || hasOpener) {
        when {
            prompts.isFullscreen -> prompts.hideFullscreen()
            isFinding -> stopFinding()
            else -> BrowserSession.goBack()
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

    fun downloadThisPage() {
        onDownloadPage(tab.pageUrl)
    }

    /** Goes to Home, where the download is shown. The page stays open in its tab. */
    fun showStarted() {
        overlay = null
        context.makeToast(R.string.browser_download_started)
        // Who has not signed in yet is not finished here.
        if (signInTab != null) return
        BrowserSession.stayHere()
        onGoHome()
    }

    LaunchedEffect(tab.pageUrl) { MediaSniffer.shownPage = tab.pageUrl }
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
                badge = remember(onThisPage) { onThisPage.inOrder().main.size },
                leadsToDownload = true,
                onClick = {
                    tab.lookForMedia()
                    overlay = Overlay.Downloads
                },
            ),
        )

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { MessageBarHost(snackbar) },
        topBar = {
            // Scaffold does not pad the top bar for the status bar, so the address bar does it here.
            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                AddressBar(
                    value = editedAddress ?: tab.url,
                    loading = tab.progress < 100,
                    onValueChange = { editedAddress = it },
                    onFocusChanged = { if (!it) editedAddress = null },
                    onGo = { navigateTo(editedAddress ?: tab.url) },
                    // The tabs stay as they are.
                    onExit = {
                        BrowserSession.stayHere()
                        onGoHome()
                    },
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
                            onChooseProxy = { overlay = Overlay.ChooseProxy },
                            onClearData = { overlay = Overlay.ClearData },
                        )
                    },
                )
                if (signInTab != null) {
                    SignInBar(
                        onDone = {
                            onSignedIn()
                            onNavigateBack()
                        }
                    )
                }
                if (isFinding) FindBar(tab = tab, onClose = ::stopFinding)
                PageProgress(tab.progress)
            }
        },
        bottomBar = { if (compact) BrowserNavigationBar(navActions) },
    ) { inner ->
        Row(
            // The page ends above the keyboard. It would hide a password field at the bottom.
            modifier = Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner).imePadding()
        ) {
            // A small phone in landscape has no room for all of them, so "Downloads" comes first.
            if (!compact) BrowserNavigationRail(navActions.takeLast(1) + navActions.dropLast(1))
            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                TabContent(tab = tab, onReload = { tab.load(context, host) })
            }
        }
    }

    PagePromptDialogs(prompts)
    when (val shown = overlay) {
        null -> {}
        Overlay.Downloads ->
            BrowserSheet(onDismiss = { overlay = null }) {
                DetectedFilesContent(
                    onThisPage = onThisPage,
                    onOtherPages = onOtherPages,
                    pageTitle = tab.title.ifBlank { tab.url },
                    onDownloadPage =
                        ::downloadThisPage.takeIf { tab.pageUrl.startsWith("http") },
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
                    onCloseAll = { overlay = Overlay.CloseAllTabs },
                )
            }
        Overlay.CloseAllTabs ->
            SealDialog(
                onDismissRequest = { overlay = null },
                icon = Icons.Outlined.Tab,
                title = { Text(stringResource(R.string.browser_close_all_question, BrowserSession.tabs.size)) },
                confirmButton = {
                    ConfirmButton(text = stringResource(R.string.close)) {
                        overlay = null
                        BrowserSession.closeAll()
                    }
                },
                dismissButton = {
                    DismissButton(text = stringResource(R.string.cancel), onClick = { overlay = null })
                },
            )
        Overlay.SavedPages ->
            BrowserSheet(onDismiss = { overlay = null }) {
                SavedPagesContent(
                    onOpen = {
                        overlay = null
                        navigateTo(it)
                    }
                )
            }
        Overlay.ChooseProxy ->
            // The page opens again by itself.
            ProxyPickerDialog(canTurnOff = true, onDismiss = { overlay = null })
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
        is Overlay.ConfirmMedia ->
            SniffedDownloadDialog(
                media = shown.media,
                onConfirm = { name, audioOnly ->
                    if (checkNetworkForDownload(context)) {
                        if (shown.file?.isWholeMedia == true && !audioOnly) enqueueFile(downloader, shown.file, name)
                        else enqueueSniffed(downloader, shown.media, name, audioOnly)
                        showStarted()
                    }
                },
                onDismiss = { overlay = null },
            )
        is Overlay.ConfirmFile ->
            FileDownloadDialog(
                file = shown.file,
                onConfirm = { name ->
                    val address = shown.file.url
                    when {
                        address.startsWith("blob:") -> {
                            overlay = null
                            tab.saveBlob(context, shown.file, name)
                        }
                        address.startsWith("data:") -> {
                            overlay = null
                            saveDataUrl(context, shown.file, name)
                        }
                        checkNetworkForDownload(context) -> {
                            enqueueFile(downloader, shown.file, name)
                            showStarted()
                        }
                    }
                },
                onDismiss = { overlay = null },
            )
    }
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
