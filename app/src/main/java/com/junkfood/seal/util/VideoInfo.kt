package com.junkfood.seal.util

import kotlin.math.roundToInt
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

sealed interface YoutubeDLInfo

@Serializable
data class VideoInfo(
    val id: String = "",
    val title: String = "",
    val formats: List<Format>? = emptyList(),
    //    val thumbnails: List<Thumbnail> = emptyList(),
    val thumbnail: String? = null,
    val description: String? = null,
    val uploader: String? = null,
    @SerialName("uploader_id") val uploaderId: String? = null,
    /** The next three are only there when the site knows the song. */
    val track: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val subtitles: Map<String, List<SubtitleFormat>> = emptyMap(),
    @SerialName("automatic_captions")
    val automaticCaptions: Map<String, List<SubtitleFormat>> = emptyMap(),
    //    @SerialName("uploader_id") val uploaderId: String? = null,
    //    @SerialName("uploader_url") val uploaderUrl: String? = null,
    //    @SerialName("channel_id") val channelId: Int? = null,
    //    @SerialName("channel_url") val channelUrl: String? = null,
    val duration: Double? = null,
    @SerialName("view_count") val viewCount: Long? = null,
    @SerialName("webpage_url") val webpageUrl: String? = null,
    //    @SerialName("categories") val categories: List<String> = emptyList(),
    val tags: List<String>? = emptyList(),
    @SerialName("live_status") val liveStatus: String? = null,
    //    @SerialName("release_timestamp") val releaseTimestamp: Int? = null,
    @SerialName("comment_count") val commentCount: Int? = null,
    val chapters: List<Chapter>? = null,
    @SerialName("like_count") val likeCount: Long? = null,
    val channel: String? = null,
    //    @SerialName("channel_follower_count") val channelFollowerCount: Int? = null,
    @SerialName("upload_date") val uploadDate: String? = null,
    val availability: String? = null,
    @SerialName("original_url") val originalUrl: String? = null,
    @SerialName("webpage_url_basename") val webpageUrlBasename: String? = null,
    @SerialName("webpage_url_domain") val webpageUrlDomain: String? = null,
    val extractor: String? = null,
    @SerialName("extractor_key") val extractorKey: String = "",
    val playlist: String? = null,
    @SerialName("playlist_index") val playlistIndex: Int? = null,
    @SerialName("display_id") val displayId: String? = null,
    val fulltitle: String? = null,
    @SerialName("duration_string") val durationString: String? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    val format: String? = null,
    @SerialName("format_id") val formatId: String? = null,
    val ext: String = "",
    val protocol: String? = null,
    @SerialName("format_note") val formatNote: String? = null,
    @SerialName("filesize_approx") val fileSizeApprox: Double? = null,
    @SerialName("filesize") val fileSize: Double? = null,
    val tbr: Double? = null,
    val width: Double? = null,
    val height: Double? = null,
    val resolution: String? = null,
    val fps: Double? = null,
    @SerialName("dynamic_range") val dynamicRange: String? = null,
    val vcodec: String? = null,
    val vbr: Double? = null,
    val acodec: String? = null,
    val abr: Double? = null,
    val asr: Int? = null,
    val epoch: Int? = null,
    @SerialName("requested_downloads") val requestedDownloads: List<RequestedDownload>? = null,
    @SerialName("requested_formats") val requestedFormats: List<Format>? = null,
    val filename: String? = null,
    @SerialName("_type") val type: String? = null,
    // Only present when yt-dlp was run with --write-comments (see
    // DownloadUtil.fetchCommentsFromUrl). Each entry is a single comment or reply; replies
    // are distinguished by `parent` being a comment id instead of the literal string "root".
    val comments: List<Comment>? = null,
) : YoutubeDLInfo {
    /**
     * The formats yt-dlp picked for this video. Its choice already follows the user's quality,
     * format preference and format sorting.
     *
     * A single picked format is read from the top level: [requestedDownloads] leaves out every
     * value that is also there, even the format id.
     */
    fun suggestedFormats(): List<Format> =
        when {
            !requestedFormats.isNullOrEmpty() -> requestedFormats
            formatId == null -> emptyList()
            else ->
                listOf(
                    formats?.find { it.formatId == formatId }
                        ?: Format(
                            formatId = formatId,
                            formatNote = formatNote,
                            ext = ext,
                            acodec = acodec,
                            vcodec = vcodec,
                            width = width,
                            height = height,
                            fps = fps,
                            format = format,
                            resolution = resolution,
                            vbr = vbr,
                            abr = abr,
                            tbr = tbr,
                            fileSize = fileSize,
                            fileSizeApprox = fileSizeApprox,
                        )
                )
        }
}

