package com.junkfood.seal.ui.page.browser

import android.net.Uri
import java.util.Locale

enum class SniffedKind {
    Video,
    Audio,
    /** HLS / DASH manifest. yt-dlp merges the segments, so the manifest is the download target. */
    Stream,
}

/**
 * A media file found while a page in the in-app browser was loading.
 *
 * [referer], [origin] and [pageUserAgent] are what the site's own player sent for this file. They
 * are sent again when it is downloaded, because many sites refuse the file without them.
 *
 * [width] and [height] are read from the player, the file or the stream manifest. They are null
 * when the format does not expose them, and such items are listed last.
 */
data class SniffedMedia(
    val url: String,
    val pageUrl: String,
    val pageUserAgent: String,
    val kind: SniffedKind,
    val referer: String = pageUrl,
    val origin: String = "",
    /** Title and thumbnail of [pageUrl], kept here because the user may open other pages later. */
    val pageTitle: String = "",
    val pageThumbnail: String = "",
    val sizeBytes: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    /** Bits per second from the manifest's BANDWIDTH, used when the resolution is unknown. */
    val bitrate: Long? = null,
    /** Number of media segments (parts) in an HLS variant playlist. */
    val segments: Int? = null,
    /** Total playing time in seconds. */
    val durationSec: Double? = null,
    /** True when [sizeBytes] is estimated from bitrate × duration rather than read from the server. */
    val sizeIsEstimate: Boolean = false,
    /** Set when [url] holds several qualities and this entry stands for the one with this height. */
    val pickHeight: Int? = null,
    val isLive: Boolean = false,
    /** Encrypted by a DRM system. No downloader can save it, so the list only says so. */
    val isProtected: Boolean = false,
) {
    /** Unique in the list. One manifest can be listed once per quality. */
    val key: String
        get() = if (pickHeight == null) url else "$url#$pickHeight"

    val fileName: String
        get() =
            Uri.parse(url).lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: url

    val host: String
        get() = Uri.parse(url).host.orEmpty()

    /** "1920×1080", or null when the resolution is unknown. */
    val resolutionLabel: String?
        get() =
            when {
                width != null && height != null -> "$width×$height"
                height != null -> "${height}p"
                else -> null
            }

    /** "1:02:03" or "4:05", or null when the duration is unknown. */
    val durationLabel: String?
        get() =
            durationSec?.takeIf { it > 0 && !isLive }?.let { seconds ->
                val total = seconds.toLong()
                val h = total / 3600
                val m = (total % 3600) / 60
                val sec = total % 60
                if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
                else String.format(Locale.US, "%d:%02d", m, sec)
            }

    /** "2.5 Mbps", or null when the bitrate is unknown. */
    val bitrateLabel: String?
        get() = bitrate?.let { String.format(Locale.US, "%.1f Mbps", it / 1_000_000.0) }

    /**
     * Adds what [other], a newer report about the same URL, knows. When the file is used on another
     * page now, it moves there, with the headers that work on that page.
     */
    internal fun withDetailsOf(other: SniffedMedia): SniffedMedia {
        val isSamePage = pageUrl == other.pageUrl
        return copy(
            width = width ?: other.width,
            height = height ?: other.height,
            durationSec = durationSec ?: other.durationSec,
            pageUrl = other.pageUrl,
            pageTitle = other.pageTitle.ifBlank { if (isSamePage) pageTitle else "" },
            pageThumbnail = other.pageThumbnail.ifBlank { if (isSamePage) pageThumbnail else "" },
            referer = if (isSamePage) referer else other.referer,
            origin = if (isSamePage) origin else other.origin,
            pageUserAgent = other.pageUserAgent,
        )
    }
}

private const val MAIN_VIDEO_MIN_BYTES = 2_000_000L
private const val MAIN_AUDIO_MIN_BYTES = 50_000L
private const val MAIN_VIDEO_MIN_SECONDS = 30.0

/** "360P_360K_12345_fb.mp4": the short preview that plays when a finger rests on a thumbnail. */
private val previewNameRegex = Regex("_fb\\.(mp4|webm)$", RegexOption.IGNORE_CASE)

/**
 * True for the real video, false for previews and ad creatives, which are listed separately.
 * Files whose size is not known, such as streams, count as real.
 */
internal fun isMainMedia(media: SniffedMedia): Boolean {
    if (AdBlocker.isAdHost(media.host)) return false
    if (previewNameRegex.containsMatchIn(media.fileName)) return false
    val size = media.sizeBytes
    if (media.kind == SniffedKind.Stream || size == null || media.sizeIsEstimate) return true
    if (media.kind == SniffedKind.Audio) return size >= MAIN_AUDIO_MIN_BYTES
    return size >= MAIN_VIDEO_MIN_BYTES || (media.durationSec ?: 0.0) >= MAIN_VIDEO_MIN_SECONDS
}
