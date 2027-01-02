package com.junkfood.seal.util

import android.media.MediaCodecList
import android.net.Uri
import android.os.Build
import android.util.Log
import android.webkit.CookieManager
import androidx.annotation.CheckResult
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.audioDownloadDir
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.App.Companion.videoDownloadDir
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.DownloadGroup
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.withGroup
import com.junkfood.seal.ui.common.desktopUserAgent
import com.junkfood.seal.ui.page.browser.findFileBehind
import com.junkfood.seal.ui.page.settings.network.Cookie
import com.junkfood.seal.ui.page.videolist.saveLocalThumbnail
import com.junkfood.seal.util.FileUtil.getArchiveFile
import com.junkfood.seal.util.FileUtil.getConfigFile
import com.junkfood.seal.util.FileUtil.getCookiesFile
import com.junkfood.seal.util.FileUtil.getFileName
import com.junkfood.seal.util.FileUtil.moveFilesToSdcard
import com.junkfood.seal.util.PreferenceUtil.COOKIE_HEADER
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.makeToast
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

object DownloadUtil {

    private val jsonFormat = Json {
        ignoreUnknownKeys = true
        // Some sites answer null where a value is expected. The default is used then.
        coerceInputValues = true
    }

    // -------------------------------------------------------------------------
    // Manual cookie content parsing
    //
    // When a CookieProfile has non-empty `content`, the user pasted cookies
    // manually (Netscape / JSON / name=value format). These are parsed here and
    // used directly instead of reading from CookieManager.
    // -------------------------------------------------------------------------

    /** JSON shape produced by "Cookie-Editor" and "EditThisCookie" browser extensions. */
    @Serializable
    private data class CookieJson(
        val name: String = "",
        val value: String = "",
        val domain: String = "",
        val path: String = "/",
        val secure: Boolean = false,
        @SerialName("httpOnly") val httpOnly: Boolean = false,
        // Both extension names in the wild:
        val expirationDate: Double = 0.0,
        val expires: Double = 0.0,
        val session: Boolean = true,
    )

    /**
     * Parses manually-pasted cookie text into a [List<Cookie>].
     * Three input formats are supported:
     *
     *  1. **Netscape / cookies.txt** — tab-separated 7-field lines.
     *  2. **JSON** — array of cookie objects exported by "Cookie-Editor" /
     *     "EditThisCookie" browser extensions.
     *  3. **Header / name=value** — the semicolon-delimited string you see
     *     when you copy a `Cookie:` request header from a browser.
     *
     * @param profileUrl The URL of the [CookieProfile] — used to derive the
     *   domain for format 3, where no domain is available in the text.
     * @param content    The raw text the user pasted.
     */
    fun parseCookieContent(profileUrl: String, content: String): List<Cookie> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return emptyList()

