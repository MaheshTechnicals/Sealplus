package com.junkfood.seal.ui.page.browser

import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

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
 * when nothing says them.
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
    /** What the page calls this file, for example the text of the link to it. */
    val name: String = "",
    /** The playlist that names this quality. All with the same one are the same video. */
    val manifestUrl: String? = null,
    val framesPerSecond: Int? = null,
    /** The page names this file, but has not loaded it. It goes away if the server does not have it. */
    val isOnlyNamed: Boolean = false,
    /** The page has a link to this file, which its visitors can see. */
    val isLinked: Boolean = false,
    /** Only the picture. Sites that load picture and sound one by one have such files. */
    val isSilent: Boolean = false,
    /** Set when [url] holds several qualities and this entry stands for the one with this height. */
    val pickHeight: Int? = null,
    val isLive: Boolean = false,
    /** Encrypted by a DRM system. No downloader can save it, so the list only says so. */
    val isProtected: Boolean = false,
) {
    /** Unique in the list. One manifest can be listed once per quality. */
    val key: String
        get() = if (pickHeight == null) url else "$url#$pickHeight"

    // The list is sorted each time that something new is known, which asks for these many times.
    private val address by lazy { url.toHttpUrlOrNull() }

    val fileName: String
        get() =
            address?.pathSegments?.lastOrNull { it.isNotBlank() }?.substringAfterLast('/')?.ifBlank { null } ?: url

    val host: String
        get() = address?.host.orEmpty()

    /**
     * The number in "1080p". A film in 1920×800 and a video held upright in 1080×1920 have the same
     * quality as one in 1920×1080.
     */
    val quality: Int?
        get() {
            val height = height ?: return null
            val width = width ?: return height
            // Of a wide picture only the width is usual, and of a narrow one only the height.
            val sides = listOf(minOf(width, height), maxOf(width, height) * 9 / 16)
            return sides
                .mapNotNull { side -> usualQualities.firstOrNull { side in it * 95 / 100..it * 105 / 100 } }
                .maxOrNull() ?: sides.max()
        }

    /** "1080p", "4K" or "720p60", or null when the resolution is unknown. */
    val qualityLabel: String?
        get() =
            quality?.let {
                val name =
                    when (it) {
                        4320 -> "8K"
                        2160 -> "4K"
                        else -> "${it}p"
                    }
                val fps = framesPerSecond?.takeIf { fps -> fps >= SMOOTH_FPS } ?: return@let name
                if (name.endsWith('p')) "$name$fps" else "$name $fps"
            }

    /** "1920×1080", or null when the resolution is unknown. */
    val resolutionLabel: String?
        get() = if (width != null && height != null) "$width×$height" else null

    /** "MP4", "HLS" */
    val format: String?
        get() {
            val extension = fileName.substringAfterLast('.', "").lowercase()
            return when {
                extension == "mpd" -> "DASH"
                kind == SniffedKind.Stream -> if (manifestUrl.orEmpty().contains(".mpd")) "DASH" else "HLS"
                extension in MediaSniffer.fileExtensions -> extension.uppercase()
                else -> null
            }
        }

    /**
     * The size, or for one that is not known, what a video of this quality and length usually has.
     * Of something that says nothing at all, a stream is more likely to be a whole video.
     */
    internal val expectedBytes: Long
        get() {
            sizeBytes?.let { return it }
            val perSecond =
                (bitrate ?: if (kind == SniffedKind.Audio) 128_000L else usualBitrate(quality ?: 360)) / 8
            val seconds =
                when {
                    isLive -> 2 * 3600.0
                    durationSec != null -> durationSec
                    kind == SniffedKind.Stream -> 300.0
                    else -> 60.0
                }
            return (perSecond * seconds).toLong()
        }

    /** [quality], or a guess from the size and the length. Only to compare files of one video. */
    internal val expectedQuality: Int
        get() =
            quality
                ?: (bitrate ?: durationSec?.takeIf { it > 0 }?.let { (sizeBytes ?: 0) * 8 / it }?.toLong())
                    ?.let { sqrt(it / BITS_PER_PIXEL_LINE).toInt() }
                ?: 0

    /** A playlist with only sound. */
    internal val isStreamSound: Boolean
        get() = kind == SniffedKind.Audio && fileName.endsWith(".m3u8", ignoreCase = true)

    /** Whether [other] is the same video in another quality or format. */
    internal fun isSameVideoAs(other: SniffedMedia): Boolean {
        if (pageUrl != other.pageUrl) return false
        if (manifestUrl != null && manifestUrl == other.manifestUrl) return true
        val seconds = durationSec ?: return false
        val otherSeconds = other.durationSec ?: return false
        if (abs(seconds - otherSeconds) > maxOf(1.0, maxOf(seconds, otherSeconds) * 0.005)) return false
        // Many short clips are equally long. "/videos/41576/41576-720.mp4" has the number of its video.
        return ids.isEmpty() || other.ids.isEmpty() || ids.any { it in other.ids }
    }

    /** The parts of the address that can be the number or the code of a video. */
    private val ids: Set<String> by lazy {
        address?.pathSegments.orEmpty()
            .flatMap { it.split('-', '_', '.', ' ') }
            .filterTo(HashSet()) { part -> part.length >= 5 && part.any(Char::isDigit) && !qualityPartRegex.matches(part) }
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
            name = name.ifBlank { other.name },
            isOnlyNamed = isOnlyNamed && other.isOnlyNamed,
            isLinked = isLinked || other.isLinked,
            pageUrl = other.pageUrl,
            pageTitle = other.pageTitle.ifBlank { if (isSamePage) pageTitle else "" },
            pageThumbnail = other.pageThumbnail.ifBlank { if (isSamePage) pageThumbnail else "" },
            referer = if (isSamePage) referer else other.referer,
            origin = if (isSamePage) origin else other.origin,
            pageUserAgent = other.pageUserAgent,
        )
    }
}