@Serializable
data class Comment(
    val id: String = "",
    val text: String = "",
    val author: String = "",
    @SerialName("author_id") val authorId: String? = null,
    @SerialName("author_thumbnail") val authorThumbnail: String? = null,
    @SerialName("author_is_uploader") val authorIsUploader: Boolean = false,
    @SerialName("author_is_verified") val authorIsVerified: Boolean = false,
    /** "root" for a top-level comment, otherwise the id of the comment it replies to. */
    val parent: String = "root",
    @SerialName("like_count") val likeCount: Long? = null,
    val timestamp: Long? = null,
    @SerialName("is_favorited") val isFavorited: Boolean? = null,
    @SerialName("is_pinned") val isPinned: Boolean? = null,
) {
    val isReply: Boolean get() = parent != "root"
}

/** What a site lists with the subtitles although it is the chat of a live stream. */
const val LIVE_CHAT = "live_chat"

@Serializable
data class Format(
    @SerialName("format_id") val formatId: String? = null,
    @SerialName("format_note") val formatNote: String? = null,
    val ext: String? = null,
    @SerialName("acodec") val acodec: String? = null,
    @SerialName("vcodec") val vcodec: String? = null,
    val url: String? = null,
    val width: Double? = null,
    val height: Double? = null,
    val fps: Double? = null,
    @SerialName("audio_ext") val audioExt: String? = null,
    @SerialName("video_ext") val videoExt: String? = null,
    val format: String? = null,
    val resolution: String? = null,
    val vbr: Double? = null,
    val abr: Double? = null,
    val tbr: Double? = null,
    @SerialName("filesize") val fileSize: Double? = null,
    @SerialName("filesize_approx") val fileSizeApprox: Double? = null,
    val protocol: String? = null,
    val language: String? = null,
    // 10 is the original sound of a video, -1 a dubbed one, -10 a description for the blind.
    @SerialName("language_preference") val languagePreference: Int? = null,
    /** YouTube lists the streams of a new video before they work, for about two days. */
    @SerialName("__needs_testing") val needsTesting: Boolean? = null,
) {
    /** In bytes, or null if nothing is known about it. */
    fun sizeOf(durationInSeconds: Double): Double? =
        // kbit/s to bytes: 1000 / 8
        (fileSize ?: fileSizeApprox ?: tbr?.times(durationInSeconds * 125))?.takeIf { it > 0 }

    // yt-dlp writes "none" for a part that is missing. Without a value it does not know the codec,
    // which is so for every format of about 150 sites. The file type then says what it is.
    fun containsVideo(): Boolean =
        if (vcodec != null) vcodec != "none"
        else videoExt != "none" && ext != null && ext !in soundFileTypes

    fun containsAudio(): Boolean = acodec != "none"

    fun isAudioOnly(): Boolean = !containsVideo()

    fun isVideoOnly(): Boolean = !containsAudio()

    /** YouTube has some videos twice in the same resolution, once with a higher bitrate. */
    val isPremium: Boolean
        get() = formatNote.orEmpty().contains("Premium")

    /** A stream (HLS) states its highest bitrate, which can be more than twice the real one. */
    val isStream: Boolean
        get() = protocol.orEmpty().startsWith("m3u8")
    
    /**
     * Check if format appears to be DRM-protected based on format string
     */
    fun isPotentiallyDrmProtected(): Boolean {
        val formatLower = format?.lowercase() ?: ""
        val noteLower = formatNote?.lowercase() ?: ""
        val drmIndicators = listOf("drm", "encrypted", "widevine", "playready", "fairplay", "protected")
        return drmIndicators.any { formatLower.contains(it) || noteLower.contains(it) }
    }
    
    /**
     * Check if format has a valid, non-empty URL
     */
    fun hasValidUrl(): Boolean = !url.isNullOrBlank()

    /**
     * Get a human-readable resolution label
     */
    fun getResolutionLabel(): String? {
        val h = height?.toInt()
        return when {
            h == null -> null
            h >= 2160 -> "4K"
            h >= 1440 -> "2K"
            h >= 1080 -> "1080p"
            h >= 720 -> "720p"
            h >= 480 -> "480p"
            h >= 360 -> "360p"
            else -> "${h}p"
        }
    }
}

