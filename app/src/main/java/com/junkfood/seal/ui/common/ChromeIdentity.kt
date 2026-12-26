package com.junkfood.seal.ui.common

import android.content.Context
import android.util.Log
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.USER_AGENT_STRING
import java.io.File

private const val TAG = "ChromeIdentity"
private const val CHROME_PACKAGE = "com.android.chrome"

/** 149 for "… Chrome/149.0.0.0 …", or 0. */
internal fun chromeVersion(userAgent: String): Int =
    Regex("Chrome/(\\d+)").find(userAgent)?.groupValues?.get(1)?.toIntOrNull() ?: 0

/**
 * What Chrome of the same version on the same device calls itself. WebView adds "; wv" and
 * "Version/4.0". Sites that see either of them hide their media, refuse logins or show an empty
 * page. Many WebViews also name the phone and the exact version, which Chrome stopped doing in
 * version 110.
 */
internal fun chromeUserAgent(webViewUserAgent: String): String {
    val version = chromeVersion(webViewUserAgent)
    if (version >= 110) {
        val mobile = if (webViewUserAgent.contains(" Mobile ")) " Mobile" else ""
        return "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/$version.0.0.0$mobile Safari/537.36"
    }
    return webViewUserAgent
        .replace(Regex(";\\s*wv\\)"), ")")
        .replace(Regex("\\sVersion/[\\d.]+"), "")
        .replace(Regex("\\sBuild/[^;)]+"), "")
}

/** What Chrome on a phone sends after "Desktop site" was chosen in its menu. */
internal fun desktopUserAgent(mobileUserAgent: String): String =
    mobileUserAgent
        .replaceFirst(Regex("\\([^)]*\\)"), "(X11; Linux x86_64)")
        .replace(" Mobile ", " ")

/**
 * Makes this WebView introduce itself as Chrome: in its User-Agent and in the Sec-CH-UA headers.
 * Scripts cannot change these headers. Returns the User-Agent.
 */
@Suppress("DEPRECATION") // The allow-list only works in WebViews before 2026. See also WebViewHostName.
internal fun WebView.identifyAsChrome(isDesktop: Boolean = false): String {
    val default = chromeUserAgent(WebSettings.getDefaultUserAgent(context))
    // Cookies of a login are often only valid together with the User-Agent that signed in.
    if (USER_AGENT_STRING.getString() != default) USER_AGENT_STRING.updateString(default)
    val userAgent = if (isDesktop) desktopUserAgent(default) else default
    settings.userAgentString = userAgent
    if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
        runCatching { settings.setChromeMetadata(isDesktop) }
            .onFailure { Log.w(TAG, "Cannot change the Sec-CH-UA headers", it) }
    }
    if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
        WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
    }
    refuseServiceWorkers()
    return userAgent
}

/** The values of this phone, read from the first WebView before it was changed. */
private var phoneMetadata: UserAgentMetadata? = null

private fun WebSettings.setChromeMetadata(isDesktop: Boolean) {
    val own = phoneMetadata ?: WebSettingsCompat.getUserAgentMetadata(this).also { phoneMetadata = it }
    val brands =
        own.brandVersionList.map { version ->
            if (version.brand != "Android WebView") version
            else
                UserAgentMetadata.BrandVersion.Builder()
                    .setBrand("Google Chrome")
                    .setMajorVersion(version.majorVersion)
                    .setFullVersion(version.fullVersion.ifEmpty { version.majorVersion })
                    .build()
        }
    val metadata = UserAgentMetadata.Builder(own)
    if (brands.isNotEmpty()) metadata.setBrandVersionList(brands)
    if (isDesktop) {
        metadata
            .setMobile(false)
            .setPlatform("Linux")
            .setPlatformVersion("")
            .setModel("")
            .setArchitecture("x86")
            .setBitness(64)
        if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA_FORM_FACTORS))
            metadata.setFormFactors(listOf("Desktop"))
    }
    WebSettingsCompat.setUserAgentMetadata(this, metadata.build())
}

/**
 * Service workers belong to no WebView, so none of its settings reach them: they would still say
 * "wv", and with them all sites that pass their pages through one. A site would see a Chrome on the
 * first visit and a WebView on the second, and could end the login. So they are refused, which
 * sites know from private windows and from the browsers inside iPhone apps.
 */
internal fun refuseServiceWorkers() {
    ServiceWorkerController.getInstance()
        .setServiceWorkerClient(
            object : ServiceWorkerClient() {
                override fun shouldInterceptRequest(request: WebResourceRequest): WebResourceResponse? {
                    val isScript = request.requestHeaders.orEmpty().any { (name, value) ->
                        name.equals("Service-Worker", ignoreCase = true) && value == "script"
                    }
                    if (!isScript) return null
                    val nothing = ByteArray(0).inputStream()
                    return WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), nothing)
                }
            }
        )
}

/**
 * Removes the service workers that sites could still install up to version 3.2.0. The page of a site
 * whose old one can no longer be updated never finishes loading. WebView must not be running yet.
 */
internal fun removeOldServiceWorkers(context: Context) {
    val data = context.getDir("webview", Context.MODE_PRIVATE)
    listOf(data, File(data, "Default")).forEach { File(it, "Service Worker").deleteRecursively() }
}

/**
 * WebView tells every site the package name of its app, in the header X-Requested-With. Sites block
 * apps that they do not know, and it is nobody's business which downloader somebody uses. There is
 * no setting for it (any more), so App.kt gives another name when WebView asks for it.
 */
