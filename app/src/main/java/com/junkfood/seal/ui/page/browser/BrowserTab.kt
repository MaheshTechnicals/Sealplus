package com.junkfood.seal.ui.page.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.webkit.ScriptHandler
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.junkfood.seal.R
import com.junkfood.seal.ui.common.addMissingParts
import com.junkfood.seal.ui.common.addMissingPartsLate
import com.junkfood.seal.ui.common.identifyAsChrome
import com.junkfood.seal.ui.common.showWidePages
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.makeToast
import java.io.File

/** What the pages of a tab ask the browser screen for. All calls come on the UI thread. */
internal interface BrowserHost : PagePrompts {
    fun openTab(tab: BrowserTab)

    fun closeTab(tab: BrowserTab)

    /** [popup] wants to show [url]. It is only loaded when the user agrees. */
    fun askForPopup(popup: BrowserTab, url: String)

    fun showLongPress(target: LongPressTarget)

    /** The page of [tab] cannot be reached, or its site refuses this country. */
    fun offerProxy(tab: BrowserTab)

    fun offerFile(file: FileToDownload)

    /** Android has stopped [url], which is in the home network, because the user has not allowed it yet. */
    fun askForHomeNetwork(tab: BrowserTab, url: String)
}

internal data class LongPressTarget(
    val link: String?,
    val image: String?,
    val pageUrl: String,
    val userAgent: String,
)

/**
 * Remembers where the user was before going back several times in a row. That is how people leave
 * the browser, and they want to find the page again that they came from, not the first one.
 */
internal class WayBack<T>(private val now: () -> Long) {
    private var start: T? = null
    private var lastStepAt = 0L

    private val isGoing: Boolean
        get() = now() - lastStepAt <= PAUSE

    /** Called before each step back. */
    fun step(position: () -> T) {
        if (start == null || !isGoing) start = position()
        lastStepAt = now()
    }

    /** Where to begin the next time, or null when the user has stayed on the last page for a while. */
    fun end(): T? = start.takeIf { isGoing }.also { start = null }

    private companion object {
        /** Most pages need a moment to load again before people take the next step. */
        const val PAUSE = 8_000L
    }
}

/** The open tabs. They stay until the user closes them, also while the app is closed. */
internal object BrowserSession {
    /** Every loaded page needs a lot of memory. Older ones are loaded again when they are shown. */
    private const val MAX_LOADED_TABS = 5

    val tabs = mutableStateListOf<BrowserTab>()
    var current by mutableStateOf<BrowserTab?>(null)
        private set

    private class Place(val tab: BrowserTab, val url: String, val title: String, val state: Bundle?)

    private val wayBack = WayBack<Place>(SystemClock::elapsedRealtime)

    init {
        val saved = BrowserStore.loadTabs()
        saved.tabs.forEach { tab ->
            tabs += BrowserTab(tab.url, isDesktop = tab.isDesktop).apply { title = tab.title }
        }
        current = tabs.getOrNull(saved.shown)
    }

    /** What is worth keeping. A tab that is only open to sign in goes away by itself. */
    val savedTabs: SavedTabs
        get() {
            val kept = tabs.filterNot { it.isTemporary }
            return SavedTabs(
                tabs = kept.map { SavedTabs.Tab(it.url, it.title.take(200), it.isDesktop) },
                shown = kept.indexOf(current).coerceAtLeast(0),
            )
        }

    /** Goes back in the page, or to the tab that opened it. False if there is nothing before it. */
    fun goBack(): Boolean {
        val tab = current ?: return false
        val opener = tab.opener?.takeIf { it in tabs }
        if (!tab.canGoBack && opener == null) return false
        wayBack.step { Place(tab, tab.url, tab.title, tab.state()) }
        if (tab.canGoBack) tab.webView?.goBack() else opener?.let(::show)
        return true
    }

    /** The last pop-up that has not said yet what it wants to show. Many never do. */
    var undecidedPopup: BrowserTab? = null
        set(popup) {
            field?.takeIf { it.isUndecided && it !== popup }?.unload()
            field = popup
        }

    fun open(tab: BrowserTab) {
        if (tab !in tabs) tabs += tab
        show(tab)
    }

    /** For a link from another app: a new tab, unless the page is open already. */
    fun openLink(url: String) = open(tabs.firstOrNull { it.url == url && !it.isUndecided } ?: BrowserTab(url))

