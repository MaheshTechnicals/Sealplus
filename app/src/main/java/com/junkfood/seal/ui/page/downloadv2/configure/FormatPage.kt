package com.junkfood.seal.ui.page.downloadv2.configure

import android.content.Intent
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.TaskFactory
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DialogSubtitle
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.DownloadButton
import com.junkfood.seal.ui.component.FormatItem
import com.junkfood.seal.ui.component.FormatVideoPreview
import com.junkfood.seal.ui.component.LoadingSpinner
import com.junkfood.seal.ui.component.PageBottomBar
import com.junkfood.seal.ui.component.PageInsets
import com.junkfood.seal.ui.component.PreferenceInfo
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealSearchBar
import com.junkfood.seal.ui.component.SealTopBar
import com.junkfood.seal.ui.component.SuggestedFormatItem
import com.junkfood.seal.ui.component.TextButtonWithIcon
import com.junkfood.seal.ui.component.VideoFilterChip
import com.junkfood.seal.ui.component.pageWidth
import com.junkfood.seal.ui.page.download.VideoClipDialog
import com.junkfood.seal.ui.page.download.VideoSelectionSlider
import com.junkfood.seal.ui.page.settings.general.DialogCheckBoxItem
import com.junkfood.seal.util.AUTO_SUBTITLE
import com.junkfood.seal.util.CROP_ARTWORK
import com.junkfood.seal.util.FORMAT_LIST_VIEW
import com.junkfood.seal.util.FORMAT_MP4_ONLY
import com.junkfood.seal.util.Format
import com.junkfood.seal.util.FormatValidator
import com.junkfood.seal.util.LIVE_CHAT
import com.junkfood.seal.util.MERGE_MULTI_AUDIO_STREAM
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.SONG_AS_ON_SITE
import com.junkfood.seal.util.SONG_DETAILS
import com.junkfood.seal.util.SONG_EDIT
import com.junkfood.seal.util.SUBTITLE
import com.junkfood.seal.util.SUBTITLE_LANGUAGE
import com.junkfood.seal.util.SongDetails
import com.junkfood.seal.util.SubtitleFormat
import com.junkfood.seal.util.VIDEO_CLIP
import com.junkfood.seal.util.VideoClip
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.filterWithRegex
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.originalSoundFirst
import com.junkfood.seal.util.subtitleName
import com.junkfood.seal.util.subtitlesInLanguages
import com.junkfood.seal.util.toFileSizeText
import com.junkfood.seal.util.toHttpsUrl
import com.junkfood.seal.util.totalSize
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import org.koin.compose.koinInject

private const val TAG = "FormatPage"

/**
 * Extracts resolution (width x height) from format string.
 * Format strings typically look like: "616 - 1920x1080 (Premium)" or "2480x1920"
 * Returns a Pair of (width, height) or null if no resolution found.
 */
private fun extractResolution(format: Format): Pair<Int, Int>? {
    // 1. Try explicit width/height from metadata first
    if (format.width != null && format.height != null && format.width > 0 && format.height > 0) {
        return Pair(format.width.toInt(), format.height.toInt())
    }

    // 2. Try to extract from format string
    val formatString = format.format ?: ""
    val resolutionRegex = """(\d{3,4})x(\d{3,4})""".toRegex()
    val resolutionMatch = resolutionRegex.find(formatString)
    if (resolutionMatch != null) {
        val width = resolutionMatch.groupValues[1].toIntOrNull()
        val height = resolutionMatch.groupValues[2].toIntOrNull()
        if (width != null && height != null && width > 0 && height > 0) {
            return Pair(width, height)
        }
    }
    
    // Try to extract resolution from height if available (common in YouTube formats)
    // YouTube format strings often contain height in format like "1080p"
    val heightPattern = """(\d{3,4})p""".toRegex()
    val heightMatch = heightPattern.find(formatString)
    if (heightMatch != null) {
        val height = heightMatch.groupValues[1].toIntOrNull()
        if (height != null && height > 0) {
            // Estimate width based on common aspect ratios (16:9 is most common)
            val width = (height * 16.0 / 9.0).toInt()
            return Pair(width, height)
        }
    }
    
    // Use fileSizeApprox as a fallback indicator (larger file = higher quality)
    // This is not ideal but better than nothing when resolution can't be extracted
    return null
}

/**
 * Calculate a quality score based on resolution.
 * Higher score = better quality.
 */
private fun getQualityScore(format: Format): Int {
    val resolution = extractResolution(format)
    if (resolution != null) {
        // Use area (width × height) as quality score
        return resolution.first * resolution.second
    }
    
    // Fallback: use fileSizeApprox if available
    val fileSize = format.fileSizeApprox ?: format.fileSize ?: 0.0
    return fileSize.toInt()
}

private data class FormatConfig(
    val formatList: List<Format>,
    val videoClips: List<VideoClip>,
    val splitByChapter: Boolean,
    val newTitle: String,
    val song: SongDetails?,
    val selectedSubtitles: List<String>,
    val isAudioOnlyDownload: Boolean,
    val downloadDocs: Boolean = false,
)

