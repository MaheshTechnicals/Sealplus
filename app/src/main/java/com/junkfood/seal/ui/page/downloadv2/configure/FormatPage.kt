package com.junkfood.seal.ui.page.downloadv2.configure

import android.content.Intent
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.TaskFactory
import com.junkfood.seal.ui.component.ClearButton
import com.junkfood.seal.ui.component.ConfirmButton
import com.junkfood.seal.ui.component.DismissButton
import com.junkfood.seal.ui.component.FormatItem
import com.junkfood.seal.ui.component.FormatSubtitle
import com.junkfood.seal.ui.component.FormatVideoPreview
import com.junkfood.seal.ui.component.GradientCircularProgressIndicator
import com.junkfood.seal.ui.component.PreferenceInfo
import com.junkfood.seal.ui.component.SealDialog
import com.junkfood.seal.ui.component.SealSearchBar
import com.junkfood.seal.ui.component.SuggestedFormatItem
import com.junkfood.seal.ui.component.TextButtonWithIcon
import com.junkfood.seal.ui.component.VideoFilterChip
import com.junkfood.seal.ui.page.download.VideoClipDialog
import com.junkfood.seal.ui.page.download.VideoSelectionSlider
import com.junkfood.seal.ui.page.settings.general.DialogCheckBoxItem
import com.junkfood.seal.ui.theme.SealTheme
import com.junkfood.seal.ui.theme.generateLabelColor
import com.junkfood.seal.util.AUTO_SUBTITLE
import com.junkfood.seal.util.FORMAT_LIST_VIEW
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FORMAT_MP4_ONLY
import com.junkfood.seal.util.Format
import com.junkfood.seal.util.LIVE_CHAT
import com.junkfood.seal.util.FormatValidator
import com.junkfood.seal.util.MERGE_MULTI_AUDIO_STREAM
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.junkfood.seal.util.PreferenceUtil.updateString
import com.junkfood.seal.util.SUBTITLE
import com.junkfood.seal.util.SUBTITLE_LANGUAGE
import com.junkfood.seal.util.SubtitleFormat
import com.junkfood.seal.util.VIDEO_CLIP
import com.junkfood.seal.util.VideoClip
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.makeToast
import com.junkfood.seal.util.toFileSizeText
import com.junkfood.seal.util.toHttpsUrl
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.Color
import com.junkfood.seal.util.originalSoundFirst
import com.junkfood.seal.util.totalSize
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
            modifier = Modifier,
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