    fun show(tab: BrowserTab) {
        current?.takeIf { it !== tab }?.webView?.onPause()
        tab.lastShownAt = System.nanoTime()
        current = tab
        tab.webView?.onResume()
        tabs.filter { it.webView != null }
            .sortedByDescending { it.lastShownAt }
            .drop(MAX_LOADED_TABS)
            .forEach { it.unload() }
    }

    /** Shows the tab that opened [tab], or its neighbour. There is always one tab. */
    fun close(tab: BrowserTab) {
        if (undecidedPopup?.opener === tab) undecidedPopup = null
        val index = tabs.indexOf(tab)
        tabs -= tab
        tab.unload()
        if (tab !== current) return
        current = null
        val next = tab.opener?.takeIf { it in tabs } ?: tabs.getOrNull((index - 1).coerceAtLeast(0))
        open(next ?: BrowserTab(HOME_URL))
    }

    /** Closes [tab] and what it opened, without loading another page. */
    fun closeWithPopups(tab: BrowserTab) {
        val closed = tabs.filter { it === tab || it.opener === tab }
        closed.forEach { it.unload() }
        tabs -= closed.toSet()
        if (current in closed) current = tabs.maxByOrNull { it.lastShownAt }
    }

    /** The page that is shown now is the one to come back to. */
    fun stayHere() {
        wayBack.end()
    }

    fun closeAll() {
        undecidedPopup = null
        tabs.forEach { it.unload() }
        tabs.clear()
        current = null
        open(BrowserTab(HOME_URL))
    }

    /** Frees the memory of all pages. Their address and their Back list are kept. */
    fun leave() {
        undecidedPopup = null
        tabs.forEach { it.unload() }
        wayBack.end()?.takeIf { it.tab in tabs }?.let { place ->
            place.tab.returnTo(place.url, place.title, place.state)
            current = place.tab
        }
    }
}

@Stable
internal class BrowserTab(
    initialUrl: String,
    val opener: BrowserTab? = null,
    isDesktop: Boolean = false,
) {
    val id = nextId++

    /** What the address bar shows. */
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf("")
    var progress by mutableIntStateOf(100)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var isDesktop by mutableStateOf(isDesktop)
    var hasCrashed by mutableStateOf(false)
    var webView by mutableStateOf<WebView?>(null)
        private set

    var lastShownAt = 0L

    /** Only open to sign in to a site. */
    var isTemporary = false

    /** A pop-up that nobody has agreed to yet. It has no address when it opens. */
    var isUndecided = false

    /** An address typed without "https://". When that fails, the site may only know http. */
    var guessedUrl: String? = null

    /** Position in the WebView's Back list. */
    var historyIndex = -1

    private var savedState: Bundle? = null
    private var widePages: ScriptHandler? = null

    /** The last link to a file in memory that was tapped. */
    var namedFile: PageReport.FileName? = null

    /** Talks to the script in the page that is shown. */
    val pageScript = PageScript()

    // The WebView reads these from its own threads.
    @Volatile var pageUrl = initialUrl
    /** The page that is being requested, until it is shown. */
    @Volatile var nextUrl: String? = null
    @Volatile var pageTitle = ""
    @Volatile var pageThumbnail = ""
    @Volatile var userAgent = ""

    /** Creates the WebView and loads the page that this tab showed last. */
    fun load(context: Context, host: BrowserHost) {
        if (webView != null) return
        hasCrashed = false
        val view = createWebView(context, this, host)
        webView = view
        val state = savedState
        savedState = null
        if (state == null || view.restoreState(state) == null) view.loadUrl(url)
    }

    /** For a pop-up: the page that opened it decides what is loaded. It stays silent until then. */
    fun createEmpty(context: Context, host: BrowserHost): WebView =
        createWebView(context, this, host).also {
            it.settings.mediaPlaybackRequiresUserGesture = true
            webView = it
        }

    fun accept() {
        isUndecided = false
        webView?.settings?.mediaPlaybackRequiresUserGesture = false
    }

    fun unload() {
        val view = webView ?: return
        webView = null
        widePages = null
        if (!hasCrashed) savedState = state(view)
        (view.parent as? ViewGroup)?.removeView(view)
        view.stopLoading()
        view.destroy()
    }

    /** The Back list, with the page that is shown now. */
    fun state(view: WebView? = webView): Bundle? = view?.let { Bundle().also(it::saveState) }

    /** For a tab that is not loaded: what it shows the next time. */
    fun returnTo(url: String, title: String, state: Bundle?) {
        this.url = url
        this.title = title
        pageUrl = url
        pageTitle = title
        savedState = state
    }

    fun showDesktopSite(isDesktop: Boolean) {
        this.isDesktop = isDesktop
        val view = webView ?: return
        applySiteVersion(view)
        view.reload()
    }

    /** Asks for the mobile or the desktop version of sites, as chosen in the menu. */
    fun applySiteVersion(view: WebView) {
        userAgent = view.identifyAsChrome(isDesktop)
        widePages?.remove()
        widePages = if (isDesktop) view.showWidePages() else null
    }

    /** For the list of files, which the user has just opened. */
    fun lookForMedia() = pageScript.lookAgain()

    /** Asks for the address again that the user opened, not for the "blocked" page it led to. */
    fun openAgain() {
        val view = webView ?: return
        view.originalUrl?.let(view::loadUrl) ?: view.reload()
    }

    /** Saves a file that only exists in the memory of the page. */
    fun saveBlob(context: Context, file: FileToDownload, name: String) {
        val copy = File.createTempFile("page-", null, context.cacheDir)
        pageScript.readBlob(file.url, copy) { isComplete ->
            if (isComplete) saveContent(context, file, name) { copy.copyTo(it); copy.delete() }
            else {
                copy.delete()
                context.makeToast(R.string.browser_blob_not_supported)
            }
        }
    }

    /** The page that [request] belongs to. The WebView asks for media before it says that a new page is shown. */
    fun pageOf(request: WebResourceRequest): String {
        val next = nextUrl ?: return pageUrl
        val referer = request.requestHeaders?.get("Referer").orEmpty()
        val isFromNext = referer == next.substringBefore('#') || referer == "${PageScript.originOf(next)}/"
        return if (isFromNext) next else pageUrl
    }

    private companion object {
        var nextId = 0
    }
}