        return runCatching {
            when {
                // JSON: starts with [ (array) or { (single object)
                trimmed.startsWith('[') || trimmed.startsWith('{') ->
                    parseJsonCookies(profileUrl, trimmed)

                // Netscape: has at least one line that contains a tab character
                // (comment lines start with # and are fine to skip)
                trimmed.lines().any { line ->
                    val cookieLine = line.removePrefix(HTTP_ONLY_PREFIX)
                    !cookieLine.startsWith('#') && '\t' in cookieLine
                } ->
                    parseNetscapeCookies(trimmed)

                // Fallback: treat as Cookie header value  "name=val; name=val"
                else -> parseHeaderCookies(profileUrl, trimmed)
            }
        }.getOrElse { e ->
            Log.w(TAG, "parseCookieContent failed, attempting header fallback: ${e.message}")
            runCatching { parseHeaderCookies(profileUrl, trimmed) }.getOrDefault(emptyList())
        }
    }

    private fun parseJsonCookies(profileUrl: String, json: String): List<Cookie> {
        // Wrap bare object in an array so the decoder always receives a list.
        val normalised = if (json.trimStart().startsWith('{')) "[$json]" else json
        val items = jsonFormat.decodeFromString<List<CookieJson>>(normalised)
        val now = System.currentTimeMillis() / 1000L
        val fallbackDomain = cookieDomain(profileUrl)
        return items.mapNotNull { c ->
            if (c.name.isEmpty()) return@mapNotNull null
            // Pick whichever expiry field is populated; 0 means session cookie
            val expiry = when {
                c.expirationDate > 0 -> c.expirationDate.toLong()
                c.expires > 0        -> c.expires.toLong()
                else                 -> 0L
            }
            if (expiry > 0L && expiry < now) return@mapNotNull null // expired
            val domain = c.domain.let { d ->
                when {
                    d.isBlank()         -> fallbackDomain
                    d.startsWith('.')   -> d
                    else                -> ".$d"
                }
            }
            Cookie(
                domain            = domain,
                name              = c.name,
                value             = c.value,
                includeSubdomains = true,
                path              = c.path.ifEmpty { "/" },
                secure            = c.secure,
                expiry            = expiry,
                isHttpOnly        = c.httpOnly,
            )
        }
    }

    private fun parseNetscapeCookies(text: String): List<Cookie> {
        val now = System.currentTimeMillis() / 1000L
        val cookies = mutableListOf<Cookie>()
        text.lines().forEach { line ->
            // Login cookies are often HttpOnly. They look like comments: "#HttpOnly_.example.com".
            val isHttpOnly = line.trimStart().startsWith(HTTP_ONLY_PREFIX)
            val trimmed = line.trim().removePrefix(HTTP_ONLY_PREFIX)
            if (trimmed.isEmpty() || trimmed.startsWith('#')) return@forEach
            val parts = trimmed.split('\t')
            if (parts.size < 7) return@forEach
            val rawDomain          = parts[0]
            val includeSubdomains  = parts[1].uppercase() == "TRUE"
            val path               = parts[2]
            val secure             = parts[3].uppercase() == "TRUE"
            val expiry             = parts[4].toLongOrNull() ?: 0L
            val name               = parts[5]
            // Value may itself contain tabs — re-join the remainder
            val value              = parts.drop(6).joinToString("\t")
            if (name.isEmpty()) return@forEach
            if (expiry > 0L && expiry < now) return@forEach // skip expired

            // IMPORTANT: yt-dlp's cookie loader (YoutubeDLCookieJar, a subclass of Python's
            // http.cookiejar.MozillaCookieJar) enforces `assert domain_specified == initial_dot`
            // for every single line in the file — i.e. the "include subdomains" flag (this
            // field) and whether `domain` starts with a dot MUST agree. A host-only cookie
            // (includeSubdomains = FALSE) legitimately has no leading dot in a real cookies.txt
            // export. The previous code unconditionally force-added a leading dot to every
            // domain regardless of this flag, which broke that invariant for any pasted file
            // containing host-only cookies. Because yt-dlp parses the WHOLE file in one pass,
            // that single inconsistent line raised a LoadError and rejected the entire cookies
            // file with "does not look like a Netscape format cookies file" — silently breaking
            // cookie-based auth for every profile, not just the pasted one.
            // Fix: derive the dot presence FROM includeSubdomains so the two always agree,
            // instead of assuming the source domain string's dot state is correct.
            val domain = if (includeSubdomains) {
                if (rawDomain.startsWith('.')) rawDomain else ".$rawDomain"
            } else {
                rawDomain.removePrefix(".")
            }

            cookies.add(
                Cookie(
                    domain            = domain,
                    name              = name,
                    value             = value,
                    includeSubdomains = includeSubdomains,
                    path              = path,
                    secure            = secure,
                    expiry            = expiry,
                    isHttpOnly        = isHttpOnly,
                )
            )
        }
        return cookies
    }

    /**
     * Domain to store a site's cookies for: ".youtube.com" for "https://m.youtube.com/...". Sites
     * share their login between subdomains, and yt-dlp uses another one than the mobile page.
     */
    internal fun cookieDomain(url: String): String {
        val fullUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        val httpUrl = fullUrl.toHttpUrlOrNull() ?: return ""
        return "." + (httpUrl.topPrivateDomain() ?: httpUrl.host.removePrefix("www."))
    }

    private fun cookieAddress(url: String): String {
        val current = SiteAccess.currentAddress(url)
        return when {
            current.startsWith("https://") -> current
            current.startsWith("http://") -> current.replaceFirst("http://", "https://")
            else -> "https://$current"
        }
    }

    /** Some sites set their session cookies on "facebook.com", others on "www.facebook.com". */
    private fun cookieAddresses(url: String, domain: String): Set<String> =
        linkedSetOf(url, "https://www$domain", "https://${domain.drop(1)}")

    /** Whether the browser of the app has cookies of the site of [url]. */
    fun hasBrowserCookies(url: String): Boolean {
        val address = cookieAddress(url)
        val domain = cookieDomain(address).ifEmpty { return false }
        val manager = CookieManager.getInstance()
        return cookieAddresses(address, domain).any { !manager.getCookie(it).isNullOrBlank() }
    }

    private fun parseHeaderCookies(profileUrl: String, header: String): List<Cookie> {
        val domain = cookieDomain(profileUrl)
        val cookies = mutableListOf<Cookie>()
        // Strip a leading "Cookie: " HTTP header prefix if the user copied the whole line
        val cookiePart = header.removePrefix("Cookie:").removePrefix("cookie:").trim()
        cookiePart.split(';').forEach { pair ->
            val eqIdx = pair.indexOf('=')
            if (eqIdx < 0) return@forEach
            val name  = pair.substring(0, eqIdx).trim()
            val value = pair.substring(eqIdx + 1).trim()
            if (name.isEmpty()) return@forEach
            cookies.add(
                Cookie(
                    domain            = domain,
                    name              = name,
                    value             = value,
                    includeSubdomains = true,
                    path              = "/",
                    secure            = false,
                    expiry            = 0L,
                    isHttpOnly        = false,
                )
            )
        }
        return cookies
    }

    private const val TAG = "DownloadUtil"

    private const val HTTP_ONLY_PREFIX = "#HttpOnly_"

    /** Runs yt-dlp. Waits first until its files are unpacked, a few seconds after an install. */
    private fun execute(
        request: YoutubeDLRequest,
        processId: String? = null,
        /** The same request may be sent once more, which needs its cookies again. */
        isLastTry: Boolean = true,
        callback: ((Float, Long, String) -> Unit)? = null,
    ): YoutubeDLResponse {
        runBlocking { App.librariesReady.await() }
        FastYtDlp.addCache(context, request)
        try {
            return YoutubeDL.getInstance().execute(request, processId, callback)
        } finally {
            if (isLastTry) request.deleteCookiesFile()
        }
    }

    private fun YoutubeDLRequest.deleteCookiesFile() {
        getOption("--cookies")?.let { File(it).delete() }
    }

    const val BASENAME = "%(title).200B"

    const val EXTENSION = ".%(ext)s"

    private const val ID = "[%(id)s]"

    private const val CLIP_TIMESTAMP = "%(section_start)d-%(section_end)d"

    const val OUTPUT_TEMPLATE_DEFAULT = BASENAME + EXTENSION

    const val OUTPUT_TEMPLATE_ID = "$BASENAME $ID$EXTENSION"

    private const val OUTPUT_TEMPLATE_CLIPS = "$BASENAME [$CLIP_TIMESTAMP]$EXTENSION"

    private const val OUTPUT_TEMPLATE_CHAPTERS =
        "chapter:$BASENAME/%(section_number)d - %(section_title).200B$EXTENSION"

    private const val OUTPUT_TEMPLATE_SPLIT = "$BASENAME/$OUTPUT_TEMPLATE_DEFAULT"

    /** Crops the thumbnail to a centred square. Only the thumbnail step gets it, not the audio. */
    private const val CROP_ARTWORK_PPA =
        """ThumbnailsConvertor+ffmpeg_o:-vf "crop='min(iw,ih)':'min(iw,ih)'""""

    /**
     * ffmpeg gets [picture] in front of the one of the site, and takes the first. So yt-dlp needs to
     * know nothing about it. The options at the end are for the picture of the site, as before.
     */
    private fun ownCoverArguments(picture: String): List<String> =
        listOf(
            "ThumbnailsConvertor+ffmpeg_i1:-i '$picture' -f image2 -pattern_type none",
            "ThumbnailsConvertor+ffmpeg_o:-map 0:v:0",
        )

    @CheckResult
    fun getPlaylistOrVideoInfo(
        playlistURL: String,
        downloadPreferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
        taskKey: String? = null,
    ): Result<YoutubeDLInfo> =
        runCatching {
            infoPrefetch.find(playlistURL, optionsOf(playlistURL, downloadPreferences))?.let {
                val known = SiteJson.decode<PlaylistResult>(it.file.readText())
                // For a video that is part of a playlist, only the video was read.
                if (known.type == "playlist") return Result.success(known.flattened())
            }
            App.applicationScope.launch(Dispatchers.Main) {
                context.makeToast(R.string.fetching_playlist_info)
            }
            val request = YoutubeDLRequest(playlistURL)
            with(request) {
                addOption("--compat-options", WITHOUT_UNAVAILABLE_VIDEOS)
                addOption("--flat-playlist")
                addOption("--dump-single-json")
                addOption("-o", BASENAME)
                // Info-probe resilience: 1 retry + 5s timeout was too aggressive and made
                // slow/distant servers (common for many non-YouTube sites) fail to even
                // fetch metadata. 3 retries + 15s timeout is far more tolerant while still
                // failing reasonably fast on genuinely dead hosts.
                addOption("-R", "3")
                addOption("--socket-timeout", "15")
                addSiteAccess(playlistURL)
                downloadPreferences.run {
                    if (extractAudio) {
                        addOption("-x")
                    }
                    chooseFormat(this)
                    if (forceIpv4) {
                        addOption("-4")
                    }
                    if (noCheckCertificate) {
                        addOption("--no-check-certificate")
                    }
                    if (cookies) {
                        enableCookies(userAgentString, playlistURL)
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                }
            }
            executeForInfo(request, taskKey).out.run {
                val playlistInfo = SiteJson.decode<PlaylistResult>(this)
                // Its videos take the same way.
                playlistInfo.entries?.forEach { CountryAccess.copyWay(from = playlistURL, to = it.url) }
                if (playlistInfo.type != "playlist") {
                    SiteJson.decode<VideoInfo>(this)
                } else playlistInfo.flattened()
            }
        }

    /** Private and deleted videos cannot be downloaded. */
    private const val WITHOUT_UNAVAILABLE_VIDEOS = "no-youtube-unavailable-videos"

    private fun PlaylistResult.flattened() = copy(entries = entries?.flattened())

    @CheckResult
    private fun getVideoInfo(
        request: YoutubeDLRequest,
        taskKey: String? = null,
    ): Result<VideoInfo> = runCatching {
        parseVideoInfo(executeForInfo(request, taskKey).out).also {
            val url = request.buildCommand().last()
            // The download may use another name of the same video.
            CountryAccess.copyWay(from = url, to = it.webpageUrl)
            CountryAccess.copyWay(from = url, to = it.originalUrl)
        }
    }

    private const val LIKE_A_BROWSER = "generic:impersonate"
    private const val USER_AGENT_HEADER = "User-Agent:"

    /** What the user has typed for this link, and what its site is known to need. */
    private fun YoutubeDLRequest.addSiteAccess(url: String) {
        SiteAccess.optionsFor(url).forEach { (option, value) -> addOption(option, value) }
        if (SiteAccess.isBrowserOnly(url)) addOption("--extractor-args", LIKE_A_BROWSER)
    }

    /**
     * Reads a link, and tries again in another way when its site refuses this app or this country.
     *
     * For a site that it does not know, yt-dlp can look like a browser, but does not do so by
     * itself. It names the option when that would help.
     */
    private fun executeForInfo(request: YoutubeDLRequest, taskKey: String?): YoutubeDLResponse {
        val url = request.buildCommand().last()
        requireNetworkOf(url)
        var firstError: YoutubeDLException? = null
        try {
            while (true) {
                request.addCountryAccess(url)
                try {
                    val response = execute(request, taskKey, isLastTry = false)
                    whyThereIsNothing(response.err)?.let { reason ->
                        val info = runCatching { SiteJson.decode<VideoInfo>(response.out) }.getOrNull()
                        if (info?.hasSubtitles == false) throw YoutubeDLException(reason)
                    }
                    // Formats are missing now, without any error.
                    return if (FastYtDlp.forgetBrokenPlayer(context, response.err))
                        execute(request, taskKey, isLastTry = false)
                    else response
                } catch (error: YoutubeDLException) {
                    val message = error.message.orEmpty()
                    val needsBrowser = message.contains(LIKE_A_BROWSER) && SiteAccess.setBrowserOnly(url)
                    val phone = request.buildCommand().findLast { it.startsWith(USER_AGENT_HEADER) }
                    if (needsBrowser) request.addOption("--extractor-args", LIKE_A_BROWSER)
                    else if (phone != null && SiteAccess.isUnknownPage(message) && SiteAccess.setDesktopOnly(url))
                        // The last header counts.
                        request.addOption("--add-header", desktopUserAgent(phone))
                    else if (!CountryAccess.tryOtherWay(url, message))
                        throw mostHelpful(firstError, error)
                    if (firstError == null) firstError = error
                }
            }
        } finally {
            request.deleteCookiesFile()
        }
    }

    /** Waits for the answer of the user if Android does not let the app reach [url] yet. */
    private fun requireNetworkOf(url: String) {
        if (!runBlocking { LocalNetwork.allowsLink(url) }) throw YoutubeDLException(LocalNetwork.REFUSED)
    }

    /** What to tell the user after everything has failed. */
    private fun mostHelpful(first: YoutubeDLException?, last: YoutubeDLException): YoutubeDLException {
        if (first == null) return last
        // Without any internet, the proxy cannot be reached either. That is not its fault.
        val isProxyToBlame =
            CountryAccess.isRefusedByProxy(last.message) ||
                CountryAccess.isProxyError(last.message) && CountryAccess.isBlocked(first.message)
        // Not "blocked", when the site has answered with something else through the proxy.
        val hasNewReason = !CountryAccess.isProxyError(last.message) && !CountryAccess.isBlocked(last.message)
        return if (isProxyToBlame || hasNewReason) last else first
    }

    private fun YoutubeDLRequest.addCountryAccess(url: String, needsHttp: Boolean = false) = apply {
        CountryAccess.optionsFor(url, needsHttp).forEach { (option, value) ->
            addOption(option, value)
            // aria2 cannot use every kind of proxy. Of two such options, yt-dlp takes the last one.
            if (option == "--proxy" && hasOption("--downloader")) addOption("--downloader", "http,ftp:native")
        }
    }

    private fun parseVideoInfo(json: String, url: String? = null): VideoInfo {
        val info = SiteJson.decode<VideoInfo>(json)
        return (if (url != null) info.copy(originalUrl = url) else info).also {
            // Only makes the download start faster.
            runCatching { savedVideoInfo.save(it, json) }
        }
    }

    private val infoDirectory by lazy { context.cacheDir.resolve("video-info") }
    private val savedVideoInfo by lazy { SavedVideoInfo(infoDirectory) }
    private val infoPrefetch by lazy { InfoPrefetch(infoDirectory) }

    /** Options for reading a link. Those of the second list do not change what the site is asked. */
    private class InfoOptions(val site: YoutubeDLRequest.() -> Unit, val choice: YoutubeDLRequest.() -> Unit)

    private fun DownloadPreferences.infoOptions(url: String, playlistIndex: Int?) =
        InfoOptions(
            site = {
                addBrowserHeaders(this@infoOptions, url)
                addSiteAccess(url)
                if (cookies) {
                    enableCookies(userAgentString, url)
                }
                if (forceIpv4) {
                    addOption("-4")
                }
                if (noCheckCertificate) {
                    addOption("--no-check-certificate")
                }
                // Some sites (Vimeo, Bilibili, TikTok...) list subtitles only when asked for them.
                if (downloadSubtitle) {
                    addOption("--write-subs")
                }
                if (autoSubtitle || subtitlesOnly) {
                    addOption("--write-auto-subs")
                }
                youtubeArguments(avoidRefusedClient = false)?.let { addOption("--extractor-args", it) }
                if (subtitlesOnly) {
                    // A video that cannot be downloaded can still have subtitles.
                    addOption("--ignore-no-formats-error")
                }
                if (playlistIndex != null) {
                    addOption("--playlist-items", playlistIndex)
                    addOption("--dump-json")
                } else {
                    addOption("--dump-single-json")
                    addOption("--no-playlist")
                    // A pure playlist link is still a playlist. Only list it, do not read every
                    // video in it.
                    addOption("--flat-playlist")
                    addOption("--compat-options", WITHOUT_UNAVAILABLE_VIDEOS)
                }
                // See getPlaylistOrVideoInfo: 1 retry + 5s timeout caused spurious
                // "fetch info" failures on slow sites. Use more tolerant values.
                addOption("-R", "3")
                addOption("--socket-timeout", "15")
            },
            choice = {
                addOption("-o", BASENAME)
                if (restrictFilenames) {
                    addOption("--restrict-filenames")
                }
                if (extractAudio) {
                    addOption("-x")
                }
                chooseFormat(this@infoOptions)
            },
        )

    /** To compare two requests. Each request has a cookie file of its own. */
    private fun optionsOf(url: String, preferences: DownloadPreferences): List<String> =
        YoutubeDLRequest(url)
            .apply { preferences.copy(cookies = false).infoOptions(url, null).site(this) }
            .buildCommand() + "cookies: ${preferences.cookies}" + "proxy: ${ProxySwitch.active?.id}"

    private fun choiceOf(preferences: DownloadPreferences): List<String> =
        YoutubeDLRequest(emptyList<String>())
            .apply(preferences.infoOptions("", null).choice)
            .buildCommand()

    private fun prefetchKey(url: String) = "Prefetch_$url"

    /** Reads a link that the user will probably download. Blocks until it is done. */
    fun prefetchVideoInfo(url: String, preferences: DownloadPreferences) {
        infoPrefetch.start(url, optionsOf(url, preferences), choiceOf(preferences)) {
            // The same link with other options, for example another proxy.
            YtDlpProcess.stop(prefetchKey(url))
            val options = preferences.infoOptions(url, null)
            val request = YoutubeDLRequest(url).apply(options.site).apply(options.choice)
            executeForInfo(request, prefetchKey(url)).out.also(::parseVideoInfo)
        }
    }

    /** The user does not want this link after all. */
    fun cancelPrefetch(url: String) {
        infoPrefetch.forget()
        YtDlpProcess.stop(prefetchKey(url))
    }

    /** Null if the link was not read before. */
    private fun findPrefetched(
        url: String,
        preferences: DownloadPreferences,
        taskKey: String?,
    ): VideoInfo? {
        val early = infoPrefetch.find(url, optionsOf(url, preferences)) ?: return null
        return runCatching {
                if (early.choice == choiceOf(preferences)) {
                    return@runCatching parseVideoInfo(early.file.readText(), url)
                }
                // yt-dlp chooses the suggested format again, for what the user has set in the
                // meantime. It does not need the site for that.
                val request =
                    YoutubeDLRequest(emptyList<String>())
                        .addOption("--load-info-json", early.file.absolutePath)
                        .addOption("--dump-single-json")
                        .apply(preferences.infoOptions(url, null).choice)
                parseVideoInfo(execute(request, taskKey).out, url)
            }
            .getOrNull()
    }

    @CheckResult
    fun fetchVideoInfoFromUrl(
        url: String,
        playlistIndex: Int? = null,
        taskKey: String? = null,
        preferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
    ): Result<VideoInfo> = runCatching {
        if (playlistIndex == null) {
            findPrefetched(url, preferences, taskKey)?.let { return Result.success(it) }
        }
        // Throws when the cookies are not set up. That is shown like any other error.
        val options = preferences.infoOptions(url, playlistIndex)
        val request = YoutubeDLRequest(url).apply(options.site).apply(options.choice)
        return getVideoInfo(request, taskKey)
    }

    /**
     * Fetches a YouTube video's comments via yt-dlp's `--write-comments` + `--dump-single-json`
     * combo (skip-download so nothing is actually downloaded). [maxComments] is passed through
     * yt-dlp's YouTube extractor-args `max_comments` — without a cap, yt-dlp will happily try to
     * page through every single comment on a viral video, which can take minutes and use a lot
     * of data, so the Comment Downloader tool always sets a sane cap.
     */
    @CheckResult
    fun fetchCommentsFromUrl(
        url: String,
        maxComments: Int = 500,
        sortByTop: Boolean = true,
        taskKey: String? = null,
    ): Result<VideoInfo> {
        val request = YoutubeDLRequest(url).apply {
            addOption("--skip-download")
            addOption("--write-comments")
            addOption("--dump-single-json")
            addOption("--no-playlist")
            addOption(
                "--extractor-args",
                "youtube:max_comments=$maxComments,all,all,all" +
                    (if (sortByTop) ";comment_sort=top" else ""),
            )
            if (COOKIES.getBoolean()) {
                val userAgentString =
                    USER_AGENT_STRING.run { if (USER_AGENT.getBoolean()) getString() else "" }
                runCatching { enableCookies(userAgentString, url) }
                    .onFailure { cookieErr -> return Result.failure(cookieErr) }
            }
            if (FORCE_IPV4.getBoolean()) addOption("-4")
            if (NO_CHECK_CERTIFICATE.getBoolean()) addOption("--no-check-certificate")
            // Comment pagination alone can take a while on heavily-commented videos —
            // more generous timeouts than the info-only fetch above so it isn't cut short.
            addOption("-R", "3")
            addOption("--socket-timeout", "20")
        }
        return getVideoInfo(request, taskKey)
    }

    @Serializable
    data class DownloadPreferences(
        val extractAudio: Boolean,
        val createThumbnail: Boolean,
        val downloadPlaylist: Boolean,
        val subdirectoryExtractor: Boolean,
        val subdirectoryPlaylistTitle: Boolean,
        val commandDirectory: String,
        val downloadSubtitle: Boolean,
        val embedSubtitle: Boolean,
        val keepSubtitle: Boolean,
        val subtitleLanguage: String,
        val autoSubtitle: Boolean,
        val autoTranslatedSubtitles: Boolean,
        val convertSubtitle: Int,
        val concurrentFragments: Int,
        val sponsorBlock: Boolean,
        val sponsorBlockCategory: String,
        val cookies: Boolean,
        val aria2c: Boolean,
        val useCustomAudioPreset: Boolean,
        val audioFormat: Int,
        val audioQuality: Int,
        val convertAudio: Boolean,
        val formatSorting: Boolean,
        val sortingFields: String,
        val audioConvertFormat: Int,
        val videoFormat: Int,
        val formatIdString: String,
        val videoResolution: Int,
        val privateMode: Boolean,
        val rateLimit: Boolean,
        val maxDownloadRate: String,
        val privateDirectory: Boolean,
        val cropArtwork: Boolean,
        val sdcard: Boolean,
        val sdcardUri: String,
        val embedThumbnail: Boolean,
        val videoClips: List<VideoClip>,
        val splitByChapter: Boolean,
        val debug: Boolean,
        val newTitle: String,
        val userAgentString: String,
        val outputTemplate: String,
        val useDownloadArchive: Boolean,
        val embedMetadata: Boolean,
        val restrictFilenames: Boolean,
        val supportAv1HardwareDecoding: Boolean,
        val forceIpv4: Boolean,
        val noCheckCertificate: Boolean,
        val mergeAudioStream: Boolean,
        val mergeToMkv: Boolean,
        val downloadDocs: Boolean = false,
        /** Page URL the media was found on; sent as --referer for sniffed browser downloads. */
        val referer: String = "",
        /** Origin header of the player that loaded the media, or empty when it sent none. */
        val origin: String = "",
        /** User-Agent of the browser session that found the media (empty = yt-dlp default). */
        val pageUserAgent: String = "",
        /** Send the cookies that the in-app browser has for the media and its page. */
        val browserCookies: Boolean = false,
        /** Leaves out the video. See [forType]. */
        val subtitlesOnly: Boolean = false,
        /** "01 - Title". Only counts when the downloads of a playlist are made. */
        val numberPlaylistFiles: Boolean = false,
        /** What the user has entered for this sound file. */
        val song: SongDetails? = null,
        /** Takes the title and the artist out of the name of the video. See [songOf]. */
        val cleanSongNames: Boolean = false,
    ) {
        companion object {
            val EMPTY =
                DownloadPreferences(
                    extractAudio = false,
                    createThumbnail = false,
                    downloadPlaylist = false,
                    subdirectoryExtractor = false,
                    subdirectoryPlaylistTitle = false,
                    commandDirectory = "",
                    downloadSubtitle = false,
                    embedSubtitle = false,
                    keepSubtitle = false,
                    subtitleLanguage = "",
                    autoSubtitle = false,
                    autoTranslatedSubtitles = false,
                    convertSubtitle = 0,
                    concurrentFragments = 0,
                    sponsorBlock = false,
                    sponsorBlockCategory = "",
                    cookies = false,
                    aria2c = false,
                    audioFormat = 0,
                    audioQuality = 0,
                    convertAudio = false,
                    formatSorting = false,
                    sortingFields = "",
                    audioConvertFormat = 0,
                    videoFormat = 0,
                    formatIdString = "",
                    videoResolution = 0,
                    privateMode = false,
                    rateLimit = false,
                    maxDownloadRate = "",
                    privateDirectory = false,
                    cropArtwork = false,
                    sdcard = false,
                    sdcardUri = "",
                    embedThumbnail = false,
                    videoClips = emptyList(),
                    splitByChapter = false,
                    debug = false,
                    newTitle = "",
                    userAgentString = "",
                    outputTemplate = "",
                    useDownloadArchive = false,
                    embedMetadata = false,
                    restrictFilenames = false,
                    supportAv1HardwareDecoding = false,
                    forceIpv4 = false,
                    noCheckCertificate = false,
                    mergeAudioStream = false,
                    mergeToMkv = false,
                    useCustomAudioPreset = false,
                    downloadDocs = false,
                )

            fun createFromPreferences(): DownloadPreferences {
                val downloadSubtitle = SUBTITLE.getBoolean()
                val embedSubtitle = EMBED_SUBTITLE.getBoolean()
                return DownloadPreferences(
                    extractAudio = EXTRACT_AUDIO.getBoolean(),
                    createThumbnail = THUMBNAIL.getBoolean(),
                    downloadPlaylist = PLAYLIST.getBoolean(),
                    subdirectoryExtractor = SUBDIRECTORY_EXTRACTOR.getBoolean(),
                    subdirectoryPlaylistTitle = SUBDIRECTORY_PLAYLIST_TITLE.getBoolean(),
                    commandDirectory = COMMAND_DIRECTORY.getString(),
                    downloadSubtitle = downloadSubtitle,
                    embedSubtitle = embedSubtitle,
                    keepSubtitle = KEEP_SUBTITLE_FILES.getBoolean(),
                    subtitleLanguage = SUBTITLE_LANGUAGE.getString(),
                    autoSubtitle = AUTO_SUBTITLE.getBoolean(),
                    autoTranslatedSubtitles = AUTO_TRANSLATED_SUBTITLES.getBoolean(),
                    convertSubtitle = CONVERT_SUBTITLE.getInt(),
                    concurrentFragments = connectionsOf(PreferenceUtil.connectionLimit),
                    sponsorBlock = SPONSORBLOCK.getBoolean(),
                    sponsorBlockCategory = PreferenceUtil.getSponsorBlockCategories(),
                    cookies = COOKIES.getBoolean(),
                    aria2c = ARIA2C.getBoolean(),
                    useCustomAudioPreset = USE_CUSTOM_AUDIO_PRESET.getBoolean(),
                    audioFormat = AUDIO_FORMAT.getInt(),
                    audioQuality = AUDIO_QUALITY.getInt(),
                    convertAudio = AUDIO_CONVERT.getBoolean(),
                    formatSorting = FORMAT_SORTING.getBoolean(),
                    sortingFields = SORTING_FIELDS.getString(),
                    audioConvertFormat = PreferenceUtil.getAudioConvertFormat(),
                    videoFormat = PreferenceUtil.getVideoFormat(),
                    formatIdString = "",
                    videoResolution = PreferenceUtil.getVideoResolution(),
                    privateMode = PRIVATE_MODE.getBoolean(),
                    rateLimit = RATE_LIMIT.getBoolean(),
                    maxDownloadRate = PreferenceUtil.getMaxDownloadRate(),
                    privateDirectory = PRIVATE_DIRECTORY.getBoolean(),
                    cropArtwork = CROP_ARTWORK.getBoolean(),
                    cleanSongNames = SONG_DETAILS.getInt() != SONG_AS_ON_SITE,
                    sdcard = SDCARD_DOWNLOAD.getBoolean(),
                    sdcardUri = SDCARD_URI.getString(),
                    embedThumbnail = EMBED_THUMBNAIL.getBoolean(),
                    videoClips = emptyList(),
                    splitByChapter = false,
                    debug = DEBUG.getBoolean(),
                    newTitle = "",
                    userAgentString =
                        USER_AGENT_STRING.run { if (USER_AGENT.getBoolean()) getString() else "" },
                    outputTemplate = OUTPUT_TEMPLATE.getString(),
                    numberPlaylistFiles = PLAYLIST_NUMBERS.getBoolean(),
                    useDownloadArchive = DOWNLOAD_ARCHIVE.getBoolean(),
                    embedMetadata = EMBED_METADATA.getBoolean(),
                    restrictFilenames = RESTRICT_FILENAMES.getBoolean(),
                    supportAv1HardwareDecoding = checkIfAv1HardwareAccelerated(),
                    forceIpv4 = FORCE_IPV4.getBoolean(),
                    noCheckCertificate = NO_CHECK_CERTIFICATE.getBoolean(),
                    mergeAudioStream = false,
                    mergeToMkv =
                        (downloadSubtitle && embedSubtitle) || MERGE_OUTPUT_MKV.getBoolean(),
                )
            }
        }
    }

    private val cookiesLock = Any()

    private fun YoutubeDLRequest.enableCookies(userAgentString: String, url: String): YoutubeDLRequest {
        // refreshCookiesFile() throws if cookies are not properly configured (no profiles,
        // no cookies in browser, etc.). We let that exception propagate so the download task
        // enters an Error state with a clear, actionable message rather than silently
        // proceeding without cookies (which would cause a confusing yt-dlp "Sign in to
        // confirm you're not a bot" error with no hint about what the user should do).
        // yt-dlp writes this file again when it ends, so parallel downloads must not share one.
        val copy = File.createTempFile("cookies-", ".txt", context.cacheDir)
        synchronized(cookiesLock) {
            refreshCookiesFile()
            context.getCookiesFile().copyTo(copy, overwrite = true)
        }
        return this.addOption("--cookies", copy.absolutePath).apply {
            if (userAgentString.isNotEmpty() && SiteAccess.mayBePhone(url)) {
                addOption("--add-header", USER_AGENT_HEADER + userAgentString)
            }
        }
    }

    /** For media found in the in-app browser: what its page would send with the request. */
    private fun YoutubeDLRequest.addBrowserHeaders(preferences: DownloadPreferences, url: String) {
        with(preferences) {
            if (referer.isNotEmpty()) addOption("--referer", referer)
            if (origin.isNotEmpty()) addOption("--add-header", "Origin:$origin")
            if (pageUserAgent.isNotEmpty() && SiteAccess.mayBePhone(url)) {
                addOption("--user-agent", pageUserAgent)
            }
            if (!browserCookies || cookies) return
        }
        val manager = CookieManager.getInstance()
        val found =
            listOf(url, preferences.referer)
                .filter { it.startsWith("http") }
                .flatMap { address ->
                    val host = address.toHttpUrlOrNull()?.host.orEmpty()
                    val isIpAddress = host.contains(':') || host.matches(Regex("[\\d.]+"))
                    parseHeaderCookies(address, manager.getCookie(address).orEmpty()).map {
                        // An IP address has no subdomains.
                        val domain = if (isIpAddress) host else it.domain
                        it.copy(
                            domain = domain,
                            includeSubdomains = !isIpAddress,
                            // Some of them may not be sent without encryption.
                            secure = address.startsWith("https://"),
                        )
                    }
                }
                .distinctBy { it.domain to it.name }
        if (found.isEmpty()) return
        val file = File.createTempFile("cookies-", ".txt", context.cacheDir)
        file.writeText(found.toCookiesFileContent())
        addOption("--cookies", file.absolutePath)
    }

    /**
     * Rebuilds the on-disk Netscape cookie file from the current in-memory WebView cookie store.
     * Called automatically before every download when cookies are enabled.
     *
     * @throws Exception with a user-friendly message if cookies are not configured or cannot
     *   be retrieved. The message is shown directly in the download error card so the user
     *   knows exactly what to do (go to Settings → Network → Cookies).
     */
    fun refreshCookiesFile() {
        context.getCookiesFile().let { cookiesFile ->
            getCookieListFromDatabase()
                .mapCatching { it.toCookiesFileContent() }
                // Use mapCatching (not onSuccess) so an IOException from writeText
                // (e.g. disk full) is captured inside the Result and handled by the
                // onFailure below, rather than propagating as an uncaught exception
                // and leaving a partial/corrupt cookies.txt on disk.
                .mapCatching { content -> FileUtil.writeContentToFile(content, cookiesFile) }
                .onFailure { err ->
                    Log.w(TAG, "Failed to refresh cookies file: ${err.message}")
                    if (cookiesFile.exists()) cookiesFile.delete()
                    // Re-throw with a clear, user-facing message so the download task's
                    // error card shows actionable instructions instead of a raw internal error.
                    throw Exception(
                        "Cookies setup failed: ${err.message}\n\n" +
                        "Go to Settings → Network → Cookies to add a cookie profile " +
                        "and log in to the site in the in-app browser."
                    )
                }
        }
    }

    private fun YoutubeDLRequest.useDownloadArchive(): YoutubeDLRequest =
        this.addOption("--download-archive", context.getArchiveFile().absolutePath)

    /**
     * Reads cookies for every saved [CookieProfile] URL using the documented
     * [android.webkit.CookieManager] public API.
     *
     * ## Why this replaced the old SQLite approach
     * The old implementation opened the Chromium WebView cookie database file directly with
     * [android.database.sqlite.SQLiteDatabase]. That was fragile in three ways:
     *  1. The WebView process may hold a write lock on the file → SQLITE_BUSY / SQLITE_LOCKED
     *     errors returned no cookies at all.
     *  2. The internal DB path (`app_webview/Default/Cookies` vs `app_webview/Cookies`) varies
     *     across Android / WebView versions and required brittle path detection.
     *  3. The Chromium cookie table schema is an implementation detail that can change without
     *     notice.
     *
     * [CookieManager.getCookie] goes through the same process that owns the cookie store, so
     * there is no locking conflict, no internal paths, and no schema dependency.
     *
     * ## Limitations
     * [CookieManager.getCookie] returns only `name=value` pairs — expiry, Secure, HttpOnly, and
     * Path attributes are not accessible via this API. yt-dlp needs only name and value to
     * authenticate requests, so this is not a practical limitation.
     */
    @CheckResult
    fun getCookieListFromDatabase(): Result<List<Cookie>> = runCatching {
        val manager = CookieManager.getInstance()
        // Flush in-memory cookies to the WebView's persistent store before reading.
        manager.flush()

        // Fetch all saved profile URLs from Room first — we need to know whether any
        // profile uses manual cookies before deciding if hasCookies() matters.
        val profiles = runBlocking(Dispatchers.IO) {
            DatabaseUtil.getCookieProfileList()
        }

        if (profiles.isEmpty()) {
            throw Exception(
                "No cookie profiles configured. " +
                "Please go to Settings → Network → Cookies and add the site you want to download from."
            )
        }

        // Only require WebView cookies when NO profile has manually-pasted content.
        // If at least one profile has manual content, skip this check — those cookies
        // are read from the profile's content field, not from CookieManager.
        if (profiles.none { it.content.isNotEmpty() } && !manager.hasCookies()) {
            throw Exception(
                "No cookies found in the browser. " +
                "Please open Settings → Network → Cookies, tap a profile, " +
                "then tap 'Generate cookies' and log in to the website."
            )
        }

        val seen = HashSet<String>() // deduplication key: "domain|name"
        val cookies = mutableListOf<Cookie>()

        for (profile in profiles) {

            // ------------------------------------------------------------------
            // Manual cookie path: the user pasted cookies directly into the
            // profile. Parse them and skip the CookieManager lookup entirely.
            // ------------------------------------------------------------------
            if (profile.content.isNotEmpty()) {
                val manual = parseCookieContent(SiteAccess.currentAddress(profile.url), profile.content)
                if (manual.isNotEmpty()) {
                    manual.forEach { c ->
                        val key = "${c.domain}|${c.name}"
                        if (seen.add(key)) cookies.add(c)
                    }
                    Log.d(TAG, "Profile '${profile.url}': using ${manual.size} manual cookie(s)")
                    continue // skip CookieManager for this profile
                }
                Log.w(TAG, "Profile '${profile.url}': content is set but parsing returned 0 cookies")
            }

            // ------------------------------------------------------------------
            // Automatic path: read cookies from the in-app WebView's CookieManager.
            // ------------------------------------------------------------------
            // Normalise to HTTPS. CookieManager.getCookie() with an http:// URL silently
            // omits all Secure-flagged cookies. Facebook session cookies (c_user, xs),
            // Instagram session cookies (sessionid, csrftoken), and virtually every other
            // social-media auth cookie carry the Secure flag, so an http:// query returns
            // an empty or incomplete cookie string — causing silent auth failures.
            val rawUrl = cookieAddress(profile.url)
            val baseDomain = cookieDomain(rawUrl).ifEmpty { continue }

            for (url in cookieAddresses(rawUrl, baseDomain)) {
                // getCookie returns "name1=val1; name2=val2; ..." or null if nothing is set.
                val raw = manager.getCookie(url) ?: continue
                raw.split(";").forEach rawCookie@{ pair ->
                    val eqIdx = pair.indexOf('=')
                    if (eqIdx < 0) return@rawCookie
                    val name  = pair.substring(0, eqIdx).trim()
                    // Do NOT trim value — some cookies intentionally have leading/trailing
                    // spaces in their value, and we must preserve those exactly.
                    val value = pair.substring(eqIdx + 1)
                    if (name.isEmpty()) return@rawCookie
                    val dedupKey = "$baseDomain|$name"
                    if (seen.add(dedupKey)) {
                        cookies.add(
                            Cookie(
                                domain = baseDomain,
                                name   = name,
                                value  = value,
                                includeSubdomains = true,
                                path   = "/",
                                // CookieManager does not expose Secure, HttpOnly, or expiry —
                                // yt-dlp does not require these for authentication.
                                secure    = false,
                                expiry    = 0L,
                                isHttpOnly = false,
                            )
                        )
                    }
                }
            }
        }

        if (cookies.isEmpty()) {
            throw Exception(
                "No cookies could be retrieved for the saved profiles. " +
                "Please open the cookie browser and log in to each site again."
            )
        }

        Log.d(TAG, "getCookieListFromDatabase: extracted ${cookies.size} cookies for ${cookies.distinctBy { it.domain }.size} domain(s)")
        cookies
    }

    fun List<Cookie>.toCookiesFileContent(): String =
        this.fold(StringBuilder(COOKIE_HEADER)) { acc, cookie ->
                acc.append(cookie.toNetscapeCookieString()).append("\n")
            }
            .toString()

    /** Convenience wrapper: reads cookies and serialises them to Netscape file format. */
    fun getCookiesContentFromDatabase(): Result<String> =
        getCookieListFromDatabase().mapCatching { it.toCookiesFileContent() }

    /** For yt-dlp. assets/fast_ytdlp.py takes a number below [CONNECTIONS_AT_FIRST] as the limit. */
    internal fun connectionsOf(limit: Int): Int = if (limit > 0) limit else CONNECTIONS_AT_FIRST

    internal const val CONNECTIONS_AT_FIRST = 16

    private fun YoutubeDLRequest.enableAria2c(): YoutubeDLRequest {
        // FIX: addOption() builds a raw argv array — no shell quoting involved.
        // The old value  aria2c:"-x 8 ..."  passes literal " characters to yt-dlp.
        // Python's shlex.split() inside yt-dlp treats the whole quoted block as ONE
        // argument, so aria2c received a single malformed string, ignored all flags,
        // and fell back to single-connection mode → no speed boost + progress = -1.
        // Correct form: no quotes, values separated by spaces, each flag is its own token.
        //
        // PROTOCOL SCOPING: aria2c excels at contiguous HTTP(S)/FTP downloads but adds
        // little for fragmented DASH/HLS (e.g. YouTube high-res, live streams), where
        // yt-dlp's native --concurrent-fragments is more reliable. The same is true for every file
        // that a server sends in parts: many servers slow a connection down after the first
        // megabytes, and aria2c keeps each connection for a long piece of the file. See
        // assets/fast_ytdlp.py, which leaves aria2c what cannot be loaded in parts. We restrict
        // aria2c to direct protocols only and let native handle fragmented streams, so
        // both paths can run their respective parallelism (see the call site).
        //
        // aria2c args:
        // -x N  = max N connections per server, the same number as for downloads without aria2c
        // -s N  = split download into N parallel streams
        // -k 1M = minimum chunk size 1 MB (allows aggressive splitting; aria2 default 20M)
        // --file-allocation=none   = no preallocation (faster on Android / SAF temp dirs)
        // --max-tries / --retry-wait = resilience against transient network errors
        // --timeout / --connect-timeout = a connection that hangs is replaced after seconds. With
        //   aria2's own 60 s, a download stood at 99% for a minute
        // --console-log-level=warn = keep logs clean without breaking progress parsing
        // aria2 refuses more than 16 connections.
        val connections = connectionsOf(PreferenceUtil.connectionLimit).coerceAtMost(16)
        // yt-dlp only knows the names "http" and "ftp", which include https and ftps. With any other
        // name it takes the whole text as a program, does not find it and silently ignores it.
        val certificates =
            context.noBackupFilesDir.resolve(
                "youtubedl-android/packages/python/usr/etc/tls/cert.pem"
            )
        return this.addOption("--downloader", "http,ftp:libaria2c.so")
            .addOption(
                "--external-downloader-args",
                "aria2c:-x $connections -s $connections -k 1M " +
                    // youtubedl-android adds these two itself only when all protocols use aria2c.
                    "--summary-interval=1 --ca-certificate=${certificates.absolutePath} " +
                    "--file-allocation=none --timeout=15 --connect-timeout=10 --max-tries=10 " +
                    "--retry-wait=2 --console-log-level=warn",
            )
    }

    /**
     * "All languages" would include the chat of a live stream, which takes longer than the video.
     */
    internal fun withoutLiveChat(languages: String): String =
        if (languages.contains(LIVE_CHAT)) languages else "$languages,-$LIVE_CHAT"

    /**
     * Resilience options applied to actual downloads so a single transient failure
     * (network blip, slow extractor, busy storage, rate-limit) retries instead of
     * aborting. Reliable downloads across the many sites yt-dlp supports.
     *
     * NOTE: the retry COUNTS below match yt-dlp's current defaults (retries=10,
     * fragment-retries=10, file-access-retries=3, extractor-retries=3). They are set
     * explicitly so behaviour is stable even if upstream defaults change.
     *
     * The real value-add is the BACK-OFF: by default yt-dlp sleeps 0s between retries,
     * which hammers a struggling/rate-limiting server (HTTP 429) and often escalates
     * into a temporary ban. Exponential back-off (1s, 2s, 4s … capped) lets the server
     * recover and dramatically improves success on rate-limited / flaky sites.
     *
     * Intentionally NOT applied to info-probe requests, which use their own tolerant
     * but faster policy (see getPlaylistOrVideoInfo / fetchVideoInfoFromUrl).
     */
    private fun YoutubeDLRequest.enableRetryOptions(): YoutubeDLRequest =
        this.addOption("--retries", "10")
            .addOption("--fragment-retries", "10")
            .addOption("--extractor-retries", "3")
            .addOption("--file-access-retries", "3")
            // HTTP request back-off: exponential starting at 1s, capped at 120s.
            .addOption("--retry-sleep", "exp=1:120")
            // Fragment back-off: exponential starting at 1s, capped at 60s.
            .addOption("--retry-sleep", "fragment:exp=1:60")

    private fun YoutubeDLRequest.addOptionsForVideoDownloads(
        downloadPreferences: DownloadPreferences,
        videoInfo: VideoInfo,
    ): YoutubeDLRequest =
        this.apply {
            downloadPreferences.run {
                addOption("--add-metadata")
                addOption("--no-embed-info-json")
                if (formatIdString.isNotEmpty()) {
                    addOption("-f", formatIdString)
                    if (mergeAudioStream) {
                        addOption("--audio-multistreams")
                    }
                } else {
                    chooseFormat(this)
                }

                if (downloadSubtitle) {
                    if (autoSubtitle) {
                        addOption("--write-auto-subs")
                    }
                    subtitleLanguage
                        .takeIf { it.isNotEmpty() }
                        ?.let { addOption("--sub-langs", withoutLiveChat(it)) }
                    // Without this, turning on automatic captions would leave out the real ones.
                    addOption("--write-subs")
                    if (embedSubtitle) {
                        addOption("--embed-subs")
                        if (!keepSubtitle) addOption("--compat-options", "no-keep-subs")
                    }
                    when (convertSubtitle) {
                        CONVERT_ASS -> addOption("--convert-subs", "ass")
                        CONVERT_SRT -> addOption("--convert-subs", "srt")
                        CONVERT_VTT -> addOption("--convert-subs", "vtt")
                        CONVERT_LRC -> addOption("--convert-subs", "lrc")
                        else -> {}
                    }
                }
                if (mergeToMkv) {
                    addOption("--remux-video", "mkv")
                    addOption("--merge-output-format", "mkv")
                } else {
                    if (videoInfo.fitsInMp4()) addOption("--remux-video", REMUX_TO_MP4)
                    addOption("--merge-output-format", "mp4")
                }
                if (embedThumbnail) {
                    addOption("--embed-thumbnail")
                }
                if (videoClips.isEmpty()) addOption("--embed-chapters")
            }
        }

    /** Sound files stay as they are. A SoundCloud track is no video, even with type "Video". */
    private const val REMUX_TO_MP4 =
        "mp3>mp3/m4a>m4a/aac>aac/opus>opus/ogg>ogg/wav>wav/flac>flac/mp4"

    /** ffmpeg cannot write these older web codecs to MP4, which would fail a finished download. */
    internal fun VideoInfo.fitsInMp4(): Boolean =
        (listOf(vcodec) + requestedFormats.orEmpty().map { it.vcodec }).none {
            it != null && (it.startsWith("vp8") || it.startsWith("theora"))
        }

    /**
     * What "-S" gets for a sound file. The language is first: a video can have its original sound
     * and dubbed ones, and a dubbed one can be closer to the wanted bitrate.
     */
    @CheckResult
    private fun DownloadPreferences.toAudioFormatSorter(): String {
        if (!useCustomAudioPreset) return "lang"
        // The dialog does not offer the other two settings while a conversion is chosen.
        if (convertAudio) {
            return if (audioConvertFormat == CONVERT_M4A) "lang,acodec:aac" else "lang"
        }
        val format =
            when (audioFormat) {
                M4A -> "acodec:aac"
                OPUS -> "acodec:opus"
                else -> ""
            }
        val quality =
            when (audioQuality) {
                HIGH -> "abr~192"
                MEDIUM -> "abr~128"
                LOW -> "abr~64"
                ULTRA_LOW -> "abr~32"
                else -> ""
            }
        return connectWithDelimiter("lang", format, quality, delimiter = ",")
    }

    /**
     * What "-S" gets for a video. The user's fields come before all of yt-dlp's own, so with the
     * codec first, AV1 in 1080p would win over VP9 in 2160p.
     */
    @CheckResult
    /**
     * "proto" puts a file before a stream (HLS) of the same video. A stream comes in many small
     * pieces and is slower. YouTube has some codecs only as a stream, so by codec the stream won.
     */
    private fun DownloadPreferences.toVideoFormatSorter(): String {
        val resolution =
            when (videoResolution) {
                1 -> "res:2160"
                2 -> "res:1440"
                3 -> "res:1080"
                4 -> "res:720"
                5 -> "res:480"
                6 -> "res:360"
                7 -> "+res"
                else -> "res"
            }
        return when (videoFormat) {
            // Every device plays these. They are only a preference: without them, another one is taken.
            FORMAT_COMPATIBILITY -> "vcodec:h264,$resolution,acodec:aac"
            FORMAT_QUALITY ->
                "$resolution,fps,proto,vcodec:${if (supportAv1HardwareDecoding) "av01" else "vp9.2"}"
            else -> "$resolution,fps,proto"
        }
    }

    /**
     * The original sound, else the one that the site plays by default, else the best one. Without
     * languages, both conditions fail and the last choice counts.
     */
    private const val VIDEO_WITH_ORIGINAL_SOUND =
        "bv*+ba[language_preference>=10]/bv*+ba[language_preference>=5]/bv*+ba/b"

    /**
     * The formats that the user has picked. A site can refuse one of them although it is in its
     * list. Then another one with the same picture size and the same sound is taken.
     */
    internal fun formatSelector(formats: List<Format>): String {
        val picked = formats.joinToString(separator = "+") { it.formatId.toString() }
        val video = formats.firstOrNull { it.containsVideo() }
        val sounds = formats.filter { it.isAudioOnly() }
        val sound =
            listOfNotNull(
                    sounds.firstOrNull()?.language?.takeIf(languageCode::matches)?.let {
                        "ba[language=$it]"
                    },
                    "ba[language_preference>=10]",
                    "ba[language_preference>=5]",
                    "ba",
                )
                .joinToString(separator = "/")
        if (formats.isEmpty()) return picked
        if (video == null) return "$picked/$sound/b"
        val height = video.height?.toInt() ?: return "$picked/$VIDEO_WITH_ORIGINAL_SOUND"
        val pictures = "bv[height=$height][ext=${video.ext}]/bv[height=$height]/bv[height<=$height]"
        val whole = "b[height<=$height]/b"
        // It has its own sound, or the user wants none.
        if (sounds.isEmpty())
            return if (video.containsAudio()) "$picked/$whole/($pictures)+($sound)"
            else "$picked/$pictures/$whole"
        val pickedSounds = sounds.joinToString(separator = "+") { it.formatId.toString() }
        return "$picked/($pictures)+$pickedSounds/(${video.formatId}/$pictures)+($sound)/$whole"
    }

    /** True if one of the picked formats may not work yet. See [Format.needsTesting]. */
    internal fun VideoInfo.isUntested(formatSelector: String): Boolean {
        val picked = formatSelector.substringBefore('/').split('+')
        return formats.orEmpty().any { it.needsTesting == true && it.formatId in picked }
    }

    private val languageCode = Regex("[A-Za-z0-9-]+")

    /** Which format yt-dlp takes when the user has not picked one. */
    private fun YoutubeDLRequest.chooseFormat(preferences: DownloadPreferences) =
        with(preferences) {
            addOption("-f", if (extractAudio) "ba/b" else VIDEO_WITH_ORIGINAL_SOUND)
            val ownFields = YtDlpText.sortingFields(sortingFields)
            val isUsed =
                formatSorting && ownFields.isNotEmpty() && YtDlpText.isSortingValid(ownFields)
            addOption("-S", if (isUsed) ownFields else toFormatSorter())
        }

    /** The preset in the words of yt-dlp. */
    @CheckResult
    fun DownloadPreferences.toFormatSorter(): String =
        if (extractAudio) toAudioFormatSorter() else toVideoFormatSorter()

    /** Writes only the subtitles with these [codes]. A whole playlist takes them from the settings. */
    private fun YoutubeDLRequest.addOptionsForSubtitles(
        preferences: DownloadPreferences,
        codes: Set<String>,
    ) {
        addOption("--skip-download")
        addOption("--ignore-no-formats-error")
        // Otherwise yt-dlp ends without saying what was wrong with a subtitle.
        if (codes.isNotEmpty()) addOption("--abort-on-error")
        addOption("--write-subs")
        addOption("--write-auto-subs")
        addOption(
            "--sub-langs",
            if (codes.isNotEmpty()) subtitleOption(codes)
            else withoutLiveChat(preferences.subtitleLanguage),
        )
        // YouTube refuses many of them in a row. The next try goes on with those that are missing.
        addOption("--no-overwrites")
        if (codes.size > 5) addOption("--sleep-subtitles", 1)
        val extension =
            when (preferences.convertSubtitle) {
                CONVERT_ASS -> "ass"
                CONVERT_SRT -> "srt"
                CONVERT_VTT -> "vtt"
                CONVERT_LRC -> "lrc"
                else -> return
            }
        // YouTube has SRT itself. Converted captions would show each line twice there.
        addOption("--sub-format", "$extension/srt/vtt/ass/ttml/best")
        addOption("--convert-subs", extension)
    }

    private fun noSubtitlesMessage(videoInfo: VideoInfo, languages: String): String {
        val names = videoInfo.subtitleNames()
        return if (names.isEmpty()) context.getString(R.string.no_subtitles)
        else
            context.getString(
                R.string.no_subtitles_in_languages,
                languageNames(languages, context.getString(R.string.subtitles_video_language)),
                names.take(MAX_NAMES).joinToString() + if (names.size > MAX_NAMES) ", …" else "",
            )
    }

    private const val MAX_NAMES = 12

    private fun refusedMessage(videoInfo: VideoInfo, codes: Set<String>, error: String): String =
        context.getString(
            if (codes.any(videoInfo::isTranslatedByMachine)) R.string.translated_subtitles_refused
            else R.string.subtitles_refused,
            videoInfo.namesOfSubtitles(codes),
            // The card would show a line with this word instead of the message.
        ) + "\n\n" + error.replace("ERROR: ", "").trim()

    private fun YoutubeDLRequest.addOptionsForAudioDownloads(
        preferences: DownloadPreferences,
        playlistTitle: String?,
        playlistItem: Int,
        song: SongDetails?,
    ): YoutubeDLRequest =
        this.apply {
            with(preferences) {
                addOption("-x")

                if (downloadSubtitle) {
                    addOption("--write-subs")

                    if (autoSubtitle) {
                        addOption("--write-auto-subs")
                    }
                    subtitleLanguage
                        .takeIf { it.isNotEmpty() }
                        ?.let { addOption("--sub-langs", withoutLiveChat(it)) }
                    when (convertSubtitle) {
                        CONVERT_ASS -> addOption("--convert-subs", "ass")
                        CONVERT_SRT -> addOption("--convert-subs", "srt")
                        CONVERT_VTT -> addOption("--convert-subs", "vtt")
                        CONVERT_LRC -> addOption("--convert-subs", "lrc")
                        else -> {}
                    }
                }
                if (formatIdString.isNotEmpty()) {
                    addOption("-f", formatIdString)
                    if (mergeAudioStream) {
                        addOption("--audio-multistreams")
                    }
                } else {
                    chooseFormat(preferences)
                    // Conversion belongs to the custom preset. "Best quality" keeps the original.
                    if (useCustomAudioPreset && convertAudio) {
                        when (audioConvertFormat) {
                            CONVERT_MP3 -> {
                                addOption("--audio-format", "mp3")
                                // About 190 kbit/s. The default, 5, is audibly worse than the source.
                                addOption("--audio-quality", "2")
                            }

                            CONVERT_M4A -> {
                                addOption("--audio-format", "m4a")
                            }
                        }
                    }
                }

                // What was entered by hand is wanted in the file.
                if (embedMetadata || this.song != null) {
                    addOption("--embed-metadata")
                    addOption("--embed-thumbnail")
                    val cover =
                        song?.usableCover
                            ?: if (cropArtwork) SongDetails.Cover.Square else SongDetails.Cover.Original
                    // Both changes happen while converting, so a JPG has to be converted as well.
                    addOption(
                        "--convert-thumbnails",
                        if (cover == SongDetails.Cover.Original) "jpg" else "jpg>png/jpg",
                    )
                    when (cover) {
                        SongDetails.Cover.Original -> {}
                        SongDetails.Cover.Square -> addOption("--ppa", CROP_ARTWORK_PPA)
                        SongDetails.Cover.Own ->
                            ownCoverArguments(song!!.ownCover).forEach { addOption("--ppa", it) }
                    }
                }
                addOption("--parse-metadata", "%(release_year,upload_date|)s:%(meta_date)s")

                if (playlistItem != 0 && !playlistTitle.isNullOrEmpty()) {
                    // The item is downloaded by its own link, so yt-dlp does not know the playlist.
                    // It writes "NA" for a missing album, which is replaced by the playlist title.
                    addOption("--parse-metadata", "%(album)s:%(meta_album)s")
                    addCommands(
                        listOf("--replace-in-metadata", "meta_album", "^NA$", playlistTitle.asReplacement())
                    )
                    addOption("--parse-metadata", "%(track_number|$playlistItem)s:%(meta_track)s")
                } else {
                    addOption("--parse-metadata", "%(album,title)s:%(meta_album)s")
                }
            }
        }

    @CheckResult
    fun writeDocsTextFile(videoInfo: VideoInfo): Result<String> = runCatching {
        val safeTitle = FileUtil.safeFileName(videoInfo.title)
        val docsDir = FileUtil.getDocsDirectory()
        val file = File(docsDir, "$safeTitle - Info.txt")
        val content = buildString {
            appendLine("═══════════════════════════════════════")
            appendLine("  VIDEO INFORMATION")
            appendLine("═══════════════════════════════════════")
            appendLine()
            appendLine("Title:")
            appendLine(videoInfo.title)
            appendLine()
            videoInfo.uploader?.let {
                appendLine("Uploader:")
                appendLine(it)
                appendLine()
            }
            videoInfo.uploadDate?.let {
                appendLine("Upload Date:")
                appendLine(it)
                appendLine()
            }
            videoInfo.duration?.let { sec ->
                val minutes = (sec / 60).toInt()
                val seconds = (sec % 60).toInt()
                appendLine("Duration:")
                appendLine("${minutes}m ${seconds}s")
                appendLine()
            }
            videoInfo.webpageUrl?.let {
                appendLine("URL:")
                appendLine(it)
                appendLine()
            }
            val tags = videoInfo.tags
            if (!tags.isNullOrEmpty()) {
                appendLine("Tags:")
                tags.forEach { tag -> appendLine("  • $tag") }
                appendLine()
            }
            val desc = videoInfo.description
            if (!desc.isNullOrBlank()) {
                appendLine("Description:")
                appendLine(desc)
                appendLine()
            }
            appendLine("═══════════════════════════════════════")
            appendLine("  Generated by Seal Plus")
            appendLine("═══════════════════════════════════════")
        }
        FileUtil.writeContentToFile(content, file)
        context.makeToast(R.string.docs_saved)
        file.absolutePath
    }

    /** The files of one download belong together, if it is not a part of something larger. */
    private fun DownloadGroup?.orOneOf(
        files: List<String>,
        preferences: DownloadPreferences,
        videoInfo: VideoInfo,
    ): DownloadGroup? =
        when {
            this != null || files.size < 2 -> this
            preferences.splitByChapter ->
                DownloadGroup.create(DownloadGroup.Kind.Chapters, videoInfo.title)
            preferences.videoClips.size > 1 ->
                DownloadGroup.create(DownloadGroup.Kind.Clips, videoInfo.title)
            else -> null
        }

    private fun insertInfoIntoDownloadHistory(
        videoInfo: VideoInfo,
        filePaths: List<String>,
        group: DownloadGroup?,
        downloadTimeMillis: Long = -1L,
        averageSpeedBytesPerSec: Long = -1L,
    ): List<String> {
        val entries =
            filePaths.map {
                videoInfo
                    .toDownloadedVideoInfo(
                        videoPath = it,
                        downloadTimeMillis = downloadTimeMillis,
                        averageSpeedBytesPerSec = averageSpeedBytesPerSec,
                    )
                    .withGroup(group)
            }
        DatabaseUtil.insertInfo(*entries.toTypedArray())
        return filePaths
    }

    private fun VideoInfo.toDownloadedVideoInfo(
        id: Int = 0,
        videoPath: String,
        downloadTimeMillis: Long = -1L,
        averageSpeedBytesPerSec: Long = -1L,
    ): DownloadedVideoInfo =
        this.run {
            DownloadedVideoInfo(
                id = id,
                videoTitle = title,
                // Direct files have no uploader; fall back to the site name instead of "null".
                videoAuthor =
                    uploader ?: channel ?: uploaderId
                        ?: Uri.parse(webpageUrl ?: originalUrl ?: "").host?.removePrefix("www.")
                        ?: "",
                videoUrl = webpageUrl ?: originalUrl ?: "",
                // Site thumbnail when there is one, otherwise a frame taken from the saved file.
                thumbnailUrl =
                    thumbnail.toHttpsUrl().takeIf { it.isNotBlank() }
                        ?: pictureOf(videoPath)
                        ?: "",
                videoPath = videoPath,
                videoId = this.id,
                extractor = extractorKey,
                downloadTimeMillis = downloadTimeMillis,
                averageSpeedBytesPerSec = averageSpeedBytesPerSec,
            )
        }

    private fun pictureOf(path: String): String? =
        when {
            FileKind.of(path) == FileKind.Image ->
                if (path.startsWith("content://")) path else Uri.fromFile(File(path)).toString()
            // Only these can have one. A large archive would be searched for it.
            FileKind.of(path).isPlainFile -> null
            else -> saveLocalThumbnail(path)
        }

    /** Each file with its own name. */
    private fun insertSplitChapterIntoHistory(
        videoInfo: VideoInfo,
        filePaths: List<String>,
        group: DownloadGroup?,
        downloadTimeMillis: Long = -1L,
        averageSpeedBytesPerSec: Long = -1L,
    ): List<String> {
        val entries =
            filePaths.map {
                videoInfo
                    .toDownloadedVideoInfo(
                        videoPath = it,
                        downloadTimeMillis = downloadTimeMillis,
                        averageSpeedBytesPerSec = averageSpeedBytesPerSec,
                    )
                    .copy(videoTitle = it.getFileName())
                    .withGroup(group)
            }
        DatabaseUtil.insertInfo(*entries.toTypedArray())
        return filePaths
    }

    /** Bytes per second, or -1. [oldBytes] were already there from before a pause. */
    internal fun averageSpeed(newBytes: Long, oldBytes: Long, millis: Long): Long =
        if (millis > 0 && newBytes > oldBytes) (newBytes - oldBytes) * 1000 / millis else -1L

    /** A file that is not complete has its full size from the beginning. A list next to it says more. */
    internal fun File.sizeOfAllFiles(): Long =
        walkTopDown()
            .filter { it.isFile && !it.name.endsWith(".part$PARTS_LIST") }
            .sumOf { file ->
                val list = File(file.path + PARTS_LIST)
                if (!list.isFile) file.length()
                // The size in 20 digits and a line break, then "1" for each part that is there.
                else minOf(list.readText().drop(21).count { it == '1' } * PART_SIZE, file.length())
            }

    // See assets/fast_ytdlp.py
    private const val PARTS_LIST = "-done"
    private const val PART_SIZE = 2L * 1024 * 1024

    /**
     * Options for YouTube only. yt-dlp keeps just the last "--extractor-args" of a site, so all of
     * them have to be in one text.
     *
     * YouTube refuses some links of the "visionos" client at random (yt-dlp issue 18323). With
     * [avoidRefusedClient], yt-dlp gets the links from its other clients.
     */
    internal fun DownloadPreferences.youtubeArguments(avoidRefusedClient: Boolean): String? =
        listOfNotNull(
                "skip=translated_subs"
                    .takeIf { (autoSubtitle || subtitlesOnly) && !autoTranslatedSubtitles },
                "player_client=default,-visionos".takeIf { avoidRefusedClient },
            )
            .takeIf { it.isNotEmpty() }
            ?.joinToString(separator = ";", prefix = "youtube:")

    /**
     * @param isWanted false once the user has paused or canceled the download
     * @param onLateSubtitles gets the subtitles that YouTube does not send yet
     * @param group what the download is a part of
     */
    @CheckResult
    fun downloadVideo(
        videoInfo: VideoInfo? = null,
        playlistUrl: String = "",
        playlistItem: Int = 0,
        taskId: String,
        downloadPreferences: DownloadPreferences,
        avoidRefusedClient: Boolean = false,
        isWanted: () -> Boolean = { true },
        onLateSubtitles: (Set<String>) -> Unit = {},
        group: DownloadGroup? = null,
        progressCallback: ((Float, Long, String) -> Unit)?,
    ): Result<List<String>> {
        if (videoInfo == null)
            return Result.failure(Throwable(context.getString(R.string.fetch_info_error_msg)))

        with(downloadPreferences) {
            // A video inside a post with several videos has no link of its own. Its page link is
            // the whole post, so the item number has to select it.
            val needsPlaylistUrl =
                playlistItem != 0 && playlistUrl.isNotEmpty() && videoInfo.originalUrl == null
            val url =
                if (needsPlaylistUrl) playlistUrl
                else
                    videoInfo.originalUrl
                        ?: videoInfo.webpageUrl
                        ?: return Result.failure(
                            Throwable(context.getString(R.string.fetch_info_error_msg))
                        )
            runCatching { requireNetworkOf(url) }.onFailure { return Result.failure(it) }
            val isWholePlaylist = videoInfo.type == "playlist"
            val song = if (subtitlesOnly) null else songOf(videoInfo)
            val subtitleCodes =
                if (subtitlesOnly && !isWholePlaylist)
                    videoInfo.subtitlesToDownload(subtitleLanguage, autoSubtitle, autoTranslatedSubtitles)
                else emptySet()
            // Without any list, the task may come from an earlier version. yt-dlp then looks itself.
            val hasSubtitleList = videoInfo.subtitles.isNotEmpty() || videoInfo.automaticCaptions.isNotEmpty()
            if (subtitlesOnly && !isWholePlaylist && subtitleCodes.isEmpty() && hasSubtitleList) {
                return Result.failure(Throwable(noSubtitlesMessage(videoInfo, subtitleLanguage)))
            }
            val tempDir = FileUtil.getTaskTempDir(taskId)
            // yt-dlp writes the final path of each saved file here.
            val savedPaths = File(context.cacheDir, "saved-${tempDir.name}.txt").apply { delete() }
            val savedInfo =
                if (needsPlaylistUrl || avoidRefusedClient) null else savedVideoInfo.find(videoInfo)
            val request =
                if (savedInfo == null) YoutubeDLRequest(url)
                else
                    YoutubeDLRequest(emptyList<String>())
                        .addOption("--load-info-json", savedInfo.absolutePath)
                        .apply {
                            // yt-dlp drops the marks of streams that may not work when it loads.
                            if (!subtitlesOnly && videoInfo.isUntested(formatIdString)) {
                                addOption("--check-formats")
                            }
                        }
            val pathBuilder = StringBuilder()
            val outputBuilder = StringBuilder()
            // Index 0 = start time ms, index 1 = end time ms
            var leftOut = emptySet<String>()
            val downloadTiming = LongArray(2)
            // What an earlier run has left. "Resume" does not download it again.
            val oldBytes = tempDir.sizeOfAllFiles()
            fun averageSpeedOf(savedFiles: List<File>) =
                averageSpeed(
                    newBytes =
                        if (sdcard) tempDir.sizeOfAllFiles() else savedFiles.sumOf { it.length() },
                    oldBytes = oldBytes,
                    // A converted file has another size than what was downloaded.
                    millis =
                        if (extractAudio && useCustomAudioPreset && convertAudio) 0
                        else downloadTiming[1] - downloadTiming[0],
                )
            // After "Resume", only the time of the last part is known.
            fun downloadTime() =
                if (downloadTiming[0] > 0L && oldBytes == 0L) downloadTiming[1] - downloadTiming[0]
                else -1L

            request.apply {
                    addOption("--no-mtime")
                    addOption("--continue")
                    // Hundreds of lines per second would only cost speed. The app shows five.
                    addOption("--progress-delta", "0.1")
                    enableRetryOptions()
                    //                addOption("-v")
                    addBrowserHeaders(this@with, url)
                    addSiteAccess(url)
                    if (cookies) {
                        // runCatching inside apply (which is inline) lets us use return
                        // to surface cookie-setup failures as Result.failure — the non-local
                        // return is valid here because apply is an inline function.
                        runCatching { enableCookies(userAgentString, url) }
                            .onFailure { cookieErr -> return Result.failure(cookieErr) }
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    if (forceIpv4) {
                        addOption("-4")
                    }
                    if (noCheckCertificate) {
                        addOption("--no-check-certificate")
                    }
                    if (debug) {
                        addOption("-v")
                    }
                    // The archive is about videos. The one that belongs to the subtitles is often there.
                    if (useDownloadArchive && !subtitlesOnly) {
                        val archiveFile = context.getArchiveFile()
                        // Written by yt-dlp as "youtube dQw4w9WgXcQ".
                        val archiveTarget = "${videoInfo.extractorKey.lowercase()} ${videoInfo.id}"
                        val alreadyDownloaded = archiveFile.exists() &&
                            archiveFile.bufferedReader().useLines { lines ->
                                lines.any { it.trimEnd() == archiveTarget }
                            }
                        if (alreadyDownloaded) {
                            return Result.failure(
                                YoutubeDLException(
                                    context.getString(R.string.download_archive_error)
                                )
                            )
                        } else {
                            useDownloadArchive()
                        }
                    }

                    if (rateLimit && maxDownloadRate.isNumberInRange(1, 1000000)) {
                        addOption("-r", "${maxDownloadRate}K")
                    }

                    if (needsPlaylistUrl) {
                        addOption("--playlist-items", playlistItem)
                    } else {
                        addOption("--no-playlist")
                    }
                    // A video that is read by its own link does not know its place in the playlist, but
                    // the file name can ask for it.
                    if (playlistItem != 0 && !needsPlaylistUrl) {
                        setField("playlist_index", playlistItem.toString())
                        videoInfo.playlist?.let {
                            setField("playlist", it)
                            setField("playlist_title", it)
                        }
                    }
                    val playlistTitle =
                        when {
                            playlistItem != 0 -> videoInfo.playlist
                            // The link of a playlist, downloaded as a whole.
                            isWholePlaylist -> videoInfo.title
                            else -> null
                        }
                    if (subdirectoryPlaylistTitle && !playlistTitle.isNullOrEmpty()) {
                        outputBuilder.append(FileUtil.safeFileName(playlistTitle)).append('/')
                    }

                    // aria2c is scoped to contiguous protocols (see enableAria2c), so
                    // concurrent fragments can run alongside it for DASH/HLS streams.
                    if (aria2c && !subtitlesOnly) enableAria2c()
                    // yt-dlp limits each thread by itself, so 8 threads would be 8 times too fast.
                    if (concurrentFragments > 1 && !rateLimit) {
                        addOption("--concurrent-fragments", concurrentFragments)
                    }

                    val isAudioDownload = extractAudio

                    // For assets/fast_ytdlp.py: the video does not wait for what YouTube sends later.
                    if (downloadSubtitle && !subtitlesOnly && !extractAudio && !needsPlaylistUrl && !isWholePlaylist) {
                        addOption("--extractor-args", "seal:subtitles=later")
                    }

                    if (subtitlesOnly) {
                        // Next to the video and with its name, a player finds them by itself.
                        if (privateDirectory) pathBuilder.append(App.privateDownloadDir)
                        else pathBuilder.append(videoDownloadDir)
                        addOptionsForSubtitles(downloadPreferences, subtitleCodes)
                    } else if (isAudioDownload) {
                        if (privateDirectory) pathBuilder.append(App.privateDownloadDir)
                        else pathBuilder.append(audioDownloadDir)
                        addOptionsForAudioDownloads(
                            preferences = downloadPreferences,
                            playlistTitle = videoInfo.playlist,
                            playlistItem = playlistItem,
                            song = song,
                        )
                    } else {
                        if (privateDirectory) pathBuilder.append(App.privateDownloadDir)
                        else pathBuilder.append(videoDownloadDir)
                        addOptionsForVideoDownloads(downloadPreferences, videoInfo)
                    }
                    // ffmpeg cuts the clips out while it downloads.
                    addCountryAccess(url, needsHttp = videoClips.isNotEmpty())
                    youtubeArguments(avoidRefusedClient)?.let { addOption("--extractor-args", it) }
                    if (sponsorBlock && !subtitlesOnly) {
                        // An empty value is dropped, and yt-dlp would take the next option instead.
                        addOption(
                            "--sponsorblock-remove",
                            YtDlpText.sponsorBlockCategories(sponsorBlockCategory),
                        )
                    }

                    if (createThumbnail && !subtitlesOnly) {
                        addOption("--write-thumbnail")
                        addOption("--convert-thumbnails", "png")
                    }
                    if (subdirectoryExtractor) {
                        pathBuilder.append("/${videoInfo.extractorKey}")
                    }

                    // yt-dlp does not tell where it has saved subtitles. Here they are found.
                    val staysInTempDir = sdcard || subtitlesOnly
                    if (staysInTempDir) {
                        addOption("-P", tempDir.absolutePath)
                    } else {
                        addOption("-P", pathBuilder.toString())
                    }

                    videoClips.forEach {
                        addOption(
                            "--download-sections",
                            "*%d-%d".format(locale = Locale.US, it.start, it.end),
                        )
                    }
                    if (song != null) {
                        addSongDetails(song, outputTemplate, isInPlaylist = playlistItem != 0)
                    } else if (newTitle.isNotEmpty()) {
                        addCommands(
                            listOf("--replace-in-metadata", "title", ".+", newTitle.asReplacement())
                        )
                    }
                    if (!staysInTempDir) {
                        addOption("-P", "temp:" + tempDir.absolutePath)
                        addCommands(
                            listOf("--print-to-file", "after_move:filepath", savedPaths.absolutePath)
                        )
                    }

                    if (splitByChapter) {
                        addOption("-o", OUTPUT_TEMPLATE_CHAPTERS)
                        addOption("--split-chapters")
                    }

                    val output =
                        if (splitByChapter) {
                            OUTPUT_TEMPLATE_SPLIT
                        } else if (videoClips.isEmpty()) {
                            if (song == null) outputTemplate
                            else {
                                val folder = File(pathBuilder.toString(), outputBuilder.toString())
                                songTemplate(outputTemplate, song, folder.takeUnless { sdcard }, taskId)
                            }
                        } else {
                            OUTPUT_TEMPLATE_CLIPS
                        }

                    addOption("-o", outputBuilder.append(output.withShortId(videoInfo.id)).toString())

                    for (s in SiteAccess.withoutSecrets(buildCommand())) Log.d(TAG, s)
                }
                .runCatching {
                    runBlocking { App.librariesReady.await() }
                    FastYtDlp.prepare(context)
                    val dlStartTime = System.currentTimeMillis()
                    execute(request = this, processId = taskId, callback = progressCallback)
                        .also {
                            downloadTiming[0] = dlStartTime
                            downloadTiming[1] = System.currentTimeMillis()
                            leftOut = refusedSubtitles(it.out)
                            lateSubtitles(it.out).takeIf { late -> late.isNotEmpty() }?.let(onLateSubtitles)
                        }
                }
                .onFailure { th ->
                    val message = th.message.orEmpty()
                    if (
                        sponsorBlock &&
                            message.contains("Unable to communicate with SponsorBlock API")
                    ) {
                        // The error comes before the file is put together. What is downloaded so
                        // far stays in the temp folder, so this only finishes the work.
                        return downloadVideo(
                            videoInfo = videoInfo,
                            playlistUrl = playlistUrl,
                            playlistItem = playlistItem,
                            taskId = taskId,
                            downloadPreferences = copy(sponsorBlock = false),
                            avoidRefusedClient = avoidRefusedClient,
                            isWanted = isWanted,
                            onLateSubtitles = onLateSubtitles,
                            group = group,
                            progressCallback = progressCallback,
                        )
                    }
                    if (!subtitlesOnly && downloadSubtitle && message.contains(SUBTITLE_ERROR)) {
                        // Only a yt-dlp without the changes of the app gives up the video for this.
                        context.makeToast(R.string.subtitles_left_out)
                        return downloadVideo(
                            videoInfo = videoInfo,
                            playlistUrl = playlistUrl,
                            playlistItem = playlistItem,
                            taskId = taskId,
                            downloadPreferences = copy(downloadSubtitle = false),
                            avoidRefusedClient = avoidRefusedClient,
                            isWanted = isWanted,
                            onLateSubtitles = onLateSubtitles,
                            group = group,
                            progressCallback = progressCallback,
                        )
                    }
                    val wasPhone = cookies && userAgentString.isNotEmpty() && SiteAccess.mayBePhone(url)
                    if (wasPhone && SiteAccess.isUnknownPage(message) && SiteAccess.setDesktopOnly(url)) {
                        return downloadVideo(
                            videoInfo = videoInfo,
                            playlistUrl = playlistUrl,
                            playlistItem = playlistItem,
                            taskId = taskId,
                            downloadPreferences = this,
                            avoidRefusedClient = avoidRefusedClient,
                            isWanted = isWanted,
                            onLateSubtitles = onLateSubtitles,
                            group = group,
                            progressCallback = progressCallback,
                        )
                    }
                    val newTemplate = outputTemplate.withCopyNumber()
                    if (isUnreadableOldFile(message) && newTemplate != outputTemplate) {
                        return downloadVideo(
                            videoInfo = videoInfo,
                            playlistUrl = playlistUrl,
                            playlistItem = playlistItem,
                            taskId = taskId,
                            downloadPreferences = copy(outputTemplate = newTemplate),
                            avoidRefusedClient = avoidRefusedClient,
                            isWanted = isWanted,
                            onLateSubtitles = onLateSubtitles,
                            group = group,
                            progressCallback = progressCallback,
                        )
                    }
                    val isPlaylistError = isWholePlaylist && th !is YoutubeDL.CanceledException
                    if (subtitlesOnly && isPlaylistError && tempDir.sizeOfAllFiles() > 0) {
                        th.printStackTrace()
                        return saveSubtitles(this, videoInfo, tempDir, pathBuilder.toString(), group)
                    }
                    // One private video in a playlist is an error, but the others are there.
                    val otherVideos =
                        if (isPlaylistError)
                            readSavedFiles(savedPaths)
                        else emptyList()
                    // With several clips, yt-dlp stopped before it downloaded the other ones.
                    val rescuedFiles =
                        otherVideos.ifEmpty {
                            if (sdcard || videoClips.size > 1) emptyList()
                            else rescueBlockedFiles(message, tempDir)
                        }
                    if (th !is YoutubeDL.CanceledException && isWanted() && CountryAccess.tryOtherWay(url, message)) {
                        savedInfo?.delete()
                        return downloadVideo(
                            videoInfo = videoInfo,
                            playlistUrl = playlistUrl,
                            playlistItem = playlistItem,
                            taskId = taskId,
                            downloadPreferences = this,
                            avoidRefusedClient = avoidRefusedClient,
                            isWanted = isWanted,
                            onLateSubtitles = onLateSubtitles,
                            group = group,
                            progressCallback = progressCallback,
                        )
                    }
                    // The run has waited already. New links would only make it wait once more.
                    if (subtitlesOnly && !isWholePlaylist && message.contains("HTTP Error 429")) {
                        val refused = refusedSubtitles(message)
                        if (refused.isNotEmpty()) {
                            savedInfo?.delete()
                            return Result.failure(Throwable(refusedMessage(videoInfo, refused, message)))
                        }
                    }
                    // Links can expire, or stop working when the phone changes its network. After
                    // "Pause" the saved info stays, so that the download continues at once.
                    val canUseNewLinks =
                        rescuedFiles.isEmpty() &&
                            th !is YoutubeDL.CanceledException &&
                            (savedInfo?.delete() == true ||
                                FastYtDlp.forgetBrokenPlayer(context, message))
                    if (canUseNewLinks && !message.contains("Postprocessing") && isWanted()) {
                        return downloadVideo(
                            videoInfo = videoInfo,
                            playlistUrl = playlistUrl,
                            playlistItem = playlistItem,
                            taskId = taskId,
                            downloadPreferences = this,
                            avoidRefusedClient = avoidRefusedClient,
                            isWanted = isWanted,
                            onLateSubtitles = onLateSubtitles,
                            group = group,
                            progressCallback = progressCallback,
                        )
                    }
                    if (rescuedFiles.isEmpty()) return Result.failure(th)
                    th.printStackTrace()
                    return onFinishDownloading(
                        preferences = this,
                        videoInfo = videoInfo,
                        taskId = taskId,
                        group = group,
                        savedFiles = rescuedFiles,
                        downloadPath = pathBuilder.toString(),
                        sdcardUri = sdcardUri,
                        downloadTimeMillis = downloadTime(),
                        averageSpeedBytesPerSec = averageSpeedOf(rescuedFiles),
                    )
                }
            savedInfo?.delete()
            if (leftOut.isNotEmpty() && isWanted()) {
                context.makeToast(
                    if (isWholePlaylist) context.getString(R.string.some_subtitles_left_out)
                    else context.getString(R.string.these_subtitles_left_out, videoInfo.namesOfSubtitles(leftOut))
                )
            }
            if (subtitlesOnly) {
                return saveSubtitles(this, videoInfo, tempDir, pathBuilder.toString(), group)
            }
            val savedFiles = readSavedFiles(savedPaths)
            return onFinishDownloading(
                preferences = this,
                videoInfo = videoInfo,
                taskId = taskId,
                group = group,
                savedFiles = savedFiles,
                downloadPath = pathBuilder.toString(),
                sdcardUri = sdcardUri,
                downloadTimeMillis = downloadTime(),
                averageSpeedBytesPerSec = averageSpeedOf(savedFiles),
            )
        }
    }

    /**
     * Downloads a file that is no video, as fast as a video and with the same "Pause". yt-dlp does
     * not know such files, so the app tells it that there is one.
     *
     * @param url what the user has chosen
     * @param firstLink where the file is, if [url] only leads there
     */
    @CheckResult
    fun downloadFile(
        url: String,
        firstLink: String = url,
        file: Task.TypeInfo.File,
        taskId: String,
        preferences: DownloadPreferences,
        isWanted: () -> Boolean = { true },
        progressCallback: ((Float, Long, String) -> Unit)?,
    ): Result<List<String>> {
        runCatching { requireNetworkOf(firstLink) }.onFailure { return Result.failure(it) }
        val tempDir = FileUtil.getTaskTempDir(taskId)
        val infoFile = File.createTempFile("file-", ".json", context.cacheDir)
        val oldBytes = tempDir.sizeOfAllFiles()
        val startTime = System.currentTimeMillis()
        var link = firstLink
        var hasNewLink = false
        try {
            while (true) {
                infoFile.writeText(infoOfFile(link, file.name, file.sizeBytes))
                val request = YoutubeDLRequest(emptyList<String>())
                try {
                    request.addOptionsForFile(infoFile, url, link, file.name, tempDir, preferences)
                    FastYtDlp.prepare(context)
                    execute(request = request, processId = taskId, callback = progressCallback)
                    break
                } catch (error: Exception) {
                    val message = error.message.orEmpty()
                    if (error is YoutubeDL.CanceledException || !isWanted()) return Result.failure(error)
                    if (CountryAccess.tryOtherWay(url, message)) continue
                    // Many links only work for some hours. The page where it was may give a new one.
                    val newLink =
                        if (hasNewLink || !isLinkRefused(message)) null
                        else runBlocking { findFileBehind(file.pageUrl.ifEmpty { url }, "", "") }
                    if (newLink == null || newLink.url == link || newLink.sizeBytes != file.sizeBytes)
                        return Result.failure(error)
                    hasNewLink = true
                    link = newLink.url
                }
            }
        } finally {
            infoFile.delete()
        }
        val millis = System.currentTimeMillis() - startTime
        val size = tempDir.sizeOfAllFiles()
        return saveFile(tempDir, file, url, preferences, millis.takeIf { oldBytes == 0L } ?: -1L) {
            averageSpeed(newBytes = size, oldBytes = oldBytes, millis = millis)
        }
    }

    /** Whether the server has answered, but does not give the file to this link. */
    internal fun isLinkRefused(message: String?): Boolean =
        message != null && linkRefusedRegex.containsMatchIn(message)

    // aria2c only says "not found" and "not the answer that was expected".
    private val linkRefusedRegex =
        Regex("HTTP Error (401|403|404|410)|sent a page instead|aria2c exited with code (3|22)\\b")

    /** What yt-dlp writes with --write-info-json, as far as it is needed. */
    internal fun infoOfFile(url: String, name: String, size: Long?): String =
        buildJsonObject {
                put("id", "file")
                put("title", name)
                put("url", url)
                // yt-dlp refuses all endings that are not for media. The name does not come from here.
                put("ext", UNKNOWN_FILE)
                // For assets/fast_ytdlp.py, which does not have to ask for it then.
                put("is_file", true)
                if (size != null) put("known_size", size)
                put("extractor", "generic")
                put("extractor_key", "Generic")
            }
            .toString()

    /** The ending that yt-dlp gives to a file when it does not know what it is. */
    internal const val UNKNOWN_FILE = "unknown_video"

    /** [name] with nothing that means something in a template. "$$" is a "$" there. */
    internal fun templateOf(name: String): String = name.replace("%", "%%").replace("$", "$$")

    private fun YoutubeDLRequest.addOptionsForFile(
        infoFile: File,
        url: String,
        link: String,
        name: String,
        tempDir: File,
        preferences: DownloadPreferences,
    ) {
        with(preferences) {
            addOption("--load-info-json", infoFile.absolutePath)
            addOption("--no-mtime")
            addOption("--continue")
            addOption("--progress-delta", "0.1")
            addOption("--fixup", "never")
            enableRetryOptions()
            addBrowserHeaders(this, link)
            addSiteAccess(url)
            if (cookies) enableCookies(userAgentString, link)
            if (forceIpv4) addOption("-4")
            if (noCheckCertificate) addOption("--no-check-certificate")
            if (debug) addOption("-v")
            if (rateLimit && maxDownloadRate.isNumberInRange(1, 1000000)) addOption("-r", "${maxDownloadRate}K")
            if (aria2c) enableAria2c()
            // Parts keep to the limit together. With them, a page that comes instead of the file is an
            // error. Here it may be the file.
            val isPage = endingOf(name).let { it == "html" || it == "htm" }
            if (!isPage) addOption("--concurrent-fragments", concurrentFragments)
            addCountryAccess(url)
            addOption("-P", tempDir.absolutePath)
            addOption("-o", templateOf(name))
        }
        for (s in SiteAccess.withoutSecrets(buildCommand())) Log.d(TAG, s)
    }

    /** Moves the file in [tempDir] to its folder or to the SD card, and adds it to the history. */
    private fun saveFile(
        tempDir: File,
        file: Task.TypeInfo.File,
        url: String,
        preferences: DownloadPreferences,
        downloadTimeMillis: Long,
        averageSpeed: () -> Long,
    ): Result<List<String>> {
        val folder = folderFor(file.name, preferences.privateDirectory)
        val paths =
            if (preferences.sdcard) {
                FileUtil.moveFilesToSdcard(tempDir, preferences.sdcardUri, isAnyFileWanted = true)
            } else {
                runCatching {
                    val loaded =
                        tempDir.listFiles()?.singleOrNull { it.isFile }
                            ?: throw IOException("The downloaded file is gone: ${file.name}")
                    folder.mkdirs()
                    val saved = nextFreeFile(folder, loaded.nameWithoutExtension, loaded.extension)
                    if (!loaded.renameTo(saved)) loaded.copyTo(saved)
                    tempDir.deleteRecursively()
                    FileUtil.scanSavedFiles(listOf(saved))
                }
            }
        return paths.onSuccess { saved ->
            if (!preferences.privateMode)
                addFilesToHistory(saved, file.pageUrl.ifEmpty { url }, downloadTimeMillis, averageSpeed())
        }
    }

    /** Where a file goes that is no video from a site. */
    internal fun folderFor(name: String, isPrivate: Boolean): File =
        when (FileKind.of(name)) {
            FileKind.Video -> File(if (isPrivate) App.privateDownloadDir else videoDownloadDir)
            FileKind.Audio -> File(if (isPrivate) App.privateDownloadDir else audioDownloadDir)
            else ->
                (if (isPrivate) File(App.privateDownloadDir) else FileUtil.getExternalDownloadDirectory())
                    .resolve("Files")
        }

    internal fun addFilesToHistory(
        paths: List<String>,
        pageUrl: String,
        downloadTimeMillis: Long = -1L,
        averageSpeedBytesPerSec: Long = -1L,
    ) {
        paths.forEach { path ->
            insertInfoIntoDownloadHistory(
                VideoInfo(
                    title = (if (path.startsWith("content://")) Uri.decode(path) else path).substringAfterLast('/'),
                    webpageUrl = pageUrl,
                    extractorKey = "Generic",
                ),
                listOf(path),
                group = null,
                downloadTimeMillis = downloadTimeMillis,
                averageSpeedBytesPerSec = averageSpeedBytesPerSec,
            )
        }
    }

    /** Moves the subtitles in [tempDir] to [directory] or the SD card, and adds them to the history. */
    private fun saveSubtitles(
        preferences: DownloadPreferences,
        videoInfo: VideoInfo,
        tempDir: File,
        directory: String,
        group: DownloadGroup?,
    ): Result<List<String>> {
        if (tempDir.sizeOfAllFiles() == 0L) {
            tempDir.deleteRecursively()
            return Result.failure(Throwable(context.getString(R.string.no_subtitles)))
        }
        val paths =
            if (preferences.sdcard) {
                FileUtil.moveFilesToSdcard(tempDir, preferences.sdcardUri, isSubtitleWanted = true)
            } else {
                runCatching { FileUtil.moveKeepingFolders(tempDir, File(directory)) }
                    .onSuccess { FileUtil.scanSavedFiles(it.map(::File)) }
            }
        val title = preferences.newTitle.ifEmpty { videoInfo.title }
        val ownGroup =
            group ?: DownloadGroup.create(DownloadGroup.Kind.Playlist, title).takeIf { videoInfo.type == "playlist" }
        return paths.map { saved ->
            if (preferences.privateMode) return@map emptyList()
            val entries =
                saved.map { path ->
                    val name = Uri.decode(path).substringAfterLast('/')
                    val videoTitle =
                        if (videoInfo.type == "playlist") name.substringBeforeLast('.')
                        else "$title (${subtitleCodeOf(name)})"
                    videoInfo.toDownloadedVideoInfo(videoPath = path).copy(videoTitle = videoTitle).withGroup(ownGroup)
                }
            // Together, because the lists show them as one row.
            DatabaseUtil.insertInfo(*entries.toTypedArray())
            saved
        }
    }

    private fun readSavedFiles(list: File): List<File> =
        runCatching { list.readLines() }
            .getOrDefault(emptyList())
            .also { list.delete() }
            .map(::File)
            .filter { it.isFile }
            .distinct()

    /**
     * True when yt-dlp took an old file with the same name for the finished download, but may not
     * read it. That happens to files of another app, or of this app before it was installed again.
     */
    internal fun isUnreadableOldFile(message: String): Boolean =
        message.contains("Postprocessing") && message.contains("Permission denied")

    /**
     * Some sites have ids of several hundred characters. With one of them, the name of the file would
     * be longer than any file system allows.
     */
    internal fun String.withShortId(id: String): String =
        if (id.toByteArray().size > MAX_ID_BYTES) replace("%(id)s", "%(id).${MAX_ID_BYTES}B") else this

    // Next to 200 bytes of the title, the rest is for "[]", the format and the ending.
    private const val MAX_ID_BYTES = 24

    /** "Title.%(ext)s" -> "Title (2).%(ext)s". Unchanged if it has a number or no extension. */
    internal fun String.withCopyNumber(): String =
        if (endsWith(EXTENSION) && !endsWith(COPY_NUMBER + EXTENSION)) {
            removeSuffix(EXTENSION) + COPY_NUMBER + EXTENSION
        } else this

    private const val COPY_NUMBER = " (2)"

    private val replacedFileRegex = Regex("Replacing existing file \"(.+)\"")

    /**
     * Saves a finished download that yt-dlp could not move, and returns its media files. Returns an
     * empty list, and touches nothing, for any other error.
     *
     * yt-dlp deletes an old file with the same name first. Android refuses that when another app,
     * or this app before it was installed again, created the old file. The new files, together with
     * their subtitles and thumbnail, then stay in [tempDir]. They are saved under free names.
     */
    internal fun rescueBlockedFiles(message: String, tempDir: File): List<File> {
        val target = replacedFileRegex.findAll(message).lastOrNull()?.let { File(it.groupValues[1]) }
        if (target == null || !message.contains("[Errno")) return emptyList()
        val finished = tempDir.walkTopDown().filter { it.isFile }.toList()
        val mediaFiles = finished.filterNot { it.isThumbnailOrSubtitle() }.toSet()
        val isIncomplete = finished.any { it.name.contains(".part") || it.name.endsWith(".ytdl") }
        if (mediaFiles.isEmpty() || isIncomplete) return emptyList()
        return finished.mapNotNull { file ->
            val saved =
                nextFreeFile(target.parentFile!!, file.nameWithoutExtension, file.extension)
            runCatching {
                    if (!file.renameTo(saved)) {
                        file.copyTo(saved)
                        file.delete()
                    }
                }
                .onFailure { it.printStackTrace() }
                .map { saved.takeIf { file in mediaFiles } }
                .getOrNull()
        }
    }

    private fun File.isThumbnailOrSubtitle(): Boolean =
        name.contains(Regex(THUMBNAIL_REGEX)) || name.contains(Regex(SUBTITLE_REGEX))

    /** yt-dlp writes "NA" for a missing field, which is replaced then. */
    private fun YoutubeDLRequest.setField(name: String, value: String) {
        addOption("--parse-metadata", "%($name)s:%($name)s")
        addCommands(listOf("--replace-in-metadata", name, "^.*$", value.asReplacement()))
    }

    /** The names for the file and for what a player shows. Both come from other fields otherwise. */
    private fun YoutubeDLRequest.addSongDetails(
        song: SongDetails,
        template: String,
        isInPlaylist: Boolean,
    ) {
        song.fieldsFor(template).forEach { (name, value) -> setField(name, value) }
        setTag("title", song.title)
        setTag("artist", song.artist)
        setTag("album_artist", song.artist)
        // In a playlist, that is the album.
        if (song.album.isNotBlank()) setTag("album", song.album)
        else if (!isInPlaylist) setTag("album", song.title)
        // The text below the video, its link and everyone who had a part in it.
        listOf("description", "synopsis", "comment", "purl", "composer").forEach { setTag(it, "") }
    }

    /** The songs of this run of the app, and the tasks that they belong to. */
    private val songFiles = ConcurrentHashMap<String, String>()

    /**
     * [template] without the id of the video: "Artist - Title". The id stays if there is another file
     * with that name in [folder], because yt-dlp would take that one for the finished download.
     */
    internal fun songTemplate(template: String, song: SongDetails, folder: File?, taskId: String): String {
        val withoutId = template.removeSuffix(" $ID$EXTENSION")
        if (withoutId == template || '/' in template) return template
        // yt-dlp replaces some characters.
        fun String.letters() = lowercase().filter(Char::isLetterOrDigit)
        val name = song.fieldsFor(template).getValue("title").letters()
        val owner = songFiles.putIfAbsent("$folder/$name", taskId)
        val isTaken =
            name.isEmpty() ||
                owner != null && owner != taskId ||
                folder?.list().orEmpty().any { it.substringBeforeLast('.').letters() == name }
        return if (isTaken) template else withoutId + EXTENSION
    }

    /** What is written into the file as [name]. With an empty [value], nothing is. */
    private fun YoutubeDLRequest.setTag(name: String, value: String) {
        if (value.isNotBlank()) setField("meta_$name", value)
        else addOption("--parse-metadata", ":(?P<meta_$name>)")
    }

    /** yt-dlp reads "\" in a replacement text as the start of a regex group. */
    private fun String.asReplacement(): String = replace("\\", "\\\\")

    private fun onFinishDownloading(
        preferences: DownloadPreferences,
        videoInfo: VideoInfo,
        taskId: String,
        savedFiles: List<File>,
        downloadPath: String,
        sdcardUri: String,
        downloadTimeMillis: Long = -1L,
        averageSpeedBytesPerSec: Long = -1L,
        group: DownloadGroup? = null,
    ): Result<List<String>> =
        preferences.run {
            val song = songOf(videoInfo)
            val fileName =
                song?.fileTitle ?: preferences.newTitle.ifEmpty {
                    videoInfo.filename
                        ?: videoInfo.requestedDownloads?.firstOrNull()?.filename
                        ?: videoInfo.title
                }

            Log.d(TAG, "onFinishDownloading: $fileName")
            // History shows the name the file was saved with (e.g. the page title for browser downloads).
            val videoInfo =
                if (song == null && newTitle.isNotEmpty()) videoInfo.copy(title = newTitle)
                else videoInfo.withSong(song)
            if (sdcard) {
                moveFilesToSdcard(
                        sdcardUri = sdcardUri,
                        tempPath = FileUtil.getTaskTempDir(taskId),
                    )
                    .onSuccess {
                        if (privateMode) {
                            return Result.success(emptyList())
                        } else if (splitByChapter) {
                            insertSplitChapterIntoHistory(
                                videoInfo, it, group.orOneOf(it, preferences, videoInfo),
                                downloadTimeMillis = downloadTimeMillis,
                                averageSpeedBytesPerSec = averageSpeedBytesPerSec,
                            )
                        } else {
                            insertInfoIntoDownloadHistory(
                                videoInfo, it, group.orOneOf(it, preferences, videoInfo),
                                downloadTimeMillis = downloadTimeMillis,
                                averageSpeedBytesPerSec = averageSpeedBytesPerSec,
                            )
                        }
                    }
            } else {
                FileUtil.deleteTempFilesForTask(taskId)
                val mediaFiles =
                    if (savedFiles.isEmpty()) {
                        FileUtil.scanFileToMediaLibraryPostDownload(
                            title = fileName,
                            downloadDir = downloadPath,
                        )
                    } else {
                        FileUtil.scanSavedFiles(savedFiles, includeFolder = splitByChapter)
                    }
                mediaFiles
                    .run {
                        if (privateMode) Result.success(emptyList())
                        else
                            Result.success(
                                // Several files get their own names instead of the same title.
                                if (splitByChapter || savedFiles.size > 1) {
                                    insertSplitChapterIntoHistory(
                                        videoInfo, this, group.orOneOf(this, preferences, videoInfo),
                                        downloadTimeMillis = downloadTimeMillis,
                                        averageSpeedBytesPerSec = averageSpeedBytesPerSec,
                                    )
                                } else {
                                    insertInfoIntoDownloadHistory(
                                        videoInfo, this, group.orOneOf(this, preferences, videoInfo),
                                        downloadTimeMillis = downloadTimeMillis,
                                        averageSpeedBytesPerSec = averageSpeedBytesPerSec,
                                    )
                                }
                            )
                    }
            }
        }

    @CheckResult
    fun executeCustomCommandTask(
        urlString: String,
        taskId: String,
        template: CommandTemplate,
        preferences: DownloadPreferences,
        progressCallback: ((Float, Long, String) -> Unit),
    ): Result<YoutubeDLResponse> {
        val urlList = urlString.split(Regex("[\n ]")).filter { it.isNotBlank() }
        runCatching { urlList.forEach(::requireNetworkOf) }.onFailure { return Result.failure(it) }
        // One file per task: two commands can run at the same time.
        val templateFile =
            runCatching {
                    FileUtil.writeContentToFile(
                        template.template,
                        context.getConfigFile(FileUtil.getTaskTempDir(taskId).name),
                    )
                }
                .getOrElse { return Result.failure(it) }

        val request =
            with(preferences) {
                YoutubeDLRequest(urlList).apply {
                    commandDirectory.takeIf { it.isNotEmpty() }?.let { addOption("-P", it) }
                    addOption("--newline")
                    if (aria2c) {
                        enableAria2c()
                    }
                    if (useDownloadArchive) {
                        useDownloadArchive()
                    }
                    if (restrictFilenames) {
                        addOption("--restrict-filenames")
                    }
                    addOption("--config-locations", templateFile.absolutePath)
                    if (cookies) {
                        runCatching { enableCookies(userAgentString, urlString) }
                            .onFailure { cookieErr -> return Result.failure(cookieErr) }
                    }
                    if (noCheckCertificate) {
                        addOption("--no-check-certificate")
                    }
                    if (forceIpv4) {
                        addOption("-4")
                    }
                    addCountryAccess(urlString)
                }
            }

        return runCatching {
                execute(request = request, processId = taskId, callback = progressCallback)
            }
            .also { templateFile.delete() }
    }

    private fun checkIfAv1HardwareAccelerated(): Boolean {
        if (PreferenceUtil.containsKey(AV1_HARDWARE_ACCELERATED)) {
            return AV1_HARDWARE_ACCELERATED.getBoolean()
        } else {
            val res =
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    false
                } else {
                    MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                        info.supportedTypes.any { it.equals("video/av01", ignoreCase = true) } &&
                            info.isHardwareAccelerated
                    }
                }
            AV1_HARDWARE_ACCELERATED.updateBoolean(res)
            return res
        }
    }
}
