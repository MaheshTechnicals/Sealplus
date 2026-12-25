package com.junkfood.seal.ui.page.browser

import android.content.Context
import android.webkit.WebView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import org.json.JSONObject

/** A report of assets/browser_media.js, which runs in every page and frame. */
internal sealed interface PageReport {
    /** [frameUrl] is the page or frame that loads the media, and so decides about its Referer. */
    data class Media(
        val url: String,
        val kind: SniffedKind,
        val width: Int?,
        val height: Int?,
        val seconds: Double?,
        val frameUrl: String,
        /** False for media inside a frame of the page. */
        val isMainFrame: Boolean,
    ) : PageReport

    data class Page(val url: String, val title: String, val image: String) : PageReport
}

internal object PageScript {
    private const val OBJECT_NAME = "sealMedia"

    /**
     * Adds the script to [webView]. Has to be called before the first page is loaded. On a WebView
     * that is too old for it, only media with a file extension is found.
     */
    fun install(webView: WebView, onReport: (PageReport) -> Unit) {
        if (
            !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) ||
                !WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        )
            return
        val everywhere = setOf("*")
        WebViewCompat.addWebMessageListener(webView, OBJECT_NAME, everywhere) {
            _,
            message,
            sourceOrigin,
            isMainFrame,
            _ ->
            message.data?.let { parse(it, sourceOrigin.toString(), isMainFrame) }?.let(onReport)
        }
        WebViewCompat.addDocumentStartJavaScript(webView, source(webView.context), everywhere)
    }

    private var cachedSource: String? = null

    private fun source(context: Context): String =
        cachedSource
            ?: context.assets
                .open("browser_media.js")
                .bufferedReader()
                .use { it.readText() }
                .also { cachedSource = it }

    /**
     * Pages can send anything to the listener, so nothing in [data] is trusted. [origin] comes from
     * the WebView: a page must not claim to be another one, whose Referer would be sent then.
     */
    internal fun parse(data: String, origin: String, isMainFrame: Boolean): PageReport? =
        runCatching {
                val json = JSONObject(data)
                val frameUrl =
                    trustedFrameUrl(json.optString(if (json.optString("k") == "page") "u" else "f"), origin)
                        ?: return null
                when (json.optString("k")) {
                    "media" ->
                        PageReport.Media(
                            url = json.getString("u").also { require(it.startsWith("http")) },
                            kind =
                                when (json.optString("t")) {
                                    "hls", "dash" -> SniffedKind.Stream
                                    "audio" -> SniffedKind.Audio
                                    else -> SniffedKind.Video
                                },
                            width = json.optInt("w").takeIf { it > 0 },
                            height = json.optInt("h").takeIf { it > 0 },
                            seconds = json.optDouble("d").takeIf { it > 0 },
                            frameUrl = frameUrl,
                            isMainFrame = isMainFrame,
                        )
                    "page" ->
                        if (!isMainFrame) null
                        else PageReport.Page(
                            url = frameUrl,
                            title = json.optString("title"),
                            image = json.optString("image").takeIf { it.startsWith("http") }.orEmpty(),
                        )
                    else -> null
                }
            }
            .getOrNull()

    /** Null when [claimed] is another site. Frames without an address of their own have an origin. */
    internal fun trustedFrameUrl(claimed: String, origin: String): String? =
        when {
            originOf(claimed) == null -> originOf(origin)?.let { "$it/" }
            originOf(claimed) == originOf(origin) -> claimed
            else -> null
        }

    /**
     * What a browser sends as Referer for [mediaUrl] on the page [frameUrl]: the whole address to
     * the same site, only its origin to another one, and nothing from https to http.
     */
    internal fun refererFor(frameUrl: String, mediaUrl: String): String {
        val origin = originOf(frameUrl) ?: return ""
        return when {
            origin == originOf(mediaUrl) -> frameUrl.substringBefore('#')
            frameUrl.startsWith("https:") && mediaUrl.startsWith("http:") -> ""
            else -> "$origin/"
        }
    }

    internal fun originOf(url: String): String? =
        Regex("^(https?://[^/?#]+)", RegexOption.IGNORE_CASE).find(url)?.value?.lowercase()
}