/** View.post does nothing for the WebView of a pop-up, which is not on the screen. */
private val mainThread = Handler(Looper.getMainLooper())

/** Passes a request of [tab]'s page to [MediaSniffer] when it is for a media file. */
private fun sniff(request: WebResourceRequest, tab: BrowserTab) {
    if (request.method != "GET") return
    val url = request.url.toString()
    val headers = request.requestHeaders.orEmpty()
    val kind = MediaSniffer.classify(url, headers) ?: return
    val pageUrl = tab.pageOf(request)
    MediaSniffer.offer(
        SniffedMedia(
            url = url,
            pageUrl = pageUrl,
            pageUserAgent = tab.userAgent,
            kind = kind,
            referer = headers["Referer"] ?: PageScript.refererFor(pageUrl, url),
            origin = headers["Origin"].orEmpty(),
            pageTitle = if (pageUrl == tab.pageUrl) tab.pageTitle else "",
            pageThumbnail = if (pageUrl == tab.pageUrl) tab.pageThumbnail else "",
        )
    )
}

private fun BrowserTab.mediaFor(url: String, frameUrl: String, kind: SniffedKind) =
    SniffedMedia(
        url = url,
        pageUrl = pageUrl,
        pageUserAgent = userAgent,
        kind = kind,
        referer = PageScript.refererFor(frameUrl, url),
        pageTitle = pageTitle,
        pageThumbnail = pageThumbnail,
    )