@Preview
@Composable
fun FormatPagePreview() {
    val captionsMap =
        mapOf(
            "en-en" to listOf(SubtitleFormat(ext = "", url = "", name = "English from English")),
            "ja-en" to listOf(SubtitleFormat(ext = "", url = "", name = "Japanese from English")),
            "zh-Hans-en" to
                listOf(
                    SubtitleFormat(ext = "", url = "", name = "Chinese (Simplified) from English")
                ),
            "zh-Hant-en" to
                listOf(
                    SubtitleFormat(ext = "", url = "", name = "Chinese (Traditional) from English")
                ),
        )

    val subMap = buildMap {
        put("en", listOf(SubtitleFormat(ext = "ass", url = "", name = "English")))
        put("ja", listOf(SubtitleFormat(ext = "ass", url = "", name = "Japanese")))
    }
    val videoInfo =
        VideoInfo(
            formats =
                buildList {
                    repeat(7) { add(Format(formatId = "$it")) }
                    repeat(7) { add(Format(formatId = "$it", vcodec = "avc1", acodec = "none")) }
                    repeat(7) {
                        add(
                            Format(
                                formatId = "$it",
                                acodec = "aac",
                                vcodec = "none",
                                format = "251 - audio only (medium)",
                                fileSizeApprox = 2000000.0,
                                tbr = 128.0,
                            )
                        )
                    }
                },
            subtitles = subMap,
            automaticCaptions = captionsMap,
            requestedFormats =
                buildList {
                    add(
                        Format(
                            formatId = "616",
                            format = "616 - 1920x1080 (Premium)",
                            acodec = "none",
                            vcodec = "vp09.00.40.08",
                            ext = "webm",
                        )
                    )
                    add(
                        Format(
                            formatId = "251",
                            format = "251 - audio only (medium)",
                            acodec = "opus",
                            vcodec = "none",
                            ext = "webm",
                        )
                    )
                },
            duration = 180.0,
        )
    SealTheme {
        FormatPageImpl(
            videoInfo = videoInfo,
            isClippingAvailable = true,
            mergeAudioStream = true,
            selectedSubtitleCodes = setOf("en", "ja-en"),
        )
    }
}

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
        allFormats.filter { it.vcodec != "none" && it.acodec == "none" }
            .reversed()
            .keepMp4("mp4")
    }
    val rawAudioOnlyFormats = remember(videoInfo, mp4Only) {
        allFormats.filter { it.acodec != "none" && it.vcodec == "none" }
            .reversed()
            .originalSoundFirst()
            .keepMp4("m4a")
    }
    // Original video+audio combined formats (usually lower quality like 360p, 480p)
    val rawVideoAudioFormats = remember(videoInfo, mp4Only) {
        allFormats.filter { it.acodec != "none" && it.vcodec != "none" }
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

    val isFabExpanded by remember { derivedStateOf { lazyGridState.firstVisibleItemIndex > 0 } }

    val selectedSubtitles = remember {
        mutableStateListOf<String>().apply { addAll(selectedSubtitleCodes) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.format_selection),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                },
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = { onNavigateBack() }) {
                        Icon(Icons.Outlined.Close, stringResource(R.string.close))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                ),
            )
        },
        floatingActionButton = {
            // Check selection states directly instead of relying on formatList
            val isFormatSelected = isSuggestedFormatSelected || 
                selectedVideoAudioFormat != NOT_SELECTED || 
                selectedVideoOnlyFormat != NOT_SELECTED || 
                selectedAudioOnlyFormats.isNotEmpty()
            val canDownload = isFormatSelected && !isValidatingFormats

            AnimatedVisibility(
                visible = isFormatSelected,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut(),
            ) {
                GradientExtendedFab(
                    modifier = Modifier.padding(12.dp),
                    expanded = isFabExpanded,
                    enabled = canDownload,
                    onClick = {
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
                                    selectedSubtitles = selectedSubtitles,
                                    isAudioOnlyDownload = audioOnly || (
                                        !isSuggestedFormatSelected && 
                                        selectedVideoAudioFormat == NOT_SELECTED && 
                                        selectedVideoOnlyFormat == NOT_SELECTED && 
                                        selectedAudioOnlyFormats.isNotEmpty()
                                    ),
                                )
                            )
                        }
                    },
                    icon = {
                        if (isValidatingFormats) {
                            GradientCircularProgressIndicator(size = 22.dp, strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    },
                    text = {
                        Text(
                            if (selectedVideoOnlyFormat != NOT_SELECTED && selectedAudioOnlyFormats.isNotEmpty())
                                stringResource(R.string.download_and_merge)
                            else stringResource(R.string.start_download)
                        )
                    },
                )
            }
        },
        floatingActionButtonPosition = FabPosition.End,
    ) { paddingValues ->
        LazyVerticalGrid(
            modifier = Modifier.padding(paddingValues),
            state = lazyGridState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            columns = if (isListView) GridCells.Fixed(1) else GridCells.Adaptive(160.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            videoInfo.run {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    FormatVideoPreview(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        title = videoTitle.ifEmpty { title },
                        author = uploader ?: channel ?: uploaderId.toString(),
                        thumbnailUrl = thumbnail.toHttpsUrl(),
                        duration = duration.roundToInt(),
                        isClippingVideo = isClippingVideo,
                        isSplittingVideo = isSplittingVideo,
                        isClippingAvailable = isClippingAvailable,
                        isSplitByChapterAvailable = isSplitByChapterAvailable,
                        onClippingToggled = { isClippingVideo = !isClippingVideo },
                        onSplittingToggled = { isSplittingVideo = !isSplittingVideo },
                        onRename = { showRenameDialog = true },
                        onOpenThumbnail = {
                            thumbnail
                                .toHttpsUrl()
                                .takeIf { it.isNotBlank() }
                                ?.let { uriHandler.openUri(it) }
                        },
                    )
                }
            }

            // MP4-only filter + grid/list layout toggle, and below it what the user has chosen. All in
            // one item: an item of its own leaves a gap in the list even while it shows nothing.
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Row(
                        modifier =
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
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
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        LayoutToggleButton(
                            isListView = isListView,
                            onToggle = {
                                isListView = !isListView
                                FORMAT_LIST_VIEW.updateBoolean(isListView)
                            },
                        )
                    }

                    // Live summary of the current selection — updates instantly as the user taps
                    // through formats, so it's always clear what will actually be downloaded.
                    val hasAnySelection =
                        isSuggestedFormatSelected ||
                            selectedVideoAudioFormat != NOT_SELECTED ||
                            selectedVideoOnlyFormat != NOT_SELECTED ||
                            selectedAudioOnlyFormats.isNotEmpty()
                    val isMerging = selectedVideoOnlyFormat != NOT_SELECTED && selectedAudioOnlyFormats.isNotEmpty()

                    AnimatedVisibility(
                        visible = hasAnySelection,
                        enter = fadeIn() + androidx.compose.animation.expandVertically(),
                        exit = fadeOut() + androidx.compose.animation.shrinkVertically(),
                    ) {
                        val resolutionText =
                            remember(formatList) {
                                formatList.firstNotNullOfOrNull { extractResolution(it) }
                                    ?.let { (w, h) -> "${w}\u00d7${h}" }
                            }
                        // Only the chosen part of the video is downloaded.
                        val clipShare =
                            if (isClippingVideo && duration > 0)
                                (videoClipDuration.endInclusive - videoClipDuration.start) / duration
                            else 1.0
                        val totalSizeText =
                            formatList
                                .totalSize(duration)
                                ?.times(clipShare)
                                .toFileSizeText(
                                    isEstimate =
                                        clipShare < 1 || formatList.any { it.fileSize == null }
                                )
                        val extText = remember(formatList) { formatList.firstOrNull()?.ext?.uppercase() }

                        SelectionSummaryCard(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            resolutionOrLabel = resolutionText ?: if (audioOnly) stringResource(R.string.audio) else stringResource(R.string.video),
                            formatExt = extText,
                            sizeText = totalSizeText,
                            isMerging = isMerging,
                            audioTrackCount = selectedAudioOnlyFormats.size,
                        )
                    }

                    var shouldUpdateClipDuration by remember { mutableStateOf(false) }

                    Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                        AnimatedVisibility(
                            visible = isClippingVideo,
                            enter = fadeIn() + androidx.compose.animation.expandVertically(),
                            exit = fadeOut() + androidx.compose.animation.shrinkVertically(),
                        ) {
                            Surface(
                                modifier = Modifier.padding(top = 8.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                shape = MaterialTheme.shapes.large,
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
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                shape = MaterialTheme.shapes.large,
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
                                        contentColor = MaterialTheme.colorScheme.error,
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
                        Box(contentAlignment = Alignment.Center) {
                            GradientCircularProgressIndicator(size = 48.dp, strokeWidth = 4.dp)
                        }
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
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 16.dp).padding(horizontal = 12.dp),
                        ) {
                            Text(
                                text = stringResource(id = R.string.subtitle_language),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )

                            ClickableTextAction(
                                visible = true,
                                text =
                                    stringResource(
                                        id =
                                            androidx.appcompat.R.string
                                                .abc_activity_chooser_view_see_all
                                    ),
                            ) {
                                showSubtitleSelectionDialog = true
                            }
                        }

                        LazyRow(
                            modifier = Modifier.padding(top = 8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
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
                                        label = formats.first().run { name ?: protocol ?: code },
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
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.large,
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
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                            shape = MaterialTheme.shapes.large,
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
                    ) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        videoAudioItemLimit = Int.MAX_VALUE
                    }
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
                        color = MaterialTheme.colorScheme.secondary,
                        count = audioOnlyFormats.size,
                        isShortened = audioOnlyItemLimit < audioOnlyFormats.size,
                    ) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                        audioOnlyItemLimit = Int.MAX_VALUE
                    }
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
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        outlineColor = MaterialTheme.colorScheme.secondary,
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
                            color = MaterialTheme.colorScheme.tertiary,
                            count = videoOnlyFormats.size,
                            isShortened = videoOnlyItemLimit < videoOnlyFormats.size,
                        ) {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            videoOnlyItemLimit = Int.MAX_VALUE
                        }
                    }
                itemsIndexed(
                    videoOnlyFormats.subList(0, min(videoOnlyItemLimit, videoOnlyFormats.size)),
                    contentType = { _, _ -> FORMAT_CARD },
                ) { index, formatInfo ->
                    FormatItem(
                        formatInfo = formatInfo,
                        duration = duration,
                        selected = selectedVideoOnlyFormat == index,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        outlineColor = MaterialTheme.colorScheme.tertiary,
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
            // The last format can be scrolled above the download button.
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(modifier = Modifier.height(88.dp)) }
        }
    }
    if (showVideoClipDialog)
        VideoClipDialog(
            onDismissRequest = { showVideoClipDialog = false },
            initialValue = videoClipDuration,
            valueRange = videoDurationRange,
            onConfirm = { videoClipDuration = it },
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
private fun RenameDialog(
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
        icon = { Icon(imageVector = Icons.Outlined.Edit, contentDescription = null) },
        text = {
            Column {
                OutlinedTextField(
                    modifier = Modifier.padding(horizontal = 24.dp),
                    value = filename,
                    onValueChange = { filename = it },
                    label = { Text(text = stringResource(id = R.string.title)) },
                    trailingIcon = { if (filename == initialValue) ClearButton { filename = "" } },
                )
            }
        },
    )
}