@Composable
fun FormatPage(
    modifier: Modifier = Modifier,
    videoInfo: VideoInfo,
    audioOnly: Boolean,
    downloader: DownloaderV2 = koinInject(),
    onNavigateBack: () -> Unit = {},
) {
    val mergeAudioStream = MERGE_MULTI_AUDIO_STREAM.getBoolean()
    val subtitleLanguageRegex = SUBTITLE_LANGUAGE.getString()
    val downloadSubtitle = SUBTITLE.getBoolean()
    val initialSelectedSubtitles =
        if (downloadSubtitle) {
            videoInfo.subtitlesInLanguages(
                languages = subtitleLanguageRegex,
                includeAutoCaptions = AUTO_SUBTITLE.getBoolean(),
            )
        } else {
            emptySet()
        }

    var showUpdateSubtitleDialog by remember { mutableStateOf(false) }

    var diffSubtitleLanguages by remember { mutableStateOf(emptySet<String>()) }

    // The page can still be tapped while it slides out.
    var isEnqueued by remember { mutableStateOf(false) }

    FormatPageImpl(
        modifier = modifier,
        videoInfo = videoInfo,
        onNavigateBack = onNavigateBack,
        audioOnly = audioOnly,
        mergeAudioStream = !audioOnly && mergeAudioStream,
        selectedSubtitleCodes = initialSelectedSubtitles,
        isClippingAvailable = VIDEO_CLIP.getBoolean() && (videoInfo.duration ?: .0) > 0,
    ) { config ->
        if (isEnqueued) return@FormatPageImpl
        isEnqueued = true
        with(config) {
            diffSubtitleLanguages =
                selectedSubtitles
                    .run { this - this.filterWithRegex(subtitleLanguageRegex) }
                    .toSet()

            // The "Download docs" toggle (and its writeDocsTextFile-only branch) was removed
            // from this page — that functionality now lives in its own dedicated "Video Info
            // Download" tool on the More Tools page, so this screen always proceeds with a
            // normal format-based download.
            run {
                val taskWithState = TaskFactory.createWithConfigurations(
                    videoInfo = videoInfo,
                    formatList = formatList,
                    videoClips = videoClips,
                    splitByChapter = splitByChapter,
                    newTitle = newTitle,
                    selectedSubtitles = selectedSubtitles,
                    overridePreferences = null,
                    isAudioOnlyDownload = config.isAudioOnlyDownload,
                    song = song,
                )
                downloader.enqueue(taskWithState)

                if (diffSubtitleLanguages.isNotEmpty()) {
                    showUpdateSubtitleDialog = true
                } else {
                    onNavigateBack()
                }
            }
        }
    }
    if (showUpdateSubtitleDialog) {
        UpdateSubtitleLanguageDialog(
            languages = diffSubtitleLanguages,
            onDismissRequest = {
                showUpdateSubtitleDialog = false
                onNavigateBack()
            },
            onConfirm = {
                SUBTITLE_LANGUAGE.updateString(
                    (diffSubtitleLanguages + subtitleLanguageRegex).joinToString(separator = ",") {
                        it
                    }
                )
                showUpdateSubtitleDialog = false
                onNavigateBack()
            },
        )
    }
}

private const val NOT_SELECTED = -1