private fun handleReport(report: PageReport, tab: BrowserTab) {
    when (report) {
        is PageReport.FileName -> tab.namedFile = report
        is PageReport.Unclear ->
            MediaSniffer.offerIfPlaylist(tab.mediaFor(report.url, report.frameUrl, SniffedKind.Stream))
        is PageReport.File -> MediaSniffer.offerIfFile(tab.mediaFor(report.url, report.frameUrl, report.kind))
        is PageReport.Answer ->
            MediaSniffer.offerLinksIn(tab.mediaFor(report.url, report.frameUrl, SniffedKind.Video))
        is PageReport.Playing ->
            MediaSniffer.describePlaying(tab.pageUrl, report.width, report.height, report.seconds)
        is PageReport.Media -> {
            val name = Uri.parse(report.url).lastPathSegment.orEmpty()
            if (MediaSniffer.isPieceOfStream(report.url, name)) return
            // Scripts at the top of a page run before the WebView says that the page is shown.
            val pageUrl =
                if (report.isMainFrame) report.frameUrl.substringBefore('#') else tab.pageUrl
            val isShown = pageUrl == tab.pageUrl.substringBefore('#')
            MediaSniffer.offer(
                SniffedMedia(
                    url = report.url,
                    pageUrl = if (isShown) tab.pageUrl else pageUrl,
                    pageUserAgent = tab.userAgent,
                    kind =
                        MediaSniffer.classify(report.url).takeIf { it == SniffedKind.Stream }
                            ?: report.kind,
                    referer = PageScript.refererFor(report.frameUrl, report.url),
                    pageTitle = if (isShown) tab.pageTitle else "",
                    pageThumbnail = if (isShown) tab.pageThumbnail else "",
                    width = report.width,
                    height = report.height,
                    durationSec = report.seconds,
                    name = report.name,
                    isOnlyNamed = report.isOnlyNamed,
                    isLinked = report.isLinked,
                )
            )
        }
        is PageReport.Page -> {
            if (report.url != tab.pageUrl) return
            tab.pageThumbnail = report.image
            MediaSniffer.updatePage(report.url, report.title, report.image)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createWebView(context: Context, tab: BrowserTab, host: BrowserHost): WebView =
    WebView(context).apply {
        layoutParams =
            ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            // Every new window goes through onCreateWindow, which asks the user first.
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            allowFileAccess = false
            allowContentAccess = false
            builtInZoomControls = true
            displayZoomControls = false
            loadWithOverviewMode = true
            useWideViewPort = true
            // As in Chrome: a secure page may show videos and pictures from http addresses, but not
            // run scripts from there. People type their passwords here.
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        // Going back shows the page as it was, without loading it again.
        if (WebViewFeature.isFeatureSupported(WebViewFeature.BACK_FORWARD_CACHE))
            WebSettingsCompat.setBackForwardCacheEnabled(settings, true)
        tab.applySiteVersion(this)
        // Players and "I am human" checks inside frames do not work without them.
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        addMissingParts()
        tab.pageScript.install(this) { handleReport(it, tab) }
        webViewClient = TabWebViewClient(tab, host)
        webChromeClient = TabChromeClient(tab, host)

        setDownloadListener { url, userAgent, disposition, mimeType, length ->
            tab.nextUrl = null
            // A link that opens in a new tab was tapped on the page before.
            val pageUrl = tab.pageUrl.ifEmpty { tab.opener?.pageUrl.orEmpty() }
            host.offerFile(
                FileToDownload(
                    url = url,
                    name =
                        tab.namedFile?.takeIf { it.url == url }?.name
                            ?: fileNameOf(url, disposition, mimeType),
                    mimeType = mimeType.orEmpty(),
                    sizeBytes = length.takeIf { it > 0 },
                    referer = PageScript.refererFor(pageUrl, url),
                    userAgent = userAgent.orEmpty(),
                    pageUrl = pageUrl,
                )
            )
            // A tab that was only opened for this file stays empty.
            if (tab.isUndecided || copyBackForwardList().size == 0) mainThread.post { host.closeTab(tab) }
        }

        setOnLongClickListener { view ->
            val hit = (view as WebView).hitTestResult
            val isImage =
                hit.type == WebView.HitTestResult.IMAGE_TYPE ||
                    hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
            val isLink =
                hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                    hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
            if (!isImage && !isLink) return@setOnLongClickListener false
            // For an image inside a link, the hit only knows the image. The link comes in a message.
            val answer =
                Handler(Looper.getMainLooper()) { message ->
                    val link = message.data?.getString("url").takeIf { isLink }
                    val image = hit.extra.takeIf { isImage }
                    if (link?.startsWith("http") == true || image != null) {
                        host.showLongPress(
                            LongPressTarget(
                                link = link?.takeIf { it.startsWith("http") },
                                image = image,
                                pageUrl = tab.pageUrl,
                                userAgent = tab.userAgent,
                            )
                        )
                    }
                    true
                }
            view.requestFocusNodeHref(answer.obtainMessage())
            true
        }
    }

/** How it looks when an internet provider blocks a site. It can also just be a bad connection. */
private val unreachableErrors =
    setOf(
        WebViewClient.ERROR_HOST_LOOKUP,
        WebViewClient.ERROR_CONNECT,
        WebViewClient.ERROR_TIMEOUT,
        WebViewClient.ERROR_IO,
        WebViewClient.ERROR_FAILED_SSL_HANDSHAKE,
        WebViewClient.ERROR_UNKNOWN,
        // A proxy that does not answer.
        WebViewClient.ERROR_PROXY_AUTHENTICATION,
    )

private class TabWebViewClient(private val tab: BrowserTab, private val host: BrowserHost) :
    WebViewClient() {

    /**
     * Decides about the first address of a pop-up. Returns true when it must not be loaded, at
     * least not yet.
     */
    private fun stopsPopup(view: WebView, url: String): Boolean {
        if (!tab.isUndecided || !url.startsWith("http")) return false
        val openerUrl = tab.opener?.pageUrl.orEmpty()
        when {
            AdBlocker.isBlocked(url, openerUrl) -> mainThread.post { host.closeTab(tab) }
            // "Open in a new tab" links of the same site and "Continue with Google" need no question.
            isSignIn(url) || DownloadUtil.cookieDomain(url) == DownloadUtil.cookieDomain(openerUrl) -> {
                tab.accept()
                host.openTab(tab)
                return false
            }
            else -> host.askForPopup(tab, url)
        }
        return true
    }

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val url = request.url.toString()
        if (request.isForMainFrame && stopsPopup(view, url)) return true
        return when (request.url.scheme?.lowercase()) {
            "http",
            "https" ->
                // An ad that replaces the page by itself. A tapped link is the user's own choice.
                request.isForMainFrame && !request.hasGesture() && AdBlocker.isBlocked(url, tab.pageUrl)
            "about",
            "blob",
            "data",
            "javascript" -> false
            // Other schemes belong to other apps. Pages cannot open those by themselves.
            else -> {
                val fallback = runCatching {
                    Intent.parseUri(url, Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url")
                }
                val webUrl = fallback.getOrNull()?.takeIf { it.startsWith("http") }
                if (webUrl != null) {
                    if (!AdBlocker.isBlocked(webUrl, tab.pageUrl)) view.loadUrl(webUrl)
                } else if (request.hasGesture()) host.askToOpenApp(url)
                true
            }
        }
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
        val url = request.url.toString()
        if (request.isForMainFrame) tab.nextUrl = url
        else if (AdBlocker.isBlocked(url, tab.pageUrl)) return AdBlocker.emptyResponse()
        else sniff(request, tab)
        return null
    }

    override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
        if (stopsPopup(view, url)) {
            view.stopLoading()
            return
        }
        view.addMissingPartsLate()
        tab.nextUrl = null
        if (BrowserSession.undecidedPopup?.opener === tab) BrowserSession.undecidedPopup = null
        if (url != tab.pageUrl) {
            // Forget the previous page's name and thumbnail so a new download never uses them.
            tab.pageTitle = ""
            tab.pageThumbnail = ""
        }
        tab.pageUrl = url
        tab.url = url
        tab.title = ""
    }

    override fun onPageFinished(view: WebView, url: String) {
        updateNavigation(view)
        tab.guessedUrl = null
        tab.historyIndex = view.copyBackForwardList().currentIndex
        // The WebView does not say the title again when a page is only reloaded.
        if (tab.title.isBlank()) tab.title = view.title.orEmpty()
        CookieManager.getInstance().flush()
    }

    override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
        updateNavigation(view)
        // Sites that change pages by script never call onPageStarted. Without this, the next page's
        // title would replace the title of media found earlier. Before the first title arrives it
        // is still the same page loading.
        val index = view.copyBackForwardList().currentIndex
        if (tab.pageTitle.isNotBlank() && url != tab.pageUrl) {
            // The same place in the Back list: the page only gave itself another address.
            if (index == tab.historyIndex) MediaSniffer.movePage(from = tab.pageUrl, to = url)
            tab.pageUrl = url
            tab.url = url
        }
        tab.historyIndex = index
        if (!isReload) BrowserStore.addToHistory(SavedPage(url, tab.pageTitle))
    }

    private fun updateNavigation(view: WebView) {
        tab.canGoBack = view.canGoBack()
        tab.canGoForward = view.canGoForward()
    }

    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
        if (!request.isForMainFrame) return
        if (error.description?.contains("LOCAL_NETWORK") == true) {
            host.askForHomeNetwork(tab, request.url.toString())
            return
        }
        val guess = tab.guessedUrl
        tab.guessedUrl = null
        if (guess != null && request.url.toString().removeSuffix("/") == guess.removeSuffix("/")) {
            view.loadUrl(guess.replaceFirst("https://", "http://"))
        } else if (error.errorCode in unreachableErrors) host.offerProxy(tab)
    }

    override fun onReceivedHttpError(
        view: WebView,
        request: WebResourceRequest,
        errorResponse: WebResourceResponse,
    ) {
        // "Unavailable For Legal Reasons": the answer to people in the wrong country.
        if (request.isForMainFrame && errorResponse.statusCode == 451) host.offerProxy(tab)
    }

    override fun onReceivedSslError(
        view: WebView,
        handler: SslErrorHandler,
        error: android.net.http.SslError,
    ) {
        handler.cancel()
        if (error.url == tab.nextUrl) view.context.makeToast(R.string.browser_not_secure)
    }

    /** Asked by servers without a login page of their own. Without this, only "401" is shown. */
    override fun onReceivedHttpAuthRequest(
        view: WebView,
        handler: HttpAuthHandler,
        site: String,
        realm: String?,
    ) {
        if (!BrowserProxy.signIn(site, handler)) host.askForPassword(site, handler)
    }

    /** Without this, a page that crashes or needs too much memory closes the whole app. */
    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
        tab.hasCrashed = true
        tab.progress = 100
        tab.unload()
        if (tab.isUndecided) host.closeTab(tab)
        return true
    }
}

