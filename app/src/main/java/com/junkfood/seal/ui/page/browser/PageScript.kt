package com.junkfood.seal.ui.page.browser

import android.content.Context
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.JavaScriptReplyProxy
import androidx.webkit.WebMessageCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.junkfood.seal.ui.common.chromeVersion
import java.io.File
import java.io.OutputStream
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
        /** What the page calls it, or "". */
        val name: String = "",
        /** The page names this file, but has not loaded it. */
        val isOnlyNamed: Boolean = false,
        /** The page has a link to it. */
        val isLinked: Boolean = false,
    ) : PageReport

    /** A player shows a video that a script has put together in memory. */
    data class Playing(val width: Int, val height: Int, val seconds: Double?) : PageReport

    data class Page(val url: String, val title: String, val image: String) : PageReport

    /** What a link calls the file in memory that it leads to. */
    data class FileName(val url: String, val name: String) : PageReport

    /** An answer to a script that may be a playlist. */
    data class Unclear(val url: String, val frameUrl: String) : PageReport

    /** A video or a song that a script has loaded. It may be a piece of one. */
    data class File(val url: String, val kind: SniffedKind, val frameUrl: String) : PageReport

    /** An answer to a script in which links to videos may be. */
    data class Answer(val url: String, val frameUrl: String) : PageReport
}

/** The script in the pages of one tab. */
internal class PageScript {
    /** The way back to the page that is shown. Frames inside it do not count. */
    private var page: JavaScriptReplyProxy? = null

    /** The file that is being read from the page, and who waits for it. */
    private var blob: OutputStream? = null
    private var onBlob: ((isComplete: Boolean) -> Unit)? = null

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
        val source = source(webView.context)
        val listener =
            WebViewCompat.WebMessageListener { _, message, sourceOrigin, isMainFrame, reply ->
                if (message.type == WebMessageCompat.TYPE_ARRAY_BUFFER) {
                    if (isMainFrame) onBlobPart(message.arrayBuffer)
                    return@WebMessageListener
                }
                val data = message.data ?: return@WebMessageListener
                if (isMainFrame) page = reply
                if (data == BLOB_FAILED) finishBlob(isComplete = false)
                else parse(data, sourceOrigin.toString(), isMainFrame)?.let(onReport)
            }
        if (canHide(webView)) {
            // Its own world: the script sees the page, but the page cannot see the script.
            val world = WebViewCompat.getExecutionWorld(webView, "seal")
            WebViewCompat.addWebMessageListener(webView, OBJECT_NAME, everywhere, world, listener)
            WebViewCompat.addJavaScriptOnEvent(
                webView,
                source,
                WebViewCompat.INJECTION_EVENT_DOCUMENT_START,
                everywhere,
                world,
            )
        } else {
            WebViewCompat.addWebMessageListener(webView, OBJECT_NAME, everywhere, listener)
            WebViewCompat.addDocumentStartJavaScript(webView, source, everywhere)
        }
    }

    /**
     * Older WebViews do not say what kind of answer a request got. The script then has to watch
     * the page's own functions, which is only possible among the page's scripts.
     */
    private fun canHide(webView: WebView): Boolean =
        WebViewFeature.isFeatureSupported(WebViewFeature.JS_INJECTION_IN_FRAME_AND_WORLD) &&
            chromeVersion(WebSettings.getDefaultUserAgent(webView.context)) >= 149

    /** Lets the script look at the page again. */
    fun lookAgain() {
        page?.postMessage(LOOK_AGAIN)
    }

    /** Writes what is behind a "blob:" address of the page to [file], a piece at a time. */
    fun readBlob(url: String, file: File, onResult: (isComplete: Boolean) -> Unit) {
        val page = page
        if (page == null || !WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_ARRAY_BUFFER)) {
            onResult(false)
            return
        }
        finishBlob(isComplete = false)
        blob = file.outputStream()
        onBlob = onResult
        page.postMessage(url)
    }

    /** An empty part is the end of the file. */
    private fun onBlobPart(part: ByteArray) {
        val file = blob ?: return
        if (part.isEmpty()) finishBlob(isComplete = true)
        else runCatching { file.write(part) }.onFailure { finishBlob(isComplete = false) }
    }

    private fun finishBlob(isComplete: Boolean) {
        val answer = onBlob
        blob?.close()
        blob = null
        onBlob = null
        answer?.invoke(isComplete)
    }

    companion object {
        private const val OBJECT_NAME = "sealMedia"
        private const val BLOB_FAILED = "blob-failed"
        private const val LOOK_AGAIN = "scan"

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
                    fun mediaUrl() = json.getString("u").also { require(it.startsWith("http")) }
                    fun number(name: String) = json.optInt(name).takeIf { it > 0 }
                    when (json.optString("k")) {
                        "playing" ->
                            PageReport.Playing(number("w")!!, number("h")!!, json.optDouble("d").takeIf { it > 0 })
                        "file" ->
                            PageReport.File(
                                url = mediaUrl(),
                                kind = if (json.optString("t") == "audio") SniffedKind.Audio else SniffedKind.Video,
                                frameUrl = frameUrl,
                            )
                        "answer" -> PageReport.Answer(mediaUrl(), frameUrl)
                        "name" ->
                            PageReport.FileName(
                                url = json.getString("u"),
                                name = json.getString("n").substringAfterLast('/').take(200),
                            )
                        "unclear" ->
                            PageReport.Unclear(mediaUrl(), frameUrl)
                        "media" ->
                            PageReport.Media(
                                url = mediaUrl(),
                                kind =
                                    when (json.optString("t")) {
                                        "hls", "dash" -> SniffedKind.Stream
                                        "audio" -> SniffedKind.Audio
                                        else -> SniffedKind.Video
                                    },
                                width = number("w"),
                                height = number("h"),
                                seconds = json.optDouble("d").takeIf { it > 0 },
                                frameUrl = frameUrl,
                                isMainFrame = isMainFrame,
                                name = json.optString("n").trim().take(200),
                                isOnlyNamed = json.optInt("g") > 0,
                                isLinked = json.optInt("g") == 2,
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
}