/** Cards that leave the screen are used again for new cards, which is less work while scrolling. */
private const val FORMAT_CARD = "format"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun FormatPageImpl(
    modifier: Modifier = Modifier,
    videoInfo: VideoInfo = VideoInfo(),
    audioOnly: Boolean = false,
    mergeAudioStream: Boolean = false,
    isClippingAvailable: Boolean = false,
    selectedSubtitleCodes: Set<String>,
    onNavigateBack: () -> Unit = {},
    onDownloadPressed: (FormatConfig) -> Unit = { _ -> },
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    
    // State for format validation
    var isValidatingFormats by remember { mutableStateOf(true) }
    var validatedVideoOnlyFormats by remember { mutableStateOf<List<Format>>(emptyList()) }
    var validatedAudioOnlyFormats by remember { mutableStateOf<List<Format>>(emptyList()) }
    var validatedVideoAudioFormats by remember { mutableStateOf<List<Format>>(emptyList()) }
    var invalidFormatCount by remember { mutableIntStateOf(0) }

    // Empty for a site with a single download link. The suggested format is that link.
    val allFormats = videoInfo.formats.orEmpty()

    // MP4-only filter: when enabled, only MP4-family formats are listed
    // (mp4 video / m4a audio). This is the modern yt-dlp container split — H.264 and
    // AV1 live in mp4, VP9/Opus live in webm. We filter on the display side by `ext`.
    // SAFETY: if a site exposes no MP4 formats in a category, we keep the unfiltered
    // list for that category so the user is never left with an empty selection.
    // An audio download has nothing to do with MP4. There the filter only hid the Opus formats.
    var mp4Only by remember { mutableStateOf(FORMAT_MP4_ONLY.getBoolean()) }
    fun List<Format>.keepMp4(wantedExt: String): List<Format> {
        if (!mp4Only || audioOnly) return this
        val filtered = filter { it.ext.equals(wantedExt, ignoreCase = true) }
        // A video can have its original sound only as Opus, next to a dubbed one as M4A.
        val losesOriginalSound =
            filtered.maxOfOrNull { it.languagePreference ?: -1 } !=
                maxOfOrNull { it.languagePreference ?: -1 }
        return if (filtered.isEmpty() || losesOriginalSound) this else filtered
    }

    // Initial format separation (before validation)
    val rawVideoOnlyFormats = remember(videoInfo, mp4Only) {
        allFormats.filter { it.containsVideo() && it.isVideoOnly() }
            .reversed()
            .keepMp4("mp4")
    }
    val rawAudioOnlyFormats = remember(videoInfo, mp4Only) {
        allFormats.filter { it.containsAudio() && it.isAudioOnly() }
            .reversed()
            .originalSoundFirst()
            .keepMp4("m4a")
    }
    // Original video+audio combined formats (usually lower quality like 360p, 480p)
    val rawVideoAudioFormats = remember(videoInfo, mp4Only) {
        allFormats.filter { it.containsVideo() && it.containsAudio() }
            .reversed()
            .keepMp4("mp4")
    }
    
    // Validate and filter formats on composition
    LaunchedEffect(videoInfo, mp4Only) {
        isValidatingFormats = true
        try {
            // Validate all format categories. yt-dlp's order is kept: it knows the original language.
            validatedVideoOnlyFormats = FormatValidator.filterValidFormats(rawVideoOnlyFormats, checkUrlAccessibility = false)
            validatedAudioOnlyFormats = FormatValidator.filterValidFormats(rawAudioOnlyFormats, checkUrlAccessibility = false)
            validatedVideoAudioFormats = FormatValidator.filterValidFormats(rawVideoAudioFormats, checkUrlAccessibility = false)
            invalidFormatCount =
                rawVideoOnlyFormats.size + rawAudioOnlyFormats.size + rawVideoAudioFormats.size -
                    validatedVideoOnlyFormats.size -
                    validatedAudioOnlyFormats.size -
                    validatedVideoAudioFormats.size

            validatedVideoOnlyFormats = FormatValidator.withoutBrokenStreams(validatedVideoOnlyFormats)
            validatedAudioOnlyFormats = FormatValidator.withoutBrokenStreams(validatedAudioOnlyFormats)
            validatedVideoAudioFormats = FormatValidator.withoutBrokenStreams(validatedVideoAudioFormats)

            // Deduplicate by resolution to avoid showing multiple formats for same resolution
            validatedVideoOnlyFormats = FormatValidator.deduplicateByResolution(validatedVideoOnlyFormats)
            validatedVideoAudioFormats = FormatValidator.deduplicateByResolution(validatedVideoAudioFormats)
            
            Log.d(TAG, "Format validation complete. Video-only: ${validatedVideoOnlyFormats.size}, " +
                "Audio-only: ${validatedAudioOnlyFormats.size}, Video+Audio: ${validatedVideoAudioFormats.size}")
        } catch (e: Exception) {
            Log.e(TAG, "Error validating formats: ${e.message}")
            // Fallback to unvalidated formats
            validatedVideoOnlyFormats = rawVideoOnlyFormats
            validatedAudioOnlyFormats = rawAudioOnlyFormats
            validatedVideoAudioFormats = rawVideoAudioFormats
            invalidFormatCount = 0
        } finally {
            isValidatingFormats = false
        }
    }
    
    // Use validated formats
    val videoOnlyFormats = validatedVideoOnlyFormats
    val audioOnlyFormats = validatedAudioOnlyFormats
    val videoAudioFormats = validatedVideoAudioFormats
    
    // Get the best audio format to auto-merge with video-only formats
    val bestAudioFormat = remember(audioOnlyFormats) { audioOnlyFormats.firstOrNull() }
    
    // Create merged video formats: video-only + best audio
    // This allows high-quality videos (720p, 1080p, 4K) to appear in Video section.
    // FIX: Do NOT override acodec here. Setting acodec to the audio codec value
    // corrupts the Format object — isAudioOnly() / containsAudio() would return wrong
    // results, and if originalVideoFormat lookup ever fails the modified copy is passed
    // directly to yt-dlp, which downloads a silent video (video-only stream).
    // We only need to annotate the display string so the user knows audio will be merged.
    val mergedVideoFormats = remember(audioOnly, bestAudioFormat, videoOnlyFormats) {
        if (!audioOnly && bestAudioFormat != null) {
            videoOnlyFormats.map { videoFormat ->
                videoFormat.copy(
                    // Annotate format name for display only; do NOT touch acodec/vcodec
                    format = "${videoFormat.format} + audio",
                )
            }
        } else emptyList()
    }
    
    // Combine original video+audio formats with new merged formats
    // Sort ALL video formats by quality score (highest resolution first)
    val allVideoFormats = remember(audioOnly, mergedVideoFormats, videoAudioFormats) {
        if (audioOnly) {
            emptyList()
        } else {
            val combined = (mergedVideoFormats + videoAudioFormats).distinctBy { it.formatId }
            // Sort by quality score (highest first) - this ensures best quality appears first
            combined.sortedByDescending { getQualityScore(it) }
        }
    }
    
    val duration = videoInfo.duration ?: 0.0

    var isListView by remember { mutableStateOf(FORMAT_LIST_VIEW.getBoolean()) }

    var videoOnlyItemLimit by remember { mutableIntStateOf(6) }
    // For an audio download this is the only list.
    var audioOnlyItemLimit by remember { mutableIntStateOf(if (audioOnly) Int.MAX_VALUE else 6) }
    // Show all video formats by default (including merged high-quality ones)
    var videoAudioItemLimit by remember { mutableIntStateOf(Int.MAX_VALUE) }

    val suggestedFormats = remember(videoInfo) { videoInfo.suggestedFormats() }
    // For audio the user picks from the audio formats. Without any, the audio is taken from a video.
    val isSuggestedFormatAvailable =
        suggestedFormats.isNotEmpty() && (!audioOnly || rawAudioOnlyFormats.isEmpty())

    var isSuggestedFormatSelected by remember { mutableStateOf(isSuggestedFormatAvailable) }

    var selectedVideoAudioFormat by remember { mutableIntStateOf(NOT_SELECTED) }
    var selectedVideoOnlyFormat by remember { mutableIntStateOf(NOT_SELECTED) }
    val selectedAudioOnlyFormats = remember { mutableStateListOf<Int>() }

    val context = LocalContext.current

    val uriHandler = LocalUriHandler.current
    val hapticFeedback = LocalHapticFeedback.current

    fun String?.share() =
        this?.let {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            context.startActivity(
                Intent.createChooser(
                    Intent().apply {
                        action = Intent.ACTION_SEND
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, it)
                    },
                    null,
                ),
                null,
            )
        }

    var isClippingVideo by remember { mutableStateOf(false) }
    var isSplittingVideo by remember { mutableStateOf(false) }
    val isSplitByChapterAvailable = !videoInfo.chapters.isNullOrEmpty()

    val videoDurationRange = 0f..(videoInfo.duration?.toFloat() ?: 0f)
    var showVideoClipDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showSubtitleSelectionDialog by remember { mutableStateOf(false) }

    var videoClipDuration by remember { mutableStateOf(videoDurationRange) }
    var videoTitle by remember { mutableStateOf("") }
    val songChoice = remember { SONG_DETAILS.getInt() }
    // Null until the user has changed something.
    var editedSong by remember { mutableStateOf<SongDetails?>(null) }
    val suggestedSong =
        remember(videoInfo) {
            val cover =
                if (CROP_ARTWORK.getBoolean()) SongDetails.Cover.Square else SongDetails.Cover.Original
            SongDetails.of(videoInfo, cover)
        }
    val shownSong = editedSong ?: suggestedSong.takeIf { audioOnly && songChoice != SONG_AS_ON_SITE }
    var isEditingSong by remember { mutableStateOf(audioOnly && songChoice == SONG_EDIT) }

    val suggestedSubtitleMap: Map<String, List<SubtitleFormat>> =
        remember(videoInfo) {
            (videoInfo.subtitles - LIVE_CHAT).takeIf { it.isNotEmpty() }
                ?: videoInfo.automaticCaptions.filterKeys { it.endsWith("-orig") }
        }

    // Often more than 150 languages.
    val otherSubtitleMap: Map<String, List<SubtitleFormat>> =
        remember(videoInfo) {
            videoInfo.subtitles + videoInfo.automaticCaptions - suggestedSubtitleMap.keys - LIVE_CHAT
        }

    LaunchedEffect(isClippingVideo) {
        delay(200)
        videoClipDuration = videoDurationRange
    }

    // The cards of the next screen are made before anyone scrolls there, and those of the last one
    // are kept.
    val lazyGridState = rememberLazyGridState(LazyLayoutCacheWindow(1f, 1f))

    // FIX: Pass format lists as keys so derivedStateOf is recreated with fresh closures
    // after LaunchedEffect finishes validation. Without keys, the lambda captured the
    // initial empty lists and formatList remained empty forever — causing yt-dlp to
    // ignore the user's selection and fall back to its own default quality.
    val formatList: List<Format> by remember(
        allVideoFormats,
        mergedVideoFormats,
        videoOnlyFormats,
        audioOnlyFormats,
        bestAudioFormat,
        suggestedFormats,
    ) {
        derivedStateOf {
            mutableListOf<Format>().apply {
                if (isSuggestedFormatSelected) {
                    addAll(suggestedFormats)
                } else {
                    // Handle merged video formats (video-only + audio)
                    allVideoFormats.getOrNull(selectedVideoAudioFormat)?.let { selectedFormat ->
                        // Check if this is a merged format by checking if it exists in mergedVideoFormats
                        val isMergedFormat = mergedVideoFormats.any { it.formatId == selectedFormat.formatId }
                        
                        if (isMergedFormat && bestAudioFormat != null) {
                            // This is a merged format - add original video-only + best audio
                            val originalVideoFormat = videoOnlyFormats.find { 
                                it.formatId == selectedFormat.formatId 
                            }
                            if (originalVideoFormat != null) {
                                // Add original video-only format
                                add(originalVideoFormat)
                                // Add best audio format for merging
                                add(bestAudioFormat)
                            }
                        } else {
                            // This is an original combined format, add as-is
                            add(selectedFormat)
                        }
                    }
                    videoOnlyFormats.getOrNull(selectedVideoOnlyFormat)?.let { add(it) }
                    // After the picture: yt-dlp downloads them in this order.
                    selectedAudioOnlyFormats.forEach { index ->
                        audioOnlyFormats.getOrNull(index)?.let { add(it) }
                    }
                }
            }
        }
    }

    val selectedSubtitles = remember {
        mutableStateListOf<String>().apply { addAll(selectedSubtitleCodes) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = PageInsets,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            SealTopBar(
                title = stringResource(R.string.format_selection),
                onNavigateBack = onNavigateBack,
                scrollBehavior = scrollBehavior,
                maxWidth = 840.dp,
                actions = {
                    IconButton(
                        onClick = {
                            isListView = !isListView
                            FORMAT_LIST_VIEW.updateBoolean(isListView)
                        }
                    ) {
                        Icon(
                            imageVector =
                                if (isListView) Icons.Outlined.GridView
                                else Icons.AutoMirrored.Outlined.ViewList,
                            contentDescription = stringResource(R.string.format_selection_layout),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                },
            )
        },
        bottomBar = {
            // Not the list of formats: that is empty while they are checked.
            val isFormatSelected =
                isSuggestedFormatSelected ||
                    selectedVideoAudioFormat != NOT_SELECTED ||
                    selectedVideoOnlyFormat != NOT_SELECTED ||
                    selectedAudioOnlyFormats.isNotEmpty()
            val canDownload = isFormatSelected && !isValidatingFormats
            SelectionBar(
                formats = formatList.takeIf { isFormatSelected }.orEmpty(),
                duration = duration,
                // Only the chosen part of the video is downloaded.
                share =
                    if (isClippingVideo && duration > 0)
                        (videoClipDuration.endInclusive - videoClipDuration.start) / duration
                    else 1.0,
                isAudio = audioOnly,
                isLoading = isValidatingFormats,
                isEnabled = canDownload,
            ) {
                if (!PreferenceUtil.isNetworkAvailableForDownload()) {
                    context.makeToast(PreferenceUtil.getNetworkErrorMessage())
                } else if (canDownload) {
                    onDownloadPressed(
                        FormatConfig(
                            formatList = formatList,
                            videoClips =
                                if (isClippingVideo) listOf(VideoClip(videoClipDuration))
                                else emptyList(),
                            splitByChapter = isSplittingVideo,
                            newTitle = videoTitle,
                            song = editedSong,
                            selectedSubtitles = selectedSubtitles,
                            isAudioOnlyDownload =
                                audioOnly ||
                                    (!isSuggestedFormatSelected &&
                                        selectedVideoAudioFormat == NOT_SELECTED &&
                                        selectedVideoOnlyFormat == NOT_SELECTED &&
                                        selectedAudioOnlyFormats.isNotEmpty()),
                        )
                    )
                }
            }
        },
    ) { paddingValues ->
        LazyVerticalGrid(
            modifier = Modifier.padding(paddingValues).pageWidth(840.dp),
            state = lazyGridState,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            columns = if (isListView) GridCells.Fixed(1) else GridCells.Adaptive(150.dp),
            contentPadding =
                PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        ) {
            videoInfo.run {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FormatVideoPreview(
                        title = shownSong?.title ?: videoTitle.ifEmpty { title },
                        author =
                            shownSong?.artist?.ifBlank { null }
                                ?: uploader ?: channel ?: uploaderId.toString(),
                        thumbnailUrl = thumbnail.toHttpsUrl(),
                        duration = duration.roundToInt(),
                        isClippingVideo = isClippingVideo,
                        isSplittingVideo = isSplittingVideo,
                        isClippingAvailable = isClippingAvailable,
                        isSplitByChapterAvailable = isSplitByChapterAvailable,
                        onClippingToggled = { isClippingVideo = !isClippingVideo },
                        onSplittingToggled = { isSplittingVideo = !isSplittingVideo },
                        renameText = if (audioOnly) R.string.song_details else R.string.rename,
                        onRename = { if (audioOnly) isEditingSong = true else showRenameDialog = true },
                        onOpenThumbnail = {
                            thumbnail
                                .toHttpsUrl()
                                .takeIf { it.isNotBlank() }
                                ?.let { uriHandler.openUri(it) }
                        },
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    if (!audioOnly) {
                        VideoFilterChip(
                            selected = mp4Only,
                            onClick = {
                                mp4Only = !mp4Only
                                FORMAT_MP4_ONLY.updateBoolean(mp4Only)
                                // Selections are positions in the lists, and the lists change now.
                                selectedVideoAudioFormat = NOT_SELECTED
                                selectedVideoOnlyFormat = NOT_SELECTED
                                selectedAudioOnlyFormats.clear()
                            },
                            label = stringResource(R.string.mp4_only),
                        )
                    }

                    var shouldUpdateClipDuration by remember { mutableStateOf(false) }

                    Column {
                        AnimatedVisibility(
                            visible = isClippingVideo,
                            enter = fadeIn() + androidx.compose.animation.expandVertically(),
                            exit = fadeOut() + androidx.compose.animation.shrinkVertically(),
                        ) {
                            Surface(
                                modifier = Modifier.padding(top = 8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                val state =
                                    remember(isClippingVideo, showVideoClipDialog) {
                                        RangeSliderState(
                                            activeRangeStart = videoClipDuration.start,
                                            activeRangeEnd = videoClipDuration.endInclusive,
                                            valueRange = videoDurationRange,
                                            onValueChangeFinished = { shouldUpdateClipDuration = true },
                                        )
                                    }
                                DisposableEffect(shouldUpdateClipDuration) {
                                    videoClipDuration = state.activeRangeStart..state.activeRangeEnd
                                    onDispose { shouldUpdateClipDuration = false }
                                }

                                VideoSelectionSlider(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                    state = state,
                                    onDiscard = { isClippingVideo = false },
                                    onDurationClick = { showVideoClipDialog = true },
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isSplittingVideo,
                            enter = fadeIn() + androidx.compose.animation.expandVertically(),
                            exit = fadeOut() + androidx.compose.animation.shrinkVertically(),
                        ) {
                            Surface(
                                modifier = Modifier.padding(top = 8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = MaterialTheme.shapes.medium,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text =
                                            stringResource(
                                                id = R.string.split_video_msg,
                                                videoInfo.chapters?.size ?: 0,
                                            ),
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    TextButtonWithIcon(
                                        onClick = { isSplittingVideo = false },
                                        icon = Icons.Outlined.Delete,
                                        text = stringResource(id = R.string.discard),
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Show validation loading indicator
            if (isValidatingFormats) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        LoadingSpinner()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.checking_formats),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (suggestedSubtitleMap.isNotEmpty() || otherSubtitleMap.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        FormatSectionHeader(text = stringResource(id = R.string.subtitle_language)) {
                            TextButton(onClick = { showSubtitleSelectionDialog = true }) {
                                Text(stringResource(R.string.show_all))
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for ((code, formats) in suggestedSubtitleMap) {
                                item {
                                    VideoFilterChip(
                                        selected = selectedSubtitles.contains(code),
                                        onClick = {
                                            if (selectedSubtitles.contains(code)) {
                                                selectedSubtitles.remove(code)
                                            } else {
                                                selectedSubtitles.add(code)
                                            }
                                        },
                                        label = subtitleName(code, formats),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (isSuggestedFormatAvailable) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FormatSectionHeader(text = stringResource(R.string.suggested))
                }
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val onClick = {
                        isSuggestedFormatSelected = true
                        selectedAudioOnlyFormats.clear()
                        selectedVideoAudioFormat = NOT_SELECTED
                        selectedVideoOnlyFormat = NOT_SELECTED
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SuggestedFormatItem(
                            modifier = Modifier.weight(1f),
                            videoInfo = videoInfo,
                            overrideFormats = suggestedFormats,
                            selected = isSuggestedFormatSelected,
                            onClick = onClick,
                        )
                    }
                }
            }

            // Show info about validated formats if some were filtered out
            if (!isValidatingFormats) {
                val totalRawFormats = rawVideoOnlyFormats.size + rawAudioOnlyFormats.size + rawVideoAudioFormats.size
                val totalValidatedFormats = videoOnlyFormats.size + audioOnlyFormats.size + videoAudioFormats.size

                if (invalidFormatCount > 0) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            PreferenceInfo(
                                modifier = Modifier.fillMaxWidth(),
                                text = stringResource(R.string.formats_left_out, invalidFormatCount),
                                applyPaddings = true,
                            )
                        }
                    }
                }
                
                // Show warning if all formats were filtered out
                if (totalValidatedFormats == 0 && totalRawFormats > 0) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp).fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.medium,
                        ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.no_usable_formats),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.no_usable_formats_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        }
                    }
                }
            }

            // SECTION 1: Video (with audio) - Now includes high-quality merged formats
            if (allVideoFormats.isNotEmpty() && !isValidatingFormats) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FormatSectionHeader(
                        text = stringResource(R.string.video),
                        count = allVideoFormats.size,
                        isShortened = videoAudioItemLimit < allVideoFormats.size,
                        onShowAll = { videoAudioItemLimit = Int.MAX_VALUE },
                    )
                }
                itemsIndexed(
                    allVideoFormats.subList(0, min(videoAudioItemLimit, allVideoFormats.size)),
                    contentType = { _, _ -> FORMAT_CARD },
                ) { index, formatInfo ->
                    FormatItem(
                        formatInfo = formatInfo,
                        soundFormat = bestAudioFormat.takeIf { formatInfo.isVideoOnly() },
                        duration = duration,
                        selected = selectedVideoAudioFormat == index,
                        listView = isListView,
                        onLongClick = { formatInfo.url.share() },
                    ) {
                        selectedVideoAudioFormat =
                            if (selectedVideoAudioFormat == index) NOT_SELECTED
                            else {
                                selectedAudioOnlyFormats.clear()
                                selectedVideoOnlyFormat = NOT_SELECTED
                                isSuggestedFormatSelected = false
                                index
                            }
                    }
                }
            }

            // SECTION 2: Audio
            if (audioOnlyFormats.isNotEmpty() && !isValidatingFormats) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FormatSectionHeader(
                        text = stringResource(R.string.audio),
                        count = audioOnlyFormats.size,
                        isShortened = audioOnlyItemLimit < audioOnlyFormats.size,
                        onShowAll = { audioOnlyItemLimit = Int.MAX_VALUE },
                    )
                }


                itemsIndexed(
                    audioOnlyFormats.subList(
                        fromIndex = 0,
                        toIndex = min(audioOnlyItemLimit, audioOnlyFormats.size),
                    ),
                    contentType = { _, _ -> FORMAT_CARD },
                ) { index, formatInfo ->
                    FormatItem(
                        formatInfo = formatInfo,
                        duration = duration,
                        selected = selectedAudioOnlyFormats.contains(index),
                        listView = isListView,
                        onLongClick = { formatInfo.url.share() },
                    ) {
                        if (selectedAudioOnlyFormats.contains(index)) {
                            selectedAudioOnlyFormats.remove(index)
                        } else {
                            if (!mergeAudioStream) {
                                selectedAudioOnlyFormats.clear()
                            }
                            // Clear combined video+audio (incompatible with separate audio).
                            // Do NOT clear selectedVideoOnlyFormat — it can coexist for merging.
                            selectedVideoAudioFormat = NOT_SELECTED
                            isSuggestedFormatSelected = false
                            selectedAudioOnlyFormats.add(index)
                        }
                    }
                }
            }

            // SECTION 3: Video (no audio)
            if (!audioOnly && !isValidatingFormats) {
                if (videoOnlyFormats.isNotEmpty())
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        FormatSectionHeader(
                            text = stringResource(R.string.video_only),
                            count = videoOnlyFormats.size,
                            isShortened = videoOnlyItemLimit < videoOnlyFormats.size,
                            onShowAll = { videoOnlyItemLimit = Int.MAX_VALUE },
                        )
                    }
                itemsIndexed(
                    videoOnlyFormats.subList(0, min(videoOnlyItemLimit, videoOnlyFormats.size)),
                    contentType = { _, _ -> FORMAT_CARD },
                ) { index, formatInfo ->
                    FormatItem(
                        formatInfo = formatInfo,
                        duration = duration,
                        selected = selectedVideoOnlyFormat == index,
                        listView = isListView,
                        onLongClick = { formatInfo.url.share() },
                    ) {
                        selectedVideoOnlyFormat =
                            if (selectedVideoOnlyFormat == index) NOT_SELECTED
                            else {
                                // Clear combined video+audio (incompatible with video-only).
                                // Do NOT clear selectedAudioOnlyFormats — it can coexist for merging.
                                selectedVideoAudioFormat = NOT_SELECTED
                                isSuggestedFormatSelected = false
                                index
                            }
                    }
                }
            }

            if (!audioOnly && audioOnlyFormats.isNotEmpty() && videoOnlyFormats.isNotEmpty())
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val isMergeActive = selectedVideoOnlyFormat != NOT_SELECTED &&
                        selectedAudioOnlyFormats.isNotEmpty()
                    PreferenceInfo(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        text = if (isMergeActive)
                            stringResource(R.string.video_audio_merge_hint)
                        else
                            stringResource(R.string.abs_hint),
                        applyPaddings = false,
                    )
                }
        }
    }
    if (showVideoClipDialog)
        VideoClipDialog(
            onDismissRequest = { showVideoClipDialog = false },
            initialValue = videoClipDuration,
            valueRange = videoDurationRange,
            onConfirm = { videoClipDuration = it },
        )

    if (isEditingSong)
        SongDetailsDialog(
            videoInfo = videoInfo,
            song = editedSong ?: suggestedSong,
            onDismissRequest = { isEditingSong = false },
            onConfirm = { editedSong = it },
        )
    if (showRenameDialog)
        RenameDialog(
            initialValue = videoTitle.ifEmpty { videoInfo.title },
            onDismissRequest = { showRenameDialog = false },
        ) {
            videoTitle = it
        }
    if (showSubtitleSelectionDialog)
        SubtitleSelectionDialog(
            suggestedSubtitles = suggestedSubtitleMap,
            autoCaptions = otherSubtitleMap,
            initialSelection = selectedSubtitles,
            onDismissRequest = { showSubtitleSelectionDialog = false },
            onConfirm = { subs ->
                selectedSubtitles.run {
                    clear()
                    addAll(subs)
                }

                showSubtitleSelectionDialog = false
            },
        )
}