private class TabChromeClient(private val tab: BrowserTab, private val host: BrowserHost) :
    WebChromeClient() {

    override fun onProgressChanged(view: WebView, newProgress: Int) {
        tab.progress = newProgress
    }

    override fun onReceivedTitle(view: WebView, title: String?) {
        // The official page title; used to name downloaded files.
        tab.pageTitle = title.orEmpty()
        tab.title = title.orEmpty()
        MediaSniffer.updatePage(tab.pageUrl, title = title.orEmpty())
        if (!title.isNullOrBlank()) BrowserStore.addToHistory(SavedPage(tab.pageUrl, title))
    }

    override fun onShowCustomView(view: View, callback: CustomViewCallback) =
        host.showFullscreen(view, callback)

    override fun onHideCustomView() = host.hideFullscreen()

    override fun onCreateWindow(
        view: WebView,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message,
    ): Boolean {
        // Pages may only open windows when the user taps something, as in other browsers.
        if (!isUserGesture) return false
        val popup = BrowserTab(initialUrl = "", opener = tab)
        popup.isUndecided = true
        BrowserSession.undecidedPopup = popup
        // The page keeps its connection to this window, which logins with a pop-up need.
        (resultMsg.obj as WebView.WebViewTransport).webView = popup.createEmpty(view.context, host)
        resultMsg.sendToTarget()
        return true
    }

    override fun onCloseWindow(window: WebView) = host.closeTab(tab)

    /** Chrome plays protected videos without asking. The camera and the microphone need an answer. */
    override fun onPermissionRequest(request: PermissionRequest) {
        val wanted = request.resources
        val isDevice =
            PermissionRequest.RESOURCE_VIDEO_CAPTURE in wanted ||
                PermissionRequest.RESOURCE_AUDIO_CAPTURE in wanted
        when {
            isDevice -> host.askForDevices(request)
            PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID in wanted ->
                request.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
            else -> request.deny()
        }
    }

    override fun onPermissionRequestCanceled(request: PermissionRequest) = host.cancelDevices(request)

    /** This app does not use the location. Without an answer, the page would wait for it forever. */
    override fun onGeolocationPermissionsShowPrompt(
        origin: String,
        callback: GeolocationPermissions.Callback,
    ) = callback.invoke(origin, false, false)

    override fun onShowFileChooser(
        webView: WebView,
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: FileChooserParams,
    ): Boolean {
        host.pickFiles(fileChooserParams, filePathCallback)
        return true
    }
}