private fun (Map<String, List<SubtitleFormat>>).filterWithSearchText(
    searchText: String
): Map<String, List<SubtitleFormat>> {
    return this.filter {
        it.run {
            searchText.isBlank() ||
                key.contains(searchText, ignoreCase = true) ||
                value.any { format ->
                    format.name?.contains(searchText, ignoreCase = true) ?: false
                }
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        onDismissRequest = onDismissRequest,
        confirmButton = { ConfirmButton { onConfirm(selectedSubtitles) } },
        dismissButton = { DismissButton { onDismissRequest() } },
        title = { Text(text = stringResource(id = R.string.subtitle_language)) },
        icon = { Icon(imageVector = Icons.Outlined.Subtitles, contentDescription = null) },
        text = {
            Column {
                if (autoCaptions.size + suggestedSubtitles.size > 5) {
                    SealSearchBar(
                        text = searchText,
                        placeholderText = stringResource(R.string.search_in_subtitles),
                        modifier = Modifier.padding(horizontal = 16.dp),
                    ) {
                        searchText = it
                    }
                }

                LazyColumn(contentPadding = PaddingValues(vertical = 12.dp)) {
                    if (suggestedSubtitlesFiltered.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(id = R.string.suggested),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                            )
                        }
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
                                text = formats.first().run { name ?: protocol ?: code },
                            )
                        }
                    }

                    if (autoCaptionsFiltered.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(id = R.string.auto_subtitle),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                            )
                        }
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
                                    text = formats.first().run { name ?: protocol ?: code },
                                )
                            }
                        }
                    }
                }
                androidx.compose.material3.HorizontalDivider()
            }
        },
    )
}