internal object WebViewHostName {
    private val askingClasses = setOf("org.chromium.base.ApkInfo", "org.chromium.base.BuildInfo")

    /** WebView asks once, when it starts. */
    @Volatile private var isAnswered = false

    /** The name to use instead of the real one, or null when it is not WebView that asks. */
    fun replacement(context: Context): String? {
        if (isAnswered || Throwable().stackTrace.take(6).none { it.className in askingClasses }) return null
        isAnswered = true
        // WebView looks the name up, so it has to be a package that this app can see.
        val chrome = runCatching { context.packageManager.getPackageInfo(CHROME_PACKAGE, 0) }
        return if (chrome.isSuccess) CHROME_PACKAGE else "android"
    }
}

/**
 * What a WebView lacks and pages take for granted. It has to exist before the page's own scripts
 * run. Nothing that WebView does have is changed: pages notice that, and some then stop working.
 */
private val MISSING_PARTS_SCRIPT =
    """
    (function () {
      'use strict';
      function add(name, value, isListed) {
        if (name in window) return;
        Object.defineProperty(window, name, { value: value, writable: true, enumerable: isListed, configurable: true });
      }
      // Chrome has two old functions about loading times here. Login pages look for this object.
      function seconds(ms) { return ms ? (performance.timeOrigin + ms) / 1000 : 0; }
      function page() { return performance.getEntriesByType('navigation')[0] || {}; }
      add('chrome', {
        loadTimes: function () {
          var p = page(), protocol = p.nextHopProtocol || 'http/1.1', isMultiplexed = /^h[23]/.test(protocol);
          var paint = performance.getEntriesByName('first-paint')[0];
          return {
            requestTime: performance.timeOrigin / 1000,
            startLoadTime: performance.timeOrigin / 1000,
            commitLoadTime: seconds(p.responseStart),
            finishDocumentLoadTime: seconds(p.domContentLoadedEventEnd),
            finishLoadTime: seconds(p.loadEventEnd),
            firstPaintTime: paint ? seconds(paint.startTime) : 0,
            firstPaintAfterLoadTime: 0,
            navigationType: { reload: 'Reload', back_forward: 'BackForward' }[p.type] || 'Other',
            wasFetchedViaSpdy: isMultiplexed,
            wasNpnNegotiated: isMultiplexed,
            npnNegotiatedProtocol: isMultiplexed ? protocol : 'unknown',
            wasAlternateProtocolAvailable: false,
            connectionInfo: protocol
          };
        }.bind(),
        csi: function () {
          var p = page();
          return {
            startE: Math.round(performance.timeOrigin),
            onloadT: Math.round(performance.timeOrigin + (p.domContentLoadedEventEnd || 0)),
            pageT: performance.now(),
            tran: { reload: 16, back_forward: 6 }[p.type] || 15
          };
        }.bind()
      }, true);
      // Pages that ask for it without looking first stop with an error. This is what they get in
      // Chrome when the user has turned notifications off.
      if (window.isSecureContext) {
        add('Notification', class Notification extends EventTarget {
          constructor() {
            super();
            throw new TypeError("Failed to construct 'Notification': Illegal constructor. " +
              'Use ServiceWorkerRegistration.showNotification() instead.');
          }
          static get permission() { return 'denied'; }
          static get maxActions() { return 2; }
          static requestPermission(callback) {
            if (typeof callback === 'function') callback('denied');
            return Promise.resolve('denied');
          }
        }, false);
      }
    })();
    """
        .trimIndent()

/** Has to be called before the first page is loaded. */
internal fun WebView.addMissingParts() {
    if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT))
        WebViewCompat.addDocumentStartJavaScript(this, MISSING_PARTS_SCRIPT, setOf("*"))
}

/** For WebViews that are too old for [addMissingParts]. To be called when a page starts. */
internal fun WebView.addMissingPartsLate() {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT))
        evaluateJavascript(MISSING_PARTS_SCRIPT, null)
}

/**
 * Pages say how wide they want to be, and most say "as wide as the phone". Chrome does not listen
 * to that for a desktop site, and shows it 980 pixels wide and as small as needed to fit.
 */
private const val WIDE_PAGE_SCRIPT =
    """
    (function () {
      if (window !== window.top) return;
      var fitting = Math.min(1, screen.width / 980);
      var wide = 'width=980, initial-scale=' + fitting.toFixed(3);
      function setTags(content) {
        document.querySelectorAll('meta[name="viewport" i]').forEach(function (tag) {
          if (tag.content !== content) tag.content = content;
        });
      }
      function widen() { setTags(wide); }
      new MutationObserver(widen).observe(document, { childList: true, subtree: true });
      document.addEventListener('DOMContentLoaded', widen);
      // A page that is only loaded again keeps its zoom, which was the one for the phone.
      window.addEventListener('load', function () {
        var isReload = (performance.getEntriesByType('navigation')[0] || {}).type === 'reload';
        if (!isReload || visualViewport.scale < fitting * 1.05) return;
        setTags('width=980');
        requestAnimationFrame(function () { requestAnimationFrame(widen); });
      });
    })();
    """

internal fun WebView.showWidePages(): ScriptHandler? =
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) null
    else WebViewCompat.addDocumentStartJavaScript(this, WIDE_PAGE_SCRIPT, setOf("*"))