@Composable
internal fun RenameDialog(
    initialValue: String,
    onDismissRequest: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var filename by remember { mutableStateOf(initialValue) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = {
            ConfirmButton {
                onConfirm(filename)
                onDismissRequest()
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        title = { Text(text = stringResource(id = R.string.rename)) },
        text = {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = filename,
                onValueChange = { filename = it },
                label = { Text(text = stringResource(id = R.string.title)) },
                trailingIcon = { if (filename == initialValue) ClearButton { filename = "" } },
            )
        },
    )
}

internal fun (Map<String, List<SubtitleFormat>>).filterWithSearchText(
    searchText: String
): Map<String, List<SubtitleFormat>> {
    return this.filter {
        it.run {
            searchText.isBlank() ||
                key.contains(searchText, ignoreCase = true) ||
                subtitleName(key, value).contains(searchText, ignoreCase = true)
        }
    }
}

private fun Map<String, List<SubtitleFormat>>.sortedWithSelection(
    selectedKeys: List<String>
): Map<String, List<SubtitleFormat>> {
    return this.toList()
        .sortedWith { entry1, entry2 ->
            when {
                entry1.first in selectedKeys && entry2.first in selectedKeys ->
                    entry1.compareTo(entry2) // Both in selectedKeys - equal priority
                entry1.first in selectedKeys -> -1 // str1 has priority
                entry2.first in selectedKeys -> 1 // str2 has priority
                else -> entry1.compareTo(entry2)
            }
        }
        .toMap()
}

/**
 * Prioritizes comparison of subtitle names (via `getSubtitleName()`) if available, otherwise
 * compares the `key` portion of the pairs.
 *
 * Examples: `zh` (Chinese) should be greater than `en` (English) according to their names
 */
private fun (Pair<String, List<SubtitleFormat>>).compareTo(
    other: (Pair<String, List<SubtitleFormat>>)
): Int {
    val (key, list) = this
    val (otherKey, otherList) = other

    val name = list.getSubtitleName()
    val otherName = otherList.getSubtitleName()

    return if (name != null && otherName != null) {
        name.compareTo(otherName)
    } else {
        key.compareTo(otherKey)
    }
}

private fun (List<SubtitleFormat>).getSubtitleName(): String? = firstOrNull()?.name

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SubtitleSelectionDialog(
    suggestedSubtitles: Map<String, List<SubtitleFormat>>,
    autoCaptions: Map<String, List<SubtitleFormat>>,
    initialSelection: List<String>,
    onDismissRequest: () -> Unit = {},
    onConfirm: (List<String>) -> Unit = {},
) {
    var searchText by remember { mutableStateOf("") }
    val initiallySelected = remember { initialSelection.toList() }
    val selectedSubtitles = remember {
        mutableStateListOf<String>().apply { addAll(initiallySelected) }
    }

    val suggestedSubtitlesFiltered =
        suggestedSubtitles.filterWithSearchText(searchText).sortedWithSelection(selectedSubtitles)
    val autoCaptionsFiltered =
        autoCaptions.filterWithSearchText(searchText).sortedWithSelection(initiallySelected)

    SealDialog(
        onDismissRequest = onDismissRequest,
        isList = true,
        confirmButton = { ConfirmButton { onConfirm(selectedSubtitles) } },
        dismissButton = { DismissButton { onDismissRequest() } },
        title = { Text(text = stringResource(id = R.string.subtitle_language)) },
        text = {
            Column {
                if (autoCaptions.size + suggestedSubtitles.size > 5) {
                    SealSearchBar(
                        text = searchText,
                        placeholderText = stringResource(R.string.search_in_subtitles),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ) {
                        searchText = it
                    }
                }

                LazyColumn(contentPadding = PaddingValues(vertical = 12.dp)) {
                    if (suggestedSubtitlesFiltered.isNotEmpty()) {
                        item { DialogSubtitle(text = stringResource(id = R.string.suggested)) }
                    }
                    for ((code, formats) in suggestedSubtitlesFiltered) {
                        item(key = code) {
                            DialogCheckBoxItem(
                                modifier = Modifier.animateItem(),
                                checked = selectedSubtitles.contains(code),
                                onValueChange = {
                                    if (selectedSubtitles.contains(code)) {
                                        selectedSubtitles.remove(code)
                                    } else {
                                        selectedSubtitles.add(code)
                                    }
                                },
                                text = subtitleName(code, formats),
                            )
                        }
                    }

                    if (autoCaptionsFiltered.isNotEmpty()) {
                        item { DialogSubtitle(text = stringResource(id = R.string.auto_subtitle)) }
                        for ((code, formats) in autoCaptionsFiltered) {
                            item(key = code) {
                                DialogCheckBoxItem(
                                    modifier = Modifier.animateItem(),
                                    checked = selectedSubtitles.contains(code),
                                    onValueChange = {
                                        if (selectedSubtitles.contains(code)) {
                                            selectedSubtitles.remove(code)
                                        } else {
                                            selectedSubtitles.add(code)
                                        }
                                    },
                                    text = subtitleName(code, formats),
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

/** What is chosen, how big it is, and the button that starts the download. Always in sight. */
@Composable
private fun SelectionBar(
    formats: List<Format>,
    duration: Double,
    share: Double,
    isAudio: Boolean,
    isLoading: Boolean,
    isEnabled: Boolean,
    onDownload: () -> Unit,
) {
    val sound = stringResource(R.string.audio)
    val title =
        when {
            formats.isEmpty() -> stringResource(R.string.no_format_selected)
            isAudio || formats.none { it.containsVideo() } -> sound
            else ->
                formats.firstNotNullOfOrNull { extractResolution(it) }?.let { (w, h) -> "$w × $h" }
                    ?: stringResource(R.string.video)
        }
    val soundCount = formats.count { it.isAudioOnly() }
    val details =
        listOfNotNull(
            formats.firstOrNull()?.ext?.uppercase(),
            formats
                .takeIf { it.isNotEmpty() }
                ?.totalSize(duration)
                ?.times(share)
                ?.toFileSizeText(isEstimate = share < 1 || formats.any { it.fileSize == null }),
            "$sound ×$soundCount".takeIf { soundCount > 1 },
        )
    PageBottomBar {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (details.isNotEmpty()) {
                Text(
                    text = details.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (isLoading) LoadingSpinner(modifier = Modifier.padding(end = 16.dp), size = 20.dp)
        DownloadButton(
            text = stringResource(R.string.start_download),
            onClick = onDownload,
            enabled = isEnabled,
        )
    }
}

/** The name of a part of the list. */
@Composable
internal fun FormatSectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    count: Int? = null,
    isShortened: Boolean = false,
    onShowAll: () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        if (count != null) {
            Text(
                text = count.toString(),
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        if (isShortened) {
            TextButton(onClick = onShowAll) { Text(stringResource(R.string.show_all)) }
        }
        actions()
    }
}

@Composable
fun UpdateSubtitleLanguageDialog(
    languages: Set<String>,
    onDismissRequest: () -> Unit = {},
    onConfirm: () -> Unit = {},
) {
    SealDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(R.string.update_subtitle_languages)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text = stringResource(R.string.update_language_msg))
                Text(
                    text = languages.joinToString(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        },
        confirmButton = {
            ConfirmButton(text = stringResource(R.string.okay), onClick = onConfirm)
        },
        dismissButton = {
            DismissButton(text = stringResource(R.string.no_thanks), onClick = onDismissRequest)
        },
    )
}