private const val SMOOTH_FPS = 48

/** "1080p", "30fps", "4500k" */
private val qualityPartRegex = Regex("\\d+(x\\d+|[pi]\\d*|fps|k|kbps)", RegexOption.IGNORE_CASE)

/** With so many other videos in its code, a page shows them as a gallery. */
private const val GALLERY_MIN_VIDEOS = 4

private const val LONG_VIDEO_SECONDS = 5 * 60.0
private const val SPOT_SECONDS = 60.0

private val usualQualities = listOf(144, 240, 270, 360, 480, 540, 576, 720, 900, 1080, 1440, 2160, 4320)

/** 4.5 Mbps for 1080p and 2 Mbps for 720p. */
private const val BITS_PER_PIXEL_LINE = 3.9

private fun usualBitrate(quality: Int): Long = (quality * quality * BITS_PER_PIXEL_LINE).toLong()

/** The files of one page: those that people come for, and those that only few want. */
internal class DetectedFiles(val main: List<SniffedMedia>, val other: List<SniffedMedia>)

/**
 * Puts the files of a page in order. The largest video comes first, because that is nearly always
 * the one that people came for, and not an advertisement in 1080p. All files of one video stay
 * together, the best quality first, and the larger one of two with the same quality.
 */
internal fun List<SniffedMedia>.inOrder(): DetectedFiles {
    val videos = mutableListOf<MutableList<SniffedMedia>>()
    sortedByDescending { it.expectedBytes }.forEach { media ->
        val isMain = isMainMedia(media)
        val same = videos.firstOrNull { isMainMedia(it.first()) == isMain && it.first().isSameVideoAs(media) }
        if (same != null) same += media else videos += mutableListOf(media)
    }
    // With the playlist of all qualities in the list, those that it leads to are only parts of it:
    // the sound, or one silent quality. Players load them, some under an address of their own.
    val parts = mutableListOf<SniffedMedia>()
    videos.forEach { files ->
        if (files.any { it.manifestUrl != null })
            files.removeAll { file -> (file.kind == SniffedKind.Stream && file.manifestUrl == null || file.isStreamSound).also { if (it) parts += file } }
    }
    // What a page only names may be anything. Until the app has looked at it, it does not count.
    fun isUnchecked(file: SniffedMedia) =
        file.isOnlyNamed && !file.isLinked && file.sizeBytes == null && file.durationSec == null
    val (large, small) = videos.partition { files -> isMainMedia(files.first()) && !files.all(::isUnchecked) }
    // Next to a long video, a very short one is an advertisement.
    val longest = large.flatten().maxOfOrNull { it.durationSec ?: 0.0 } ?: 0.0
    val (spots, real) =
        large.partition { files ->
            longest >= LONG_VIDEO_SECONDS && files.all { !it.isLinked && !it.isLive && it.durationSec.let { s -> s != null && s <= SPOT_SECONDS } }
        }
    // Sites name the videos that they recommend in their code as well.
    val (named, used) = real.partition { files -> files.all { it.isOnlyNamed && !it.isLinked } }
    val isGallery = used.isNotEmpty() && named.size >= GALLERY_MIN_VIDEOS
    // The sorts are stable: the video with the largest file stays the first one. Files without sound
    // belong to a stream that is in the list as well, but not all of them say how long they are.
    fun List<List<SniffedMedia>>.files() =
        sortedBy { files -> files.all { it.isSilent } }.flatMap { it.sortedWith(bestFirst) }
    return if (isGallery) DetectedFiles(used.files(), parts + named.files() + spots.files() + small.files())
    else DetectedFiles(real.files(), parts + spots.files() + small.files())
}

private val bestFirst =
    compareBy<SniffedMedia> { it.isProtected }
        .thenBy { it.kind == SniffedKind.Audio }
        .thenBy { it.isSilent }
        .thenByDescending { it.expectedQuality }
        // Not all of them say it.
        .thenByDescending { (it.framesPerSecond ?: 0) >= SMOOTH_FPS }
        .thenByDescending { it.expectedBytes }

private const val MAIN_VIDEO_MIN_BYTES = 2_000_000L
private const val MAIN_AUDIO_MIN_BYTES = 50_000L
private const val MAIN_VIDEO_MIN_SECONDS = 30.0

/** "360P_360K_12345_fb.mp4": the short preview that plays when a finger rests on a thumbnail. */
private val previewNameRegex = Regex("_fb\\.(mp4|webm)$", RegexOption.IGNORE_CASE)

/**
 * True for the real video, false for previews and ad creatives, which are listed separately. What
 * says neither its size nor its length counts as real.
 */
internal fun isMainMedia(media: SniffedMedia): Boolean {
    if (AdBlocker.isAdHost(media.host)) return false
    if (previewNameRegex.containsMatchIn(media.fileName)) return false
    if (media.isLive || media.sizeBytes == null && media.durationSec == null) return true
    if (media.kind == SniffedKind.Audio) return media.expectedBytes >= MAIN_AUDIO_MIN_BYTES
    return media.expectedBytes >= MAIN_VIDEO_MIN_BYTES || (media.durationSec ?: 0.0) >= MAIN_VIDEO_MIN_SECONDS
}