@Preview
@Composable
private fun SubtitleSelectionDialogPreview() {
    val captionsMap =
        mapOf(
            "en-en" to listOf(SubtitleFormat(ext = "", url = "", name = "English from English")),
            "ja-en" to listOf(SubtitleFormat(ext = "", url = "", name = "Japanese from English")),
            "zh-Hans-en" to
                listOf(
                    SubtitleFormat(ext = "", url = "", name = "Chinese (Simplified) from English")
                ),
            "zh-Hant-en" to
                listOf(
                    SubtitleFormat(ext = "", url = "", name = "Chinese (Traditional) from English")
                ),
        )

    val subMap = buildMap {
        put("en", listOf(SubtitleFormat(ext = "ass", url = "", name = "English")))
        put("ja", listOf(SubtitleFormat(ext = "ass", url = "", name = "Japanese")))
    }

    SealTheme {
        SubtitleSelectionDialog(
            suggestedSubtitles = subMap,
            autoCaptions = captionsMap,
            initialSelection = listOf(),
        )
    }
}

/**
 * Compact segmented control to switch between the grid and list layouts for format cards,
 * mirroring the same toggle available in Settings but surfaced directly on this page so users
 * don't need to leave the flow to change it.
 */
@Composable
private fun LayoutToggleButton(
    modifier: Modifier = Modifier,
    isListView: Boolean,
    onToggle: () -> Unit,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CircleShape,
    ) {
        Row(modifier = Modifier.padding(3.dp)) {
            listOf(false, true).forEach { listViewOption ->
                val selected = isListView == listViewOption
                val bg by
                    androidx.compose.animation.animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                        label = "layoutToggleBg",
                    )
                val tint by
                    androidx.compose.animation.animateColorAsState(
                        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "layoutToggleTint",
                    )
                Box(
                    modifier =
                        Modifier.size(30.dp)
                            .clip(CircleShape)
                            .background(bg)
                            .clickable(enabled = !selected, onClick = onToggle),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector =
                            if (listViewOption) Icons.AutoMirrored.Outlined.ViewList
                            else Icons.Outlined.GridView,
                        contentDescription =
                            stringResource(
                                if (listViewOption) R.string.format_list_view_title
                                else R.string.format_selection_layout
                            ),
                        tint = tint,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

/**
 * A compact "receipt" style summary of exactly what will be downloaded, computed from the
 * live [formatList] the user has built up via their taps. This closes the gap between
 * "which cards are highlighted" and "what will actually happen when I press download" —
 * especially useful once a video-only + separate-audio merge is in play.
 */
@Composable
private fun SelectionSummaryCard(
    modifier: Modifier = Modifier,
    resolutionOrLabel: String,
    formatExt: String?,
    sizeText: String,
    isMerging: Boolean,
    audioTrackCount: Int,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
        shape = MaterialTheme.shapes.large,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier.size(36.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.FileDownload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resolutionOrLabel,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val audioText = stringResource(R.string.audio)
                val details =
                    buildList {
                            formatExt?.takeIf { it.isNotBlank() }?.let { add(it) }
                            add(sizeText)
                            if (audioTrackCount > 1) add("$audioText ×$audioTrackCount")
                        }
                        .joinToString(separator = " · ")
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Extended FAB rendered with a gradient fill (primary -> tertiary) to match the gradient
 * action button used in the "configure before download" sheet. Falls back to a flat muted
 * container when [enabled] is false (e.g. no network, or nothing selected yet).
 */
@Composable
private fun GradientExtendedFab(
    modifier: Modifier = Modifier,
    expanded: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    text: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by
        androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (pressed && enabled) 0.96f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessHigh),
            label = "fabScale",
        )

    val brush =
        if (enabled) {
            Brush.linearGradient(
                colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary)
            )
        } else {
            Brush.linearGradient(
                colors =
                    listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.surfaceVariant,
                    )
            )
        }
    val contentColor =
        if (enabled) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier =
            modifier
                .height(56.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
        onClick = onClick,
        shape = RoundedCornerShape(28.dp),
        color = androidx.compose.ui.graphics.Color.Transparent,
        interactionSource = interactionSource,
        shadowElevation = if (enabled) 4.dp else 0.dp,
    ) {
        Box(
            modifier = Modifier.background(brush).padding(horizontal = if (expanded) 20.dp else 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    icon()
                    AnimatedVisibility(visible = expanded) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(modifier = Modifier.width(10.dp))
                            ProvideTextStyle(MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)) {
                                text()
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Title of a part of the format list. The line above it is as wide as the list. */
@Composable
private fun FormatSectionHeader(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary,
    count: Int? = null,
    isShortened: Boolean = false,
    onShowAll: () -> Unit = {},
) {
    Column(modifier = Modifier.padding(top = 8.dp).padding(horizontal = 12.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
        Row(
            modifier = Modifier.padding(top = 8.dp).heightIn(min = 36.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FormatSubtitle(text = text, color = color, count = count, modifier = Modifier.weight(1f))
            ClickableTextAction(
                visible = isShortened,
                text = stringResource(R.string.show_all_items, count ?: 0),
                onClick = onShowAll,
            )
        }
    }
}

@Composable
private fun ClickableTextAction(
    visible: Boolean,
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    AnimatedVisibility(visible = visible, exit = fadeOut(animationSpec = spring())) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
            style = MaterialTheme.typography.labelLarge,
            modifier =
                modifier
                    .clip(MaterialTheme.shapes.small)
                    .clickable(onClick = onClick)
                    .padding(vertical = 6.dp, horizontal = 12.dp),
        )
    }
}

/** The setting is free text, so parts of it that are not a valid regex match nothing. */
fun <T : Collection<String>> T.filterWithRegex(subtitleLanguageRegex: String): Set<String> {
    val regexGroup =
        subtitleLanguageRegex.split(',').mapNotNull { runCatching { Regex(it) }.getOrNull() }
    return filter { language -> regexGroup.any { it.matches(language) } }.toSet()
}

/** The subtitles that the subtitle settings would download for this video. */
internal fun VideoInfo.subtitlesInLanguages(
    languages: String,
    includeAutoCaptions: Boolean,
): Set<String> =
    (if (includeAutoCaptions) subtitles.keys + automaticCaptions.keys else subtitles.keys)
        .minus(LIVE_CHAT)
        .filterWithRegex(languages)

@Composable
@Preview
fun UpdateSubtitleLanguageDialog(
    modifier: Modifier = Modifier,
    languages: Set<String> = setOf("en", "ja"),
    onDismissRequest: () -> Unit = {},
    onConfirm: () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = stringResource(R.string.update_subtitle_languages),
                textAlign = TextAlign.Center,
            )
        },
        icon = { Icon(imageVector = Icons.Filled.Subtitles, contentDescription = null) },
        text = {
            Column {
                Text(text = stringResource(R.string.update_language_msg))

                Spacer(modifier = Modifier.height(24.dp))

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    languages.forEach {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier =
                                    Modifier.padding(end = 8.dp)
                                        .size(16.dp)
                                        .background(
                                            color = it.hashCode().generateLabelColor(),
                                            shape = CircleShape,
                                        )
                                        .clearAndSetSemantics {}
                            ) {}
                            Text(
                                text = it,
                                modifier = Modifier,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        },
        confirmButton = {
            Button(onClick = onConfirm) { Text(text = stringResource(id = R.string.okay)) }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismissRequest) {
                Text(text = stringResource(id = R.string.no_thanks))
            }
        },
    )
}