private val soundFileTypes =
    setOf("mp3", "m4a", "aac", "ogg", "oga", "opus", "wav", "flac", "wma", "aiff", "ac3", "weba")

@Serializable
data class VideoClip(val start: Int = 0, val end: Int = 0) {
    constructor(
        range: ClosedFloatingPointRange<Float>
    ) : this(range.start.roundToInt(), range.endInclusive.roundToInt())
}

@Serializable
data class Chapter(
    val title: String? = null,
    @SerialName("start_time") val startTime: Double? = null,
    @SerialName("end_time") val endTime: Double? = null,
)

@Serializable
data class RequestedDownload(
    @SerialName("requested_formats") val requestedFormats: List<Format>? = emptyList(),
    @SerialName("format_id") val formatId: String? = null,
    @SerialName("format_note") val formatNote: String? = null,
    val ext: String? = null,
    @SerialName("acodec") val acodec: String? = null,
    @SerialName("vcodec") val vcodec: String? = null,
    val url: String? = null,
    val width: Double? = null,
    val height: Double? = null,
    val fps: Double? = null,
    @SerialName("audio_ext") val audioExt: String? = null,
    @SerialName("video_ext") val videoExt: String? = null,
    val format: String? = null,
    val resolution: String? = null,
    val vbr: Double? = null,
    val abr: Double? = null,
    val tbr: Double? = null,
    @SerialName("filesize") val fileSize: Double? = null,
    @SerialName("filesize_approx") val fileSizeApprox: Double? = null,
    val filename: String? = null,
) {
    fun toFormat(): Format =
        Format(
            formatId = formatId,
            formatNote = formatNote,
            ext = ext,
            acodec = acodec,
            vcodec = vcodec,
            url = url,
            width = width,
            height = height,
            fps = fps,
            audioExt = audioExt,
            videoExt = videoExt,
            format = format,
            resolution = resolution,
            vbr = vbr,
            abr = abr,
            tbr = tbr,
            fileSize = fileSize,
            fileSizeApprox = fileSizeApprox,
        )
}

@Serializable
data class PlaylistResult(
    val uploader: String? = null,
    val availability: String? = null,
    val channel: String? = null,
    val title: String? = null,
    val description: String? = null,
    @SerialName("_type") val type: String? = null,
    val entries: List<PlaylistEntry>? = emptyList(),
    @SerialName("webpage_url") val webpageUrl: String? = null,
    @SerialName("original_url") val originalUrl: String? = null,
    @SerialName("extractor_key") val extractorKey: String? = null,
) : YoutubeDLInfo

@Serializable
data class Thumbnail(val url: String = "", val height: Double = .0, val width: Double = .0)

@Serializable
data class PlaylistEntry(
    @SerialName("_type") val type: String? = null,
    @SerialName("ie_key") val ieKey: String? = null,
    val id: String? = null,
    val url: String? = null,
    val title: String? = null,
    val duration: Double? = .0,
    val uploader: String? = null,
    val channel: String? = null,
    val thumbnail: String? = null,
    val thumbnails: List<Thumbnail>? = emptyList(),
    // The page of a YouTube channel is a list of lists: videos, live streams, shorts.
    val entries: List<PlaylistEntry>? = null,
) {
    /**
     * The link of the video itself. A video inside a post with several videos has none: it can only
     * be found by its position in the post.
     */
    val ownLink: String?
        get() =
            url?.takeIf {
                (type == "url" || type == "url_transparent") &&
                    (it.startsWith("https://") || it.startsWith("http://"))
            }

    val thumbnailUrl: String
        get() = thumbnail ?: thumbnails?.lastOrNull()?.url ?: ""
}

/** The original sound of a video before all others. Otherwise the order stays as it is. */
internal fun List<Format>.originalSoundFirst(): List<Format> =
    sortedByDescending { it.languagePreference ?: -1 }

/** The size of a download that consists of these formats. Null if one of them has no known size. */
internal fun List<Format>.totalSize(durationInSeconds: Double): Double? =
    map { it.sizeOf(durationInSeconds) ?: return null }.sum().takeIf { it > 0 }

/** The videos of a list, also those that are in lists inside of it. */
internal fun List<PlaylistEntry>.flattened(): List<PlaylistEntry> = flatMap {
    it.entries?.flattened() ?: listOf(it)
}

@Serializable
data class SubtitleFormat(
    val ext: String,
    // Some sites deliver the text itself instead of a link.
    val url: String? = null,
    val name: String? = null,
    val protocol: String? = null,
)
